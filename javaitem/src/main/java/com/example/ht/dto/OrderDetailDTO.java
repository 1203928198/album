package com.example.ht.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单详情DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
public class OrderDetailDTO {

    /**
     * 订单ID
     */
    private Long id;

    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 买家用户ID
     */
    private Long userId;

    /**
     * 买家用户名
     */
    private String userName;

    /**
     * 买家头像
     */
    private String userAvatar;

    /**
     * 卖家用户ID
     */
    private Long sellerId;

    /**
     * 卖家用户名
     */
    private String sellerName;

    /**
     * 卖家头像
     */
    private String sellerAvatar;

    /** 多商品：订单项明细 */
    /** 物流公司（单包裹） */
    private String logisticsCompany;

    /** 运单号（单包裹） */
    private String trackingNo;

    /** 多包裹（可选） */
    private java.util.List<PackageDTO> packages;

    @Data
    public static class PackageDTO {
        private String logisticsCompany;
        private String trackingNo;
        private java.util.List<OrderItemDTO> items;
    }

    private java.util.List<OrderItemDTO> items;

    @Data
    public static class OrderItemDTO {
        private Long id;
        private Long productId;
        private String productName;
        private String productImage;
        private String productSpec;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalAmount;
        // 交易快照字段
        private String productDesc;
        private BigDecimal originalPrice;
        private Long sellerId;
        private String sellerNickname;
        private String sellerAvatar;
    }

    /**
     * 运费
     */
    private BigDecimal shippingFee;

    /**
     * 总金额
     */
    private BigDecimal totalAmount;

    /**
     * 支付方式：WECHAT_MP,ALIPAY_MP,BALANCE等
     */
    private String payMethod;

    /**
     * 微信交易号（第三方支付流水号）
     */
    private String transactionId;

    /**
     * 订单类型：1-商品订单，2-会员订单，3-代理商订单
     */
    private Integer orderType;

    /**
     * 订单状态：0-待付款，1-待发货，2-待收货，3-已完成，4-已取消，5-退款中，6-已退款
     */
    private Integer orderStatus;

    /**
     * 订单状态描述
     */
    private String orderStatusDesc;

    /**
     * 支付时间
     */
    private String payTime;

    /**
     * 发货时间
     */
    private String shipTime;

    /**
     * 收货时间
     */
    private String receiveTime;

    /**
     * 取消时间
     */
    private String cancelTime;

    /**
     * 取消原因
     */
    private String cancelReason;

    /**
     * 退款原因
     */
    private String refundReason;

    /**
     * 退款类型: 1-仅退款, 2-退货退款
     */
    private Integer refundType;

    /**
     * 退款金额（当前申请的退款金额）
     */
    private BigDecimal refundAmount;

    /**
     * 已退款金额（订单实际已完成退款的金额，用于计算可退余额）
     */
    private BigDecimal refundedAmount;

    /**
     * 退款时间
     */
    private String refundTime;

    /**
     * 退款单号
     */
    private String refundNo;

    /**
     * 退款单状态: 1-申请中, 2-退款中, 3-退款成功, 4-退款失败, 5-已关闭, 6-卖家已拒绝
     */
    private Integer refundStatus;

    /**
     * 退款单状态描述
     */
    private String refundStatusDesc;

    /**
     * 退款申请时间
     */
    private String refundApplyTime;

    /**
     * 卖家回复（拒绝原因等）
     */
    private String sellerResponse;

    /**
     * 退款说明
     */
    private String refundDescription;
    
    /**
     * 退款凭证图片
     */
    private String refundProofImages;

    /**
     * 收货地址ID
     */
    private Long addressId;

    /**
     * 收货人信息
     */
    private String receiverInfo;

    /**
     * 是否要求清关实名信息。
     */
    private Boolean identityRequired;

    /**
     * 配送方式：express-快递 / pickup-自提
     */
    private String deliveryType;

    /**
     * 提货点ID快照
     */
    private Long pickupPointId;

    /**
     * 提货点名称快照
     */
    private String pickupPointName;

    private String pickupPointAddress;
    private String pickupPointPhone;
    private String pickupWarehouseName;
    private String pickupVerifyCode;
    private Boolean pickupVerified;
    private String pickupVerifyTime;
    private java.math.BigDecimal pickupLatitude;
    private java.math.BigDecimal pickupLongitude;

    /**
     * 自提客户姓名
     */
    private String pickupContactName;

    /**
     * 自提客户手机号
     */
    private String pickupContactPhone;

    /**
     * 清关实名姓名。
     */
    private String buyerRealName;

    /**
     * 清关实名身份证号，仅返回脱敏值。
     */
    private String buyerIdCardMasked;

    /**
     * 订单备注
     */
    private String remark;

    /**
     * 卖家退货地址信息（JSON字符串）
     */
    private String sellerReturnAddress;

    /**
     * 退货快递公司
     */
    private String returnExpressCompany;

    /**
     * 退货快递单号
     */
    private String returnExpressNo;

    /**
     * 退货发货时间
     */
    private String returnShipTime;

    /**
     * 创建时间
     */
    private String createTime;

    /**
     * 更新时间
     */
    private String updateTime;

    // ===== 系统配置（从 system_config 表读取，供前端倒计时使用） =====

    /**
     * 自动确认收货天数（config_key: order_auto_confirm_days）
     */
    private Integer autoConfirmDays;

    /**
     * 退款自动同意小时数（config_key: order_refund_auto_approve_hours）
     */
    private Integer refundAutoApproveHours;

    /**
     * 售后期限天数（config_key: order_after_sale_days）
     */
    private Integer afterSaleDays;
}
