package com.example.ht.service.order;

import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderStateLog;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderStateLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * 订单状态机核心服务
 * 负责订单状态的安全流转，使用分布式锁+乐观锁保证并发安全
 *
 * @author ysg
 * @date 2025-11-30
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderStateMachine {

    private final OrderInfoMapper orderInfoMapper;
    private final OrderStateLogMapper orderStateLogMapper;
    private final RedissonClient redissonClient;

    /**
     * 订单状态流转
     * 核心方法，确保状态流转的合法性和并发安全
     *
     * @param orderId 订单ID
     * @param targetStatus 目标状态
     * @param operatorId 操作人ID
     * @param operatorType 操作人类型: 1-买家, 2-卖家, 3-系统, 4-管理员
     * @param remark 备注
     * @return true-成功, false-失败
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean transition(Long orderId, OrderStatus targetStatus, Long operatorId,
                             Integer operatorType, String remark) {
        // 1. 加分布式锁，防止并发修改
        String lockKey = "order:lock:" + orderId;
        RLock lock = redissonClient.getLock(lockKey);

        try {
            // 尝试加锁，最多等待3秒，锁持有时间30秒
            boolean locked = lock.tryLock(3, 30, TimeUnit.SECONDS);
            if (!locked) {
                log.warn("获取订单锁失败，订单操作频繁 orderId={}", orderId);
                throw new RuntimeException("订单操作频繁，请稍后再试");
            }

            // 2. 查询当前订单状态
            OrderInfo order = orderInfoMapper.selectById(orderId);
            if (order == null) {
                log.error("订单不存在 orderId={}", orderId);
                throw new RuntimeException("订单不存在");
            }

            OrderStatus currentStatus = OrderStatus.fromCode(order.getOrderStatus());
            if (currentStatus == null) {
                log.error("订单状态异常 orderId={}, status={}", orderId, order.getOrderStatus());
                throw new RuntimeException("订单状态异常");
            }

            // 3. 检查是否已经是目标状态
            if (currentStatus == targetStatus) {
                log.info("订单已经是目标状态 orderId={}, status={}", orderId, currentStatus.getName());
                return true;
            }

            // 4. 校验状态流转是否合法
            if (!OrderStateTransitionRules.isTransitionAllowed(currentStatus, targetStatus)) {
                String transition = OrderStateTransitionRules.getTransitionDescription(currentStatus, targetStatus);
                log.error("非法的订单状态流转 orderId={}, transition={}", orderId, transition);
                throw new RuntimeException("非法的订单状态流转: " + transition);
            }

            // 5. 更新订单状态（使用乐观锁）
            order.setOrderStatus(targetStatus.getCode());
            order.setUpdateTime(LocalDateTime.now());

            // 根据目标状态更新相应的时间字段
            updateStatusTime(order, targetStatus);

            int updated = orderInfoMapper.updateById(order);
            if (updated == 0) {
                log.error("订单更新失败（乐观锁冲突） orderId={}, version={}", orderId, order.getVersion());
                throw new RuntimeException("订单状态已变更，请刷新后重试");
            }

            // 6. 记录状态变更日志
            logStateChange(orderId, order.getOrderNo(), currentStatus, targetStatus,
                          operatorId, operatorType, remark);

            log.info("订单状态流转成功 orderId={}, {} → {}, operator={}/{}",
                    orderId, currentStatus.getName(), targetStatus.getName(),
                    operatorId, operatorType);

            return true;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("订单处理被中断 orderId={}", orderId, e);
            throw new RuntimeException("订单处理被中断");
        } catch (Exception e) {
            log.error("订单状态流转失败 orderId={}, targetStatus={}", orderId, targetStatus, e);
            throw new RuntimeException(e.getMessage());
        } finally {
            // 7. 释放锁
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 根据目标状态更新订单的时间字段
     *
     * @param order 订单对象
     * @param targetStatus 目标状态
     */
    private void updateStatusTime(OrderInfo order, OrderStatus targetStatus) {
        LocalDateTime now = LocalDateTime.now();

        switch (targetStatus) {
            case PENDING_SHIPMENT:
                // 待发货 = 支付完成
                order.setPayTime(now);
                break;

            case PENDING_RECEIPT:
                // 待收货 = 发货完成
                order.setShipTime(now);
                break;

            case COMPLETED:
                // 已完成 = 确认收货
                order.setReceiveTime(now);
                break;

            case CANCELLED:
            case TIMEOUT_CANCELLED:
                // 已取消
                order.setCancelTime(now);
                break;

            default:
                // 其他状态不更新时间字段
                break;
        }
    }

    /**
     * 记录状态变更日志
     *
     * @param orderId 订单ID
     * @param orderNo 订单号
     * @param fromStatus 原状态
     * @param toStatus 目标状态
     * @param operatorId 操作人ID
     * @param operatorType 操作人类型
     * @param remark 备注
     */
    private void logStateChange(Long orderId, String orderNo, OrderStatus fromStatus,
                               OrderStatus toStatus, Long operatorId, Integer operatorType,
                               String remark) {
        OrderStateLog log = new OrderStateLog();
        log.setOrderId(orderId);
        log.setOrderNo(orderNo);
        log.setFromStatus(fromStatus.getCode());
        log.setToStatus(toStatus.getCode());
        log.setOperatorId(operatorId);
        log.setOperatorType(operatorType);
        log.setRemark(remark);
        log.setCreateTime(LocalDateTime.now());

        orderStateLogMapper.insert(log);
    }

    /**
     * 校验状态流转是否合法（不加锁，仅校验）
     *
     * @param orderId 订单ID
     * @param targetStatus 目标状态
     * @return true-合法, false-非法
     */
    public boolean validateTransition(Long orderId, OrderStatus targetStatus) {
        OrderInfo order = orderInfoMapper.selectById(orderId);
        if (order == null) {
            return false;
        }

        OrderStatus currentStatus = OrderStatus.fromCode(order.getOrderStatus());
        return OrderStateTransitionRules.isTransitionAllowed(currentStatus, targetStatus);
    }

    /**
     * 获取订单当前状态
     *
     * @param orderId 订单ID
     * @return 订单状态枚举
     */
    public OrderStatus getCurrentStatus(Long orderId) {
        OrderInfo order = orderInfoMapper.selectById(orderId);
        if (order == null) {
            return null;
        }
        return OrderStatus.fromCode(order.getOrderStatus());
    }

    /**
     * 判断订单是否可以执行某个操作
     * 根据当前状态判断是否允许流转到目标状态
     *
     * @param orderId 订单ID
     * @param targetStatus 目标状态
     * @return true-可以, false-不可以
     */
    public boolean canTransitionTo(Long orderId, OrderStatus targetStatus) {
        return validateTransition(orderId, targetStatus);
    }
}
