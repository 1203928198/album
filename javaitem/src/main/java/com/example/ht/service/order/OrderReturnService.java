package com.example.ht.service.order;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.RefundOrder;
import com.example.ht.entity.UserAddress;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.mapper.UserAddressMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 退货服务
 * 处理退货退款流程中的物流相关操作
 *
 * @author Claude
 * @date 2026-02-09
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderReturnService {

    private final RefundOrderMapper refundOrderMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final UserAddressMapper userAddressMapper;
    private final OrderStateMachine orderStateMachine;
    private final OrderRefundService orderRefundService;

    /**
     * 买家提交退货物流信息
     *
     * @param refundNo 退款单号
     * @param userId 买家ID
     * @param expressCompany 快递公司
     * @param expressNo 快递单号
     * @param remark 备注
     * @return 提交结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean submitReturnShipping(String refundNo, Long userId,
                                       String expressCompany, String expressNo, String remark) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验买家权限
        if (!refundOrder.getUserId().equals(userId)) {
            throw new RuntimeException("无权操作此退款单");
        }

        // 3. 校验必须是退货退款类型
        if (refundOrder.getRefundType() == null || refundOrder.getRefundType() != 2) {
            throw new RuntimeException("此退款单不是退货退款类型");
        }

        // 4. 校验状态必须是退款中(2) 且订单状态为退货中(9)
        if (refundOrder.getRefundStatus() != 2) {
            throw new RuntimeException("当前状态不允许提交物流信息");
        }

        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 订单状态 8(退货申请中) 或 9(退货中) 都可以填写物流
        if (order.getOrderStatus() != 8 && order.getOrderStatus() != 9) {
            throw new RuntimeException("订单状态异常，不允许提交物流信息");
        }

        // 5. 更新退款单物流信息
        refundOrder.setReturnExpressCompany(expressCompany);
        refundOrder.setReturnExpressNo(expressNo);
        // 仅首次填写时设置发货时间，修改物流时保留原始发货时间
        if (refundOrder.getReturnShipTime() == null) {
            refundOrder.setReturnShipTime(LocalDateTime.now());
        }
        refundOrder.setReturnRemark(remark);
        refundOrder.setUpdateTime(LocalDateTime.now());
        refundOrderMapper.updateById(refundOrder);

        // 6. 更新订单状态为退货中(9)
        if (order.getOrderStatus() == 8) {
            orderStateMachine.transition(
                order.getId(),
                OrderStatus.RETURNING,
                userId,
                1, // 买家操作
                "买家已寄出退货: " + expressCompany + " " + expressNo
            );
        }

        log.info("买家{}退货物流 refundNo={}, expressCompany={}, expressNo={}",
            order.getOrderStatus() == 9 ? "修改" : "提交", refundNo, expressCompany, expressNo);

        return true;
    }

    /**
     * 查询退货物流信息
     *
     * @param refundNo 退款单号
     * @param userId 用户ID
     * @return 物流信息
     */
    public Map<String, Object> getReturnLogistics(String refundNo, Long userId) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验用户权限（买家或卖家都可以查看）
        if (!refundOrder.getUserId().equals(userId) && !refundOrder.getSellerId().equals(userId)) {
            throw new RuntimeException("无权查看此退款单物流信息");
        }

        // 3. 构建返回数据
        Map<String, Object> result = new HashMap<>();
        result.put("refundNo", refundOrder.getRefundNo());
        result.put("expressCompany", refundOrder.getReturnExpressCompany());
        result.put("expressNo", refundOrder.getReturnExpressNo());
        result.put("shipTime", refundOrder.getReturnShipTime());
        result.put("remark", refundOrder.getReturnRemark());

        // TODO: 可以对接第三方物流查询API获取实时物流轨迹
        // result.put("traces", getLogisticsTraces(expressCompany, expressNo));

        return result;
    }

    /**
     * 卖家确认收到退货
     * 委托给 OrderRefundService.confirmReturn 处理
     *
     * @param refundNo 退款单号
     * @param sellerId 卖家ID
     * @return 处理结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmReturn(String refundNo, Long sellerId) {
        return orderRefundService.confirmReturn(refundNo, sellerId);
    }

    /**
     * 获取卖家退货地址
     *
     * @param refundNo 退款单号
     * @param userId 用户ID
     * @return 退货地址信息
     */
    public Map<String, Object> getSellerReturnAddress(String refundNo, Long userId) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验用户权限（买家和卖家都可以查看退货地址）
        if (!refundOrder.getUserId().equals(userId) && !refundOrder.getSellerId().equals(userId)) {
            throw new RuntimeException("无权查看此退款单");
        }

        // 3. 查询卖家默认发货/退货地址
        UserAddress sellerAddress = userAddressMapper.selectOne(
            new QueryWrapper<UserAddress>()
                .eq("user_id", refundOrder.getSellerId())
                .eq("address_type", 1)
                .eq("is_default", 1)
                .eq("deleted", 0)
        );

        if (sellerAddress == null) {
            // 降级：如果没有 address_type=1 的默认地址，尝试查任意 address_type=1 的地址
            sellerAddress = userAddressMapper.selectOne(
                new QueryWrapper<UserAddress>()
                    .eq("user_id", refundOrder.getSellerId())
                    .eq("address_type", 1)
                    .eq("deleted", 0)
                    .orderByDesc("update_time")
                    .last("LIMIT 1")
            );
        }

        if (sellerAddress == null) {
            throw new RuntimeException("卖家未设置退货地址");
        }

        // 4. 构建返回数据
        Map<String, Object> result = new HashMap<>();
        result.put("name", sellerAddress.getName());
        result.put("phone", sellerAddress.getPhone());
        result.put("province", sellerAddress.getProvince());
        result.put("city", sellerAddress.getCity());
        result.put("area", sellerAddress.getArea());
        result.put("address", sellerAddress.getAddress());
        result.put("fullAddress", sellerAddress.getProvince() + sellerAddress.getCity()
            + sellerAddress.getArea() + sellerAddress.getAddress());

        return result;
    }

    /**
     * 获取退货退款详情
     *
     * @param refundNo 退款单号
     * @param userId 用户ID
     * @return 退货退款详情
     */
    public Map<String, Object> getReturnDetail(String refundNo, Long userId) {
        // 1. 查询退款单
        RefundOrder refundOrder = refundOrderMapper.selectByRefundNo(refundNo);
        if (refundOrder == null) {
            throw new RuntimeException("退款单不存在");
        }

        // 2. 校验用户权限
        boolean isBuyer = refundOrder.getUserId().equals(userId);
        boolean isSeller = refundOrder.getSellerId().equals(userId);
        if (!isBuyer && !isSeller) {
            throw new RuntimeException("无权查看此退款单");
        }

        // 3. 查询订单信息
        OrderInfo order = orderInfoMapper.selectById(refundOrder.getOrderId());

        // 4. 构建返回数据
        Map<String, Object> result = new HashMap<>();

        // 基本信息
        result.put("refundNo", refundOrder.getRefundNo());
        result.put("orderNo", refundOrder.getBizOrderNo());
        result.put("refundType", refundOrder.getRefundType());
        result.put("refundTypeText", refundOrder.getRefundType() == 1 ? "仅退款" : "退货退款");
        result.put("refundStatus", refundOrder.getRefundStatus());
        result.put("refundStatusText", getRefundStatusText(refundOrder.getRefundStatus()));
        result.put("refundAmount", refundOrder.getRefundAmount());
        result.put("refundReason", refundOrder.getRefundReason());
        result.put("description", refundOrder.getDescription());
        result.put("evidenceImages", refundOrder.getEvidenceImages());
        result.put("createTime", refundOrder.getCreateTime());

        // 卖家回复
        result.put("sellerResponse", refundOrder.getSellerResponse());
        result.put("sellerResponseTime", refundOrder.getSellerResponseTime());

        // 退货物流信息
        result.put("expressCompany", refundOrder.getReturnExpressCompany());
        result.put("expressNo", refundOrder.getReturnExpressNo());
        result.put("shipTime", refundOrder.getReturnShipTime());
        result.put("returnRemark", refundOrder.getReturnRemark());

        // 订单信息
        if (order != null) {
            result.put("orderStatus", order.getOrderStatus());
            result.put("orderStatusText", getOrderStatusText(order.getOrderStatus()));

            Map<String, Object> productInfo = new HashMap<>();
            productInfo.put("name", order.getProductName());
            productInfo.put("image", order.getProductImage());
            productInfo.put("price", order.getUnitPrice());
            productInfo.put("quantity", order.getQuantity());
            result.put("productInfo", productInfo);
        }

        // 卖家退货地址（买家需要看到）
        if (isBuyer && refundOrder.getRefundType() == 2) {
            try {
                Map<String, Object> sellerAddress = getSellerReturnAddress(refundNo, userId);
                result.put("sellerReturnAddress", sellerAddress);
            } catch (Exception e) {
                log.warn("获取卖家退货地址失败 refundNo={}", refundNo, e);
            }
        }

        return result;
    }

    /**
     * 获取退款状态文本
     */
    private String getRefundStatusText(Integer status) {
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
     * 获取订单状态文本
     */
    private String getOrderStatusText(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 0: return "待支付";
            case 1: return "待发货";
            case 2: return "待收货";
            case 3: return "已完成";
            case 4: return "已取消";
            case 5: return "退款申请中";
            case 6: return "退款中";
            case 7: return "已退款";
            case 8: return "退货申请中";
            case 9: return "退货中";
            case 10: return "退货退款中";
            case 11: return "退货完成";
            default: return "未知";
        }
    }
}
