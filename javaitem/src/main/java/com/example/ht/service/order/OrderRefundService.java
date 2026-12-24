package com.example.ht.service.order;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.RefundOrder;
import com.example.ht.entity.RefundEvidence;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.RefundEvidenceMapper;
import com.example.ht.mapper.RefundEventLogMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.entity.RefundEventLog;
import com.example.ht.util.MerUtil;
import cn.hutool.crypto.SecureUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 订单退款服务
 * 处理仅退款流程（不涉及退货）
 *
 * @author ysg
 * @date 2025-11-30
 * @update 2026-02-09 修复字段名与数据库一致，使用refund_status替代status，biz_order_no替代order_no
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderRefundService {

    private final RefundOrderMapper refundOrderMapper;
    private final RefundEventLogMapper refundEventLogMapper;
    private final RefundEvidenceMapper refundEvidenceMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final OrderStateMachine orderStateMachine;
    private final PaymentOrderMapper paymentOrderMapper;
    private final OrderInterventionService interventionService;
    private final com.example.ht.newdata.service.SystemConfigService systemConfigService;

    /**
     * 买家申请退款
     *
     * @param orderNo 订单号
     * @param userId 买家ID
     * @param refundReason 退款原因
     * @param refundAmount 退款金额
     * @param evidenceImages 证据图片（JSON数组）
     * @param description 退款说明
     * @return 退款编号
     */
    @Transactional(rollbackFor = Exception.class)
    public String applyRefund(String orderNo, Long userId, String refundReason,
                             BigDecimal refundAmount, String evidenceImages,
                             String description, Integer refundType) {
        // 1. 查询订单
        OrderInfo order = orderInfoMapper.selectOne(
            new QueryWrapper<OrderInfo>().eq("order_no", orderNo)
        );

        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 2. 校验订单归属
        if (!order.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此订单");
        }

        // 3. 校验订单状态（只有待发货、待收货、已完成、部分退款可以申请退款）
        OrderStatus currentStatus = OrderStatus.fromCode(order.getOrderStatus());
        if (currentStatus != OrderStatus.PENDING_SHIPMENT &&
            currentStatus != OrderStatus.PENDING_RECEIPT &&
            currentStatus != OrderStatus.COMPLETED &&
            currentStatus != OrderStatus.PARTIAL_REFUNDED) {
            throw new RuntimeException("当前订单状态不支持申请退款");
        }

        // 3.1 已完成订单校验售后期限：确认收货后N天内可申请售后（从系统配置读取）
        if (currentStatus == OrderStatus.COMPLETED) {
            LocalDateTime receiveTime = order.getReceiveTime();
            if (receiveTime != null) {
                int afterSaleDays = 7; // 默认7天
                try {
                    String configValue = systemConfigService.getConfigValueByKey("order_after_sale_days");
                    if (configValue != null && !configValue.isEmpty()) {
                        afterSaleDays = Integer.parseInt(configValue);
                    }
                } catch (Exception e) {
                    log.warn("读取售后期限配置失败，使用默认值7天", e);
                }
                // afterSaleDays为0表示不限制售后期限
                if (afterSaleDays > 0 && receiveTime.plusDays(afterSaleDays).isBefore(LocalDateTime.now())) {
                    throw new RuntimeException("售后期限已过（确认收货后" + afterSaleDays + "天内可申请），请与商家联系处理售后事宜");
                }
            }
        }

        // 4. 检查是否已有退款申请
        RefundOrder existingRefund = refundOrderMapper.selectByBizOrderNo(orderNo);
        if (existingRefund != null && existingRefund.getRefundStatus() != null) {
            // 状态 1=申请中，2=退款中 时不允许重复申请
            if (existingRefund.getRefundStatus() == 1 || existingRefund.getRefundStatus() == 2) {
                throw new RuntimeException("已存在退款申请，请勿重复提交");
            }
        }

        // 5. 校验退款金额
        BigDecimal refundedAmount = order.getRefundAmount() != null ? order.getRefundAmount() : BigDecimal.ZERO;
        BigDecimal maxRefundable = order.getTotalAmount().subtract(refundedAmount);
        if (refundAmount.compareTo(maxRefundable) > 0) {
            throw new RuntimeException("退款金额不能超过可退金额: " + maxRefundable);
        }

        // 5.1 待发货订单不支持退货退款（货物尚未发出）
        if (currentStatus == OrderStatus.PENDING_SHIPMENT && refundType != null && refundType == 2) {
            throw new RuntimeException("待发货订单不支持退货退款，请选择仅退款");
        }

        // 5.2 虚拟订单（非商品订单）仅支持"仅退款"，不允许退货退款
        if (order.getOrderType() != null && order.getOrderType() != 1) {
            if (refundType != null && refundType == 2) {
                throw new RuntimeException("虚拟商品订单不支持退货退款，请选择仅退款");
            }
            refundType = 1; // 强制为仅退款
        }

        // 6. 创建退款单
        String refundNo = generateRefundNo();
        RefundOrder refundOrder = new RefundOrder();
        refundOrder.setRefundNo(refundNo);
        refundOrder.setBizOrderNo(orderNo);

        // 获取支付订单号（优先从订单表，否则从支付表查询）
        String payOrderNo = order.getPayOrderNo();
        if (StrUtil.isBlank(payOrderNo)) {
            // 旧订单可能没有 pay_order_no，从 payment_order 表查找
            PaymentOrder paymentOrder = paymentOrderMapper.selectByBizOrderNo(orderNo);
            if (paymentOrder != null) {
                payOrderNo = paymentOrder.getPayOrderNo();
                // 同时更新订单表，修复历史数据
                order.setPayOrderNo(payOrderNo);
                orderInfoMapper.updateById(order);
                log.info("修复历史订单pay_order_no orderNo={}, payOrderNo={}", orderNo, payOrderNo);
            }
        }
        refundOrder.setPayOrderNo(payOrderNo);
        refundOrder.setOrderId(order.getId());
        refundOrder.setUserId(userId);
        refundOrder.setSellerId(order.getSellerId());
        refundOrder.setRefundType(refundType != null ? refundType : 1); // 1-仅退款, 2-退货退款
        refundOrder.setRefundReason(refundReason);
        refundOrder.setRefundAmount(refundAmount);
        refundOrder.setEvidenceImages(evidenceImages);
        refundOrder.setDescription(description);
        refundOrder.setRefundStatus(1); // 1-申请中
        refundOrder.setCreateTime(LocalDateTime.now());

        refundOrderMapper.insert(refundOrder);

        // 记录事件日志
        addEventLog(refundNo, "APPLY", "buyer", "发起售后申请", refundReason, userId);

        // 7. 更新订单状态为"退款申请中"
        orderStateMachine.transition(
            order.getId(),
            OrderStatus.REFUND_REQUESTED,
            userId,
            1, // 买家操作
            "买家申请退款: " + refundReason
        );

        log.info("买家申请退款成功 orderNo={}, refundNo={}, userId={}", orderNo, refundNo, userId);

        return refundNo;
    }

    /**
     * 卖家主动发起退款
     * 1. 校验订单归属（sellerId）
     * 2. 校验订单状态（待发货/待收货可退）
     * 3. 检查是否已有退款申请（有则走同意流程）
     * 4. 无退款申请则创建退款单 + 自动同意
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean sellerInitiateRefund(String orderNo, Long sellerId, String reason) {
        // 1. 查询订单
        OrderInfo order = orderInfoMapper.selectOne(
            new QueryWrapper<OrderInfo>().eq("order_no", orderNo)
        );
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 2. 校验卖家权限
        if (!order.getSellerId().equals(sellerId)) {
            throw new RuntimeException("无权操作此订单");
        }

        // 3. 校验订单状态（待发货/待收货/部分退款可主动退）
        OrderStatus currentStatus = OrderStatus.fromCode(order.getOrderStatus());
        if (currentStatus != OrderStatus.PENDING_SHIPMENT &&
            currentStatus != OrderStatus.PENDING_RECEIPT &&
            currentStatus != OrderStatus.PARTIAL_REFUNDED) {
            throw new RuntimeException("当前订单状态不支持退款");
        }

        // 4. 检查是否已有退款申请
        RefundOrder existingRefund = refundOrderMapper.selectByBizOrderNo(orderNo);
        if (existingRefund != null) {
            Integer rs = existingRefund.getRefundStatus();
            if (rs != null && rs == 1) {
                return handleRefund(existingRefund.getRefundNo(), sellerId, true,
                    reason != null ? reason : "卖家主动退款");
            }
            if (rs != null && rs == 2) {
                throw new RuntimeException("退款正在处理中，请勿重复操作");
            }
            if (rs != null && rs == 3) {
                throw new RuntimeException("订单已退款完成");
            }
            if (rs != null && (rs == 4 || rs == 5 || rs == 6)) {
                existingRefund.setRefundStatus(1);
                existingRefund.setRefundType(1);
                existingRefund.setRefundReason(reason != null ? reason : "卖家主动退款");
                existingRefund.setRefundAmount(order.getTotalAmount());
                existingRefund.setSellerResponse(null);
                existingRefund.setSellerResponseTime(null);
                refundOrderMapper.updateById(existingRefund);
                return handleRefund(existingRefund.getRefundNo(), sellerId, true,
                    reason != null ? reason : "卖家主动退款");
            }
        }

        // 5. 创建退款单（卖家代为发起）
        String refundNo = generateRefundNo();
        RefundOrder refundOrder = new RefundOrder();
        refundOrder.setRefundNo(refundNo);
        refundOrder.setBizOrderNo(orderNo);
        refundOrder.setOrderId(order.getId());
        refundOrder.setUserId(order.getUserId());
        refundOrder.setSellerId(sellerId);
        refundOrder.setRefundType(1); // 仅退款
        refundOrder.setRefundReason(reason != null ? reason : "卖家主动退款");
        refundOrder.setRefundAmount(order.getTotalAmount()); // 全额退款
        refundOrder.setRefundStatus(1); // 申请中
        refundOrder.setCreateTime(LocalDateTime.now());

        // 获取支付订单号
        String payOrderNo = order.getPayOrderNo();
        if (StrUtil.isBlank(payOrderNo)) {
            PaymentOrder paymentOrder = paymentOrderMapper.selectByBizOrderNo(orderNo);
            if (paymentOrder != null) {
                payOrderNo = paymentOrder.getPayOrderNo();
            }
        }
        refundOrder.setPayOrderNo(payOrderNo);

        refundOrderMapper.insert(refundOrder);
        log.info("卖家主动创建退款单 orderNo={}, refundNo={}, sellerId={}", orderNo, refundNo, sellerId);

        // 6. 自动同意退款
        return handleRefund(refundNo, sellerId, true, reason != null ? reason : "卖家主动退款");
    }

    /**
     * 卖家处理退款申请
     *
     * @param refundNo 退款编号
     * @param sellerId 卖家ID
     * @param agree true-同意, false-拒绝
     * @param response 卖家回复
     * @return 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean handleRefund(String refundNo, Long sellerId, boolean agree, String response) {
        return handleRefund(refundNo, sellerId, agree, response, null, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean handleRefund(String refundNo, Long sellerId, boolean agree, String response, String sellerEvidenceImages) {
        return handleRefund(refundNo, sellerId, agree, response, sellerEvidenceImages, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean handleRefund(String refundNo, Long sellerId, boolean agree, String response, String sellerEvidenceImages, BigDecimal agreeRefundAmount) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验卖家权限
        if (!refundOrder.getSellerId().equals(sellerId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 校验退款单状态（只有申请中=1才能处理）
        if (refundOrder.getRefundStatus() != 1) {
            throw new RuntimeException("退款单状态异常，无法处理");
        }

        // 4. 查询订单
        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        if (agree) {
            // 卖家同意退款
            refundOrder.setRefundStatus(2); // 2-退款中
            refundOrder.setSellerResponse(response != null ? response : "同意退款");
            refundOrder.setSellerResponseTime(LocalDateTime.now());

            // 卖家可指定实际退款金额（部分退款）
            if (agreeRefundAmount != null && agreeRefundAmount.compareTo(BigDecimal.ZERO) > 0) {
                if (agreeRefundAmount.compareTo(refundOrder.getRefundAmount()) > 0) {
                    throw new RuntimeException("退款金额不能超过申请金额");
                }
                refundOrder.setRefundAmount(agreeRefundAmount);
            }

            refundOrderMapper.updateById(refundOrder);

            // 记录事件日志
            String agreeDesc = refundOrder.getRefundType() != null && refundOrder.getRefundType() == 2
                ? "卖家同意退货" : "卖家同意退款";
            addEventLog(refundNo, "APPROVE", "seller", agreeDesc, response, sellerId);

            if (refundOrder.getRefundType() != null && refundOrder.getRefundType() == 2) {
                // 退货退款类型：卖家同意后，直接进入退货中状态，等待买家寄回商品
                // 卖家主动退款时，订单可能还在待发货/待收货，需要先流转到退款申请中
                OrderStatus currentStatus2 = OrderStatus.fromCode(order.getOrderStatus());
                if (currentStatus2 != OrderStatus.REFUND_REQUESTED && currentStatus2 != OrderStatus.RETURN_REQUESTED) {
                    orderStateMachine.transition(
                        order.getId(),
                        OrderStatus.REFUND_REQUESTED,
                        sellerId,
                        2,
                        "卖家主动退货退款，进入退款申请中"
                    );
                }
                orderStateMachine.transition(
                    order.getId(),
                    OrderStatus.RETURNING,
                    sellerId,
                    2, // 卖家操作
                    "卖家同意退货退款，等待买家寄回商品"
                );
                log.info("卖家同意退货退款 refundNo={}, sellerId={}, 等待买家退货", refundNo, sellerId);
            } else {
                // 仅退款类型：直接执行退款
                // 卖家主动退款时，订单可能还在待发货/待收货，需要先流转到退款申请中
                OrderStatus currentStatus = OrderStatus.fromCode(order.getOrderStatus());
                if (currentStatus != OrderStatus.REFUND_REQUESTED && currentStatus != OrderStatus.REFUNDING) {
                    orderStateMachine.transition(
                        order.getId(),
                        OrderStatus.REFUND_REQUESTED,
                        sellerId,
                        2,
                        "卖家主动退款，进入退款申请中"
                    );
                }
                orderStateMachine.transition(
                    order.getId(),
                    OrderStatus.REFUNDING,
                    sellerId,
                    2, // 卖家操作
                    "卖家同意退款"
                );
                executeRefund(refundOrder);
                log.info("卖家同意仅退款 refundNo={}, sellerId={}", refundNo, sellerId);
            }

        } else {
            // 卖家拒绝退款
            // 设置退款单状态为"卖家已拒绝"，等待买家处理（可修改申请/申请平台介入/撤销）
            refundOrder.setRefundStatus(6); // 6-卖家已拒绝
            refundOrder.setSellerResponse(response != null ? response : "拒绝退款");
            refundOrder.setSellerResponseTime(LocalDateTime.now());
            if (sellerEvidenceImages != null && !sellerEvidenceImages.trim().isEmpty()) {
                refundOrder.setSellerEvidenceImages(sellerEvidenceImages);
            }
            refundOrderMapper.updateById(refundOrder);

            // 记录事件日志（拒绝退款，包含卖家凭证）
            addEventLog(refundNo, "REJECT", "seller", "卖家拒绝了售后申请", response, sellerId);

            // 订单状态保持"退款申请中"不变，等待买家后续操作
            // 只有买家撤销退款时，才恢复原状态

            log.info("卖家拒绝退款 refundNo={}, sellerId={}, reason={}", refundNo, sellerId, response);
        }

        return true;
    }

    /**
     * 买家撤销退款申请
     *
     * @param refundNo 退款编号
     * @param userId 买家ID
     * @return 撤销结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelRefund(String refundNo, Long userId) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验买家权限
        if (!refundOrder.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 申请中(1)和卖家已拒绝(6)状态可以撤销
        if (refundOrder.getRefundStatus() != 1 && refundOrder.getRefundStatus() != 6) {
            throw new RuntimeException("当前状态不支持撤销");
        }

        // 4. 更新退款单状态
        refundOrder.setRefundStatus(5); // 5-已关闭
        refundOrder.setSellerResponse("买家撤销退款");
        refundOrder.setSellerResponseTime(LocalDateTime.now());
        refundOrderMapper.updateById(refundOrder);

        // 记录事件日志
        addEventLog(refundNo, "CANCEL", "buyer", "买家撤销售后申请", null, userId);

        // 5. 恢复订单状态
        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());
        if (order != null) {
            // 根据订单之前的状态判断恢复到哪个状态
            OrderStatus targetStatus;
            if (order.getReceiveTime() != null) {
                targetStatus = OrderStatus.COMPLETED;        // 已确认收货，恢复到已完成
            } else if (order.getShipTime() != null) {
                targetStatus = OrderStatus.PENDING_RECEIPT;  // 已发货，恢复到待收货
            } else {
                targetStatus = OrderStatus.PENDING_SHIPMENT; // 未发货，恢复到待发货
            }

            orderStateMachine.transition(
                order.getId(),
                targetStatus,
                userId,
                1, // 买家操作
                "买家撤销退款申请"
            );
        }

        log.info("买家撤销退款 refundNo={}, userId={}", refundNo, userId);

        return true;
    }

    /**
     * 查询退款详情
     *
     * @param refundNo 退款编号
     * @return 退款订单
     */
    public RefundOrder getRefundDetail(String refundNo) {
        return refundOrderMapper.selectByRefundNo(refundNo);
    }

    /**
     * 根据订单号查询最新退款详情
     *
     * @param orderNo 业务订单号
     * @return 退款订单
     */
    public RefundOrder getRefundByOrderNo(String orderNo) {
        return refundOrderMapper.selectByBizOrderNo(orderNo);
    }

    /**
     * 买家修改退款申请（卖家拒绝后可修改）
     *
     * @param refundNo 退款编号
     * @param userId 买家ID
     * @param refundReason 新的退款原因
     * @param refundAmount 新的退款金额
     * @param description 新的退款说明
     * @return 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean modifyRefundApplication(String refundNo, Long userId, String refundReason,
                                           BigDecimal refundAmount, String description) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验买家权限
        if (!refundOrder.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 只有"卖家已拒绝"状态可以修改
        if (refundOrder.getRefundStatus() != 6) {
            throw new RuntimeException("当前状态不支持修改申请");
        }

        // 4. 校验退款金额
        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        BigDecimal refundedAmount = order.getRefundAmount() != null ? order.getRefundAmount() : BigDecimal.ZERO;
        BigDecimal maxRefundable = order.getTotalAmount().subtract(refundedAmount);
        if (refundAmount.compareTo(maxRefundable) > 0) {
            throw new RuntimeException("退款金额不能超过可退金额: " + maxRefundable);
        }

        // 5. 更新退款单
        refundOrder.setRefundReason(refundReason);
        refundOrder.setRefundAmount(refundAmount);
        refundOrder.setDescription(description);
        refundOrder.setRefundStatus(1); // 重新变为"申请中"
        refundOrder.setSellerResponse(null); // 清空卖家回复
        refundOrder.setSellerResponseTime(null);
        refundOrderMapper.updateById(refundOrder);

        // 记录事件日志
        addEventLog(refundNo, "MODIFY", "buyer", "买家修改了售后申请", refundReason, userId);

        log.info("买家修改退款申请 refundNo={}, userId={}", refundNo, userId);

        return true;
    }

    /**
     * 买家补充退款凭证
     *
     * @param refundNo 退款编号
     * @param userId 买家ID
     * @param evidenceImages 补充凭证图片（JSON数组）
     * @param description 补充凭证说明
     * @return 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean supplementEvidence(String refundNo, Long userId, String evidenceImages, String description) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验买家权限
        if (!refundOrder.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 终态（退款成功3、已关闭5）不允许补充凭证
        int status = refundOrder.getRefundStatus();
        if (status == 3 || status == 5) {
            throw new RuntimeException("当前状态不支持补充凭证");
        }

        // 4. 插入凭证记录到 refund_evidence 表
        RefundEvidence evidence = new RefundEvidence();
        evidence.setRefundNo(refundNo);
        evidence.setSubmitterType(1); // 1-买家
        evidence.setSubmitterId(userId);
        evidence.setImages(evidenceImages);
        evidence.setDescription(description);
        evidence.setCreateTime(LocalDateTime.now());
        refundEvidenceMapper.insert(evidence);

        // 记录事件日志
        addEventLog(refundNo, "SUPPLEMENT", "buyer", "买家补充了售后凭证", description, userId);

        log.info("买家补充退款凭证 refundNo={}, userId={}", refundNo, userId);

        return true;
    }

    /**
     * 卖家补充凭证
     *
     * @param refundNo 退款编号
     * @param sellerId 卖家ID
     * @param evidenceImages 凭证图片JSON数组
     * @param description 凭证说明
     * @return 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean sellerSupplementEvidence(String refundNo, Long sellerId, String evidenceImages, String description) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验卖家权限
        if (!refundOrder.getSellerId().equals(sellerId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 终态（退款成功3、已关闭5）不允许补充凭证
        int status = refundOrder.getRefundStatus();
        if (status == 3 || status == 5) {
            throw new RuntimeException("当前状态不支持补充凭证");
        }

        // 4. 插入凭证记录到 refund_evidence 表
        RefundEvidence evidence = new RefundEvidence();
        evidence.setRefundNo(refundNo);
        evidence.setSubmitterType(2); // 2-卖家
        evidence.setSubmitterId(sellerId);
        evidence.setImages(evidenceImages);
        evidence.setDescription(description);
        evidence.setCreateTime(LocalDateTime.now());
        refundEvidenceMapper.insert(evidence);

        // 记录事件日志
        addEventLog(refundNo, "SELLER_SUPPLEMENT", "seller", "卖家补充了凭证材料", description, sellerId);

        log.info("卖家补充凭证 refundNo={}, sellerId={}", refundNo, sellerId);

        return true;
    }

    /**
     * 买家申请平台介入（卖家拒绝后可申请）
     *
     * @param refundNo 退款编号
     * @param userId 买家ID
     * @param reason 申请介入原因
     * @return 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean applyPlatformIntervention(String refundNo, Long userId, String reason) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验买家权限
        if (!refundOrder.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 只有"卖家已拒绝"状态可以申请平台介入
        if (refundOrder.getRefundStatus() != 6) {
            throw new RuntimeException("当前状态不支持申请平台介入");
        }

        // 4. 查询订单
        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 5. 更新退款单状态为"平台介入中"
        refundOrder.setRefundStatus(7); // 7-平台介入中
        refundOrder.setDescription(
            (refundOrder.getDescription() != null ? refundOrder.getDescription() : "")
            + "\n【申请平台介入】" + reason
        );
        refundOrderMapper.updateById(refundOrder);

        // 记录事件日志
        addEventLog(refundNo, "PLATFORM_INTERVENE", "buyer", "买家申请平台介入", reason, userId);

        // 6. 调用介入服务创建介入记录（这是关键！）
        String interventionNo = interventionService.applyIntervention(
            order.getOrderNo(),
            userId,
            1,  // 1-买家申请
            "卖家拒绝退款",  // 介入原因类型
            reason,  // 详细原因
            refundOrder.getEvidenceImages(),  // 证据图片
            "退款单号: " + refundNo  // 证据说明
        );

        log.info("买家申请平台介入成功 refundNo={}, userId={}, interventionNo={}",
            refundNo, userId, interventionNo);

        return true;
    }

    /**
     * 卖家确认收到退货，触发退款
     * 用于退货退款流程：买家寄回商品后，卖家确认收货
     *
     * @param refundNo 退款编号
     * @param sellerId 卖家ID
     * @return 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmReturn(String refundNo, Long sellerId) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验卖家身份
        if (!refundOrder.getSellerId().equals(sellerId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 校验退款类型必须是退货退款
        if (refundOrder.getRefundType() == null || refundOrder.getRefundType() != 2) {
            throw new RuntimeException("仅退货退款订单需要确认收货");
        }

        // 4. 校验状态必须是退款中(2)
        if (refundOrder.getRefundStatus() != 2) {
            throw new RuntimeException("当前状态不允许确认收货，需要状态为退款中");
        }

        // 5. 查询订单
        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 6. 校验订单状态必须是退货中(9)
        if (order.getOrderStatus() != 9) {
            throw new RuntimeException("订单状态异常，需要状态为退货中(9)，当前状态: " + order.getOrderStatus());
        }

        // 7. 更新订单状态为退货退款中(10)
        orderStateMachine.transition(
            order.getId(),
            OrderStatus.RETURN_REFUNDING,
            sellerId,
            2, // 卖家操作
            "卖家确认收到退货"
        );

        log.info("卖家确认收货，开始执行退款 refundNo={}, sellerId={}", refundNo, sellerId);

        // 8. 执行退款
        executeRefund(refundOrder);

        return true;
    }

    /**
     * 卖家拒绝收货（退货退款流程）
     * 退款单状态 → "卖家已拒绝"(6)
     * 订单状态 → "退款申请中"(5)
     * 买家后续可申请平台介入或撤销售后
     *
     * @param refundNo 退款编号
     * @param sellerId 卖家ID
     * @param reason   拒绝原因
     * @param sellerEvidenceImages 卖家凭证图片（JSON数组，可选）
     * @return 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean rejectReturn(String refundNo, Long sellerId,
                                String reason, String sellerEvidenceImages) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验卖家身份
        if (!refundOrder.getSellerId().equals(sellerId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 校验退款类型必须是退货退款
        if (refundOrder.getRefundType() == null || refundOrder.getRefundType() != 2) {
            throw new RuntimeException("仅退货退款订单支持拒绝收货");
        }

        // 4. 校验退款单状态必须是退款中(2)
        if (refundOrder.getRefundStatus() != 2) {
            throw new RuntimeException("当前状态不允许拒绝收货");
        }

        // 5. 查询订单
        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 6. 校验订单状态必须是退货中(9)
        if (order.getOrderStatus() != 9) {
            throw new RuntimeException("订单状态异常，当前状态: " + order.getOrderStatus());
        }

        // 7. 更新退款单状态为"卖家已拒绝"(6)
        refundOrder.setRefundStatus(6);
        refundOrder.setSellerResponse(reason != null ? reason : "卖家拒绝收货");
        refundOrder.setSellerResponseTime(LocalDateTime.now());
        if (sellerEvidenceImages != null && !sellerEvidenceImages.trim().isEmpty()) {
            refundOrder.setSellerEvidenceImages(sellerEvidenceImages);
        }
        refundOrderMapper.updateById(refundOrder);

        // 8. 记录事件日志
        addEventLog(refundNo, "REJECT_RETURN", "seller",
                    "卖家拒绝收货", reason, sellerId);

        // 9. 订单状态回到"退款申请中"(5)
        orderStateMachine.transition(
            order.getId(),
            OrderStatus.REFUND_REQUESTED,
            sellerId,
            2, // 卖家操作
            "卖家拒绝收货: " + reason
        );

        log.info("卖家拒绝收货 refundNo={}, sellerId={}, reason={}",
                 refundNo, sellerId, reason);
        return true;
    }

    /**
     * 执行退款（根据支付渠道分发到对应退款逻辑）
     *
     * @param refundOrder 退款单
     */
    private void executeRefund(RefundOrder refundOrder) {
        try {
            log.info("开始执行退款 refundNo={}, amount={}", refundOrder.getRefundNo(), refundOrder.getRefundAmount());

            // 1. 查询原支付订单信息
            PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(refundOrder.getPayOrderNo());
            if (paymentOrder == null) {
                log.error("执行退款失败，原支付订单不存在 payOrderNo={}", refundOrder.getPayOrderNo());
                refundOrder.setRefundStatus(4); // 退款失败
                refundOrder.setSellerResponse("原支付订单不存在");
                refundOrderMapper.updateById(refundOrder);
                return;
            }

            // 2. 根据支付渠道分发退款
            String payMethod = paymentOrder.getPayMethod();
            log.info("退款渠道分发 refundNo={}, payMethod={}", refundOrder.getRefundNo(), payMethod);

            switch (payMethod) {
                case "DOUGONG":
                    executeHuifuRefund(refundOrder, paymentOrder);
                    break;
                case "PLATFORM_WECHAT":
                    executeWechatRefund(refundOrder, paymentOrder);
                    break;
                default:
                    log.error("不支持的退款渠道 payMethod={}", payMethod);
                    refundOrder.setRefundStatus(4);
                    refundOrder.setSellerResponse("不支持的退款渠道: " + payMethod);
                    refundOrderMapper.updateById(refundOrder);
            }

        } catch (Exception e) {
            log.error("退款执行失败 refundNo={}", refundOrder.getRefundNo(), e);
            refundOrder.setRefundStatus(4); // 4-退款失败
            refundOrder.setSellerResponse("系统异常: " + e.getMessage());
            refundOrderMapper.updateById(refundOrder);
        }
    }

    /**
     * 汇付渠道退款（商品订单）
     */
    private void executeHuifuRefund(RefundOrder refundOrder, PaymentOrder paymentOrder) {
        String huifuId = paymentOrder.getMerchantNo();
        String refundNo = refundOrder.getRefundNo();
        String refundAmount = refundOrder.getRefundAmount().setScale(2).toPlainString();
        String orgHfSeqId = paymentOrder.getThirdPayNo(); // 原交易汇付流水号
        String orgReqSeqId = paymentOrder.getPayOrderNo(); // 原交易请求流水号

        // 原交易日期（yyyyMMdd格式）
        String orgReqDate = null;
        if (paymentOrder.getPayTime() != null) {
            orgReqDate = paymentOrder.getPayTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        } else if (paymentOrder.getCreateTime() != null) {
            orgReqDate = paymentOrder.getCreateTime().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        }

        log.info("调用汇付退款API huifuId={}, refundNo={}, amount={}, orgHfSeqId={}",
            huifuId, refundNo, refundAmount, orgHfSeqId);

        Map<String, Object> response = MerUtil.paymentScanpayRefund(
            huifuId,
            refundNo,
            refundAmount,
            orgReqDate,
            orgHfSeqId,
            orgReqSeqId,
            null,
            refundOrder.getRefundReason()
        );

        if (response == null) {
            log.error("汇付退款接口调用失败，返回空响应 refundNo={}", refundNo);
            refundOrder.setRefundStatus(4);
            refundOrder.setSellerResponse("汇付接口调用失败");
            refundOrderMapper.updateById(refundOrder);
            return;
        }

        String respCode = StrUtil.toString(response.get("resp_code"));
        String respDesc = StrUtil.toString(response.get("resp_desc"));
        String transStat = StrUtil.toString(response.get("trans_stat"));
        String hfSeqId = StrUtil.toString(response.get("hf_seq_id"));

        log.info("汇付退款响应 refundNo={}, respCode={}, transStat={}, hfSeqId={}",
            refundNo, respCode, transStat, hfSeqId);

        if ("00000000".equals(respCode) || "00000100".equals(respCode)) {
            if ("S".equals(transStat)) {
                handleRefundSuccess(refundOrder, hfSeqId);
            } else if ("P".equals(transStat)) {
                refundOrder.setRefundStatus(2); // 退款中
                if (StrUtil.isNotBlank(hfSeqId)) {
                    refundOrder.setThirdRefundNo(hfSeqId);
                }
                refundOrderMapper.updateById(refundOrder);
                log.info("退款请求已提交，等待回调 refundNo={}", refundNo);
            } else if ("F".equals(transStat)) {
                refundOrder.setRefundStatus(4);
                refundOrder.setSellerResponse("汇付退款失败: " + respDesc);
                refundOrderMapper.updateById(refundOrder);
                log.warn("退款失败 refundNo={}, reason={}", refundNo, respDesc);
            }
        } else {
            refundOrder.setRefundStatus(4);
            refundOrder.setSellerResponse("汇付退款失败: " + respCode + "|" + respDesc);
            refundOrderMapper.updateById(refundOrder);
            log.error("汇付退款接口返回错误 refundNo={}, respCode={}, respDesc={}", refundNo, respCode, respDesc);
        }
    }

    /**
     * 微信官方渠道退款（会员/代理商/卡密订单）
     * 参考 CommissionServiceImpl.callWechatEnterprisePayment() 实现
     * 使用手动SSL证书双向认证 + HttpsURLConnection 调用微信退款API
     */
    private void executeWechatRefund(RefundOrder refundOrder, PaymentOrder paymentOrder) {
        String refundNo = refundOrder.getRefundNo();
        log.info("调用微信官方退款API refundNo={}, amount={}, outTradeNo={}",
            refundNo, refundOrder.getRefundAmount(), paymentOrder.getPayOrderNo());

        // 1. 从数据库读取微信支付配置
        String wechatAppId = systemConfigService.getConfigValueByKey("wechat_pay_config_appid");
        String wechatMchId = systemConfigService.getConfigValueByKey("wechat_pay_config_code");
        String wechatApiKey = systemConfigService.getConfigValueByKey("wechat_pay_config_api_key");
        String certBase64 = systemConfigService.getConfigValueByKey("wechat_pay_config_api_ssl");

        if (wechatMchId == null || wechatMchId.isEmpty()) {
            throw new RuntimeException("微信支付商户号未配置(wechat_pay_config_code)");
        }
        if (wechatAppId == null || wechatAppId.isEmpty()) {
            throw new RuntimeException("微信支付AppID未配置(wechat_pay_config_appid)");
        }
        if (wechatApiKey == null || wechatApiKey.isEmpty()) {
            throw new RuntimeException("微信支付API密钥未配置(wechat_pay_config_api_key)");
        }
        if (certBase64 == null || certBase64.isEmpty()) {
            throw new RuntimeException("微信支付API证书未配置(wechat_pay_config_api_ssl)");
        }

        // 2. 构建退款请求参数
        BigDecimal refundAmount = refundOrder.getRefundAmount();
        BigDecimal totalAmount = paymentOrder.getPaymentAmount();

        Map<String, Object> params = new HashMap<>();
        params.put("appid", wechatAppId);
        params.put("mch_id", wechatMchId);
        params.put("nonce_str", generateNonceStr());
        params.put("out_trade_no", paymentOrder.getPayOrderNo());
        params.put("out_refund_no", refundNo);
        params.put("total_fee", totalAmount.multiply(new BigDecimal("100")).longValue());
        params.put("refund_fee", refundAmount.multiply(new BigDecimal("100")).longValue());
        params.put("op_user_id", wechatMchId);
        if (refundOrder.getRefundReason() != null && !refundOrder.getRefundReason().isEmpty()) {
            params.put("refund_desc", refundOrder.getRefundReason());
        }

        // 3. 计算签名
        String sign = calculateSign(params, wechatApiKey);
        params.put("sign", sign);

        // 4. 使用SSL证书发送请求
        try {
            byte[] certBytes = java.util.Base64.getDecoder().decode(certBase64);

            java.security.KeyStore keyStore = java.security.KeyStore.getInstance("PKCS12");
            keyStore.load(new java.io.ByteArrayInputStream(certBytes), wechatMchId.toCharArray());

            javax.net.ssl.KeyManagerFactory kmf = javax.net.ssl.KeyManagerFactory.getInstance(
                    javax.net.ssl.KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(keyStore, wechatMchId.toCharArray());

            javax.net.ssl.SSLContext sslContext = javax.net.ssl.SSLContext.getInstance("TLS");
            sslContext.init(kmf.getKeyManagers(), null, new java.security.SecureRandom());

            java.net.URL url = new java.net.URL("https://api.mch.weixin.qq.com/secapi/pay/refund");
            javax.net.ssl.HttpsURLConnection conn = (javax.net.ssl.HttpsURLConnection) url.openConnection();
            conn.setSSLSocketFactory(sslContext.getSocketFactory());
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/xml; charset=UTF-8");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(30000);

            String xmlBody = mapToXml(params);
            try (java.io.OutputStream os = conn.getOutputStream()) {
                os.write(xmlBody.getBytes("UTF-8"));
                os.flush();
            }

            String responseBody;
            try (java.io.InputStream is = conn.getInputStream();
                 java.io.BufferedReader reader = new java.io.BufferedReader(
                         new java.io.InputStreamReader(is, "UTF-8"))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                responseBody = sb.toString();
            }

            log.info("微信退款响应: {}", responseBody);

            // 5. 解析XML响应
            Map<String, String> responseMap = xmlToMap(responseBody);
            String returnCode = responseMap.get("return_code");
            String resultCode = responseMap.get("result_code");

            if ("SUCCESS".equals(returnCode) && "SUCCESS".equals(resultCode)) {
                String wxRefundId = responseMap.get("refund_id");
                handleRefundSuccess(refundOrder, wxRefundId);
                log.info("微信退款成功 refundNo={}, wxRefundId={}", refundNo, wxRefundId);
            } else {
                String errMsg = responseMap.getOrDefault("err_code_des",
                        responseMap.getOrDefault("return_msg", "未知错误"));
                refundOrder.setRefundStatus(4);
                refundOrder.setSellerResponse("微信退款失败: " + errMsg);
                refundOrderMapper.updateById(refundOrder);
                log.error("微信退款失败 refundNo={}, return_code={}, result_code={}, err_code={}, err_msg={}",
                    refundNo, returnCode, resultCode, responseMap.get("err_code"), errMsg);
            }

        } catch (Exception e) {
            log.error("微信退款接口异常 refundNo={}", refundNo, e);
            refundOrder.setRefundStatus(4);
            refundOrder.setSellerResponse("微信退款异常: " + e.getMessage());
            refundOrderMapper.updateById(refundOrder);
        }
    }

    // ==================== 微信支付工具方法（参考CommissionServiceImpl） ====================

    private String generateNonceStr() {
        return String.valueOf(System.currentTimeMillis());
    }

    private String calculateSign(Map<String, Object> params, String apiKey) {
        List<String> keys = new ArrayList<>(params.keySet());
        Collections.sort(keys);

        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            Object value = params.get(key);
            if (value != null && !"".equals(value.toString()) && !"sign".equals(key)) {
                sb.append(key).append("=").append(value).append("&");
            }
        }
        sb.append("key=").append(apiKey);
        return SecureUtil.md5(sb.toString()).toUpperCase();
    }

    private String mapToXml(Map<String, Object> params) {
        StringBuilder xml = new StringBuilder("<xml>");
        params.forEach((key, value) -> {
            xml.append("<").append(key).append(">");
            xml.append(value);
            xml.append("</").append(key).append(">");
        });
        xml.append("</xml>");
        return xml.toString();
    }

    private Map<String, String> xmlToMap(String xml) {
        Map<String, String> map = new HashMap<>();
        if (xml == null || xml.isEmpty()) return map;
        try {
            javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            javax.xml.parsers.DocumentBuilder builder = factory.newDocumentBuilder();
            org.w3c.dom.Document doc = builder.parse(new org.xml.sax.InputSource(new java.io.StringReader(xml)));
            org.w3c.dom.NodeList nodeList = doc.getDocumentElement().getChildNodes();
            for (int i = 0; i < nodeList.getLength(); i++) {
                org.w3c.dom.Node node = nodeList.item(i);
                if (node.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE) {
                    map.put(node.getNodeName(), node.getTextContent());
                }
            }
        } catch (Exception e) {
            log.error("解析微信XML响应失败", e);
        }
        return map;
    }

    /**
     * 处理退款成功（同步返回成功时调用）
     */
    private void handleRefundSuccess(RefundOrder refundOrder, String hfSeqId) {
        refundOrder.setRefundStatus(3); // 退款成功
        refundOrder.setThirdRefundNo(hfSeqId);
        refundOrder.setRefundTime(LocalDateTime.now());
        refundOrderMapper.updateById(refundOrder);

        // 记录事件日志
        addEventLog(refundOrder.getRefundNo(), "REFUND_SUCCESS", "system", "退款成功，退款金额已原路返回", null, null);

        // 更新订单退款金额和状态
        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());
        if (order != null) {
            updateOrderAfterRefund(order, refundOrder.getRefundAmount());

            // 根据退款类型和实际退款情况确定最终状态
            // updateOrderAfterRefund已正确计算：全额退款→REFUNDED(7), 部分退款→PARTIAL_REFUNDED(17)
            OrderStatus finalStatus;
            if (refundOrder.getRefundType() != null && refundOrder.getRefundType() == 2) {
                finalStatus = OrderStatus.RETURN_COMPLETED;  // 退货完成(11)
            } else {
                finalStatus = OrderStatus.fromCode(order.getOrderStatus());
                if (finalStatus == null) {
                    finalStatus = OrderStatus.REFUNDED;
                }
            }

            orderStateMachine.transition(
                order.getId(),
                finalStatus,
                null,
                3, // 系统操作
                finalStatus == OrderStatus.PARTIAL_REFUNDED ? "部分退款成功" : "退款成功"
            );
        }

        log.info("执行退款成功 refundNo={}, hfSeqId={}", refundOrder.getRefundNo(), hfSeqId);
    }

    /**
     * 退款成功后更新订单
     */
    private void updateOrderAfterRefund(OrderInfo order, BigDecimal thisRefundAmount) {
        // 1. 累加已退款金额
        BigDecimal currentRefunded = order.getRefundAmount() != null ? order.getRefundAmount() : BigDecimal.ZERO;
        BigDecimal totalRefunded = currentRefunded.add(thisRefundAmount);
        order.setRefundAmount(totalRefunded);

        // 2. 更新支付状态
        if (totalRefunded.compareTo(order.getTotalAmount()) >= 0) {
            order.setPayStatus(3); // 全额退款
            order.setOrderStatus(OrderStatus.REFUNDED.getCode()); // 已退款（终态）
        } else {
            order.setPayStatus(2); // 部分退款
            order.setOrderStatus(OrderStatus.PARTIAL_REFUNDED.getCode()); // 部分退款（可继续售后）
        }

        // 3. 记录退款时间
        order.setRefundTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());

        orderInfoMapper.updateById(order);

        log.info("订单退款金额更新: orderNo={}, refundAmount={}, payStatus={}",
            order.getOrderNo(), totalRefunded, order.getPayStatus());
    }

    /**
     * 分页查询退款列表
     *
     * @param userId 用户ID
     * @param role 用户角色（buyer-买家视角，seller-卖家视角）
     * @param status 退款状态（all/pending/approved/rejected/completed）
     * @param page 页码
     * @param pageSize 每页数量
     * @return 退款列表
     */
    public Map<String, Object> getRefundList(Long userId, String role, String status,
                                             Integer page, Integer pageSize) {
        log.info("查询退款列表 userId={}, role={}, status={}, page={}, pageSize={}",
                userId, role, status, page, pageSize);

        Page<RefundOrder> pageParam = new Page<>(page, pageSize);
        LambdaQueryWrapper<RefundOrder> wrapper = new LambdaQueryWrapper<>();

        // 根据角色筛选
        if ("buyer".equals(role)) {
            wrapper.eq(RefundOrder::getUserId, userId);
        } else if ("seller".equals(role)) {
            wrapper.eq(RefundOrder::getSellerId, userId);
        } else {
            // 默认买家视角
            wrapper.eq(RefundOrder::getUserId, userId);
        }

        // 根据状态筛选（使用新的refund_status状态码）
        if (status != null && !"all".equals(status)) {
            switch (status) {
                case "pending":
                    wrapper.eq(RefundOrder::getRefundStatus, 1); // 1-申请中
                    break;
                case "processing":
                    wrapper.eq(RefundOrder::getRefundStatus, 2); // 2-退款中
                    break;
                case "completed":
                    wrapper.eq(RefundOrder::getRefundStatus, 3); // 3-退款成功
                    break;
                case "failed":
                    wrapper.eq(RefundOrder::getRefundStatus, 4); // 4-退款失败
                    break;
                case "closed":
                    wrapper.eq(RefundOrder::getRefundStatus, 5); // 5-已关闭
                    break;
            }
        }

        wrapper.orderByDesc(RefundOrder::getCreateTime);

        Page<RefundOrder> result = refundOrderMapper.selectPage(pageParam, wrapper);

        // 组装返回结果，包含订单信息
        List<Map<String, Object>> items = new ArrayList<>();
        for (RefundOrder refund : result.getRecords()) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", refund.getId());
            item.put("refundNo", refund.getRefundNo());
            item.put("orderNo", refund.getBizOrderNo());
            item.put("refundAmount", refund.getRefundAmount());
            item.put("refundReason", refund.getRefundReason());
            item.put("refundStatus", refund.getRefundStatus());
            item.put("statusText", getStatusText(refund.getRefundStatus()));
            item.put("refundType", refund.getRefundType());
            item.put("refundTypeText", refund.getRefundType() == 1 ? "仅退款" : "退货退款");
            item.put("createTime", refund.getCreateTime());
            item.put("refundTime", refund.getRefundTime());

            // 查询订单信息
            OrderInfo order = orderInfoMapper.selectById(refund.getOrderId());
            if (order != null) {
                Map<String, Object> productInfo = new HashMap<>();
                productInfo.put("name", order.getProductName());
                productInfo.put("image", order.getProductImage());
                productInfo.put("quantity", order.getQuantity());
                item.put("productInfo", productInfo);
            }

            items.add(item);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("items", items);
        response.put("total", result.getTotal());
        response.put("hasNext", result.getCurrent() < result.getPages());

        log.info("查询退款列表完成 total={}, current={}, pages={}",
                result.getTotal(), result.getCurrent(), result.getPages());

        return response;
    }

    /**
     * 获取退款状态文本
     *
     * @param status 状态码
     * @return 状态文本
     */
    private String getStatusText(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 1: return "申请中";
            case 2: return "退款中";
            case 3: return "退款成功";
            case 4: return "退款失败";
            case 5: return "已关闭";
            case 6: return "卖家已拒绝";
            case 7: return "平台介入中";
            default: return "未知";
        }
    }

    /**
     * 生成退款编号
     *
     * @return 退款编号
     */
    private String generateRefundNo() {
        // 格式: REF + 时间戳 + 随机数
        return "REF" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    /**
     * 查询退款事件日志
     *
     * @param refundNo 退款单号
     * @return 事件日志列表（按时间正序）
     */
    public List<RefundEventLog> getEventLogs(String refundNo) {
        return refundEventLogMapper.selectByRefundNo(refundNo);
    }

    /**
     * 添加退款事件日志
     */
    private void addEventLog(String refundNo, String eventType, String eventRole,
                             String eventDesc, String eventDetail, Long operatorId) {
        try {
            RefundEventLog eventLog = new RefundEventLog();
            eventLog.setRefundNo(refundNo);
            eventLog.setEventType(eventType);
            eventLog.setEventRole(eventRole);
            eventLog.setEventDesc(eventDesc);
            eventLog.setEventDetail(eventDetail);
            eventLog.setOperatorId(operatorId);
            eventLog.setCreateTime(LocalDateTime.now());
            refundEventLogMapper.insert(eventLog);
        } catch (Exception e) {
            // 事件日志记录失败不影响主流程
            log.warn("记录退款事件日志失败 refundNo={}, eventType={}: {}", refundNo, eventType, e.getMessage());
        }
    }
}
