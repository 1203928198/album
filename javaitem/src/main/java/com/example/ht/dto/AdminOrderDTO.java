package com.example.ht.dto;

import com.example.ht.entity.OrderItem;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 管理后台订单信息DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminOrderDTO {

    /**
     * 订单ID
     */
    private Long id;

    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 买家ID
     */
    private Long buyerId;

    /**
     * 买家昵称
     */
    private String buyerNickname;

    /**
     * 卖家ID
     */
    private Long sellerId;

    /**
     * 卖家昵称
     */
    private String sellerNickname;

    /**
     * 商品ID
     */
    private Long productId;

    /**
     * 商品名称
     */
    private String productName;

    /**
     * 商品图片
     */
    private String productImage;

    /**
     * 商品规格
     */
    private String productSpec;

    /**
     * 单价
     */
    private BigDecimal unitPrice;

    /**
     * 数量
     */
    private Integer quantity;

    /**
     * 总金额
     */
    private BigDecimal totalAmount;

    /**
     * 订单状态：0-待付款，1-待发货，2-待收货，3-已完成，4-已取消
     */
    private Integer orderStatus;

    /**
     * 订单状态文本
     */
    private String orderStatusText;

    /**
     * 支付状态：0-未支付，1-已支付，2-已退款
     */
    private Integer payStatus;
    /**
     * 支付渠道：DOUGONG-汇付,PLATFORM_WECHAT-平台微信,WECHAT_MP-直连微信等
     */
    private String payMethod;

    /**
     * 实际支付方式：WECHAT-微信支付,ALIPAY-支付宝支付,UNIONPAY-银联,DCEP-数字人民币,DOUYIN-抖音支付
     */
    private String payType;

    /**
     * 支付状态文本
     */
    private String payStatusText;

    /**
     * 收货地址
     */
    private String address;

    /**
     * 联系电话
     */
    private String phone;

    /**
     * 创建时间
     */
    private String createTime;

    /**
     * 更新时间
     */
    private String updateTime;

    /**
     * 支付时间
     */
    private String payTime;

    /**
     * 发货时间
     */
    private String shipTime;

    /**
     * 确认收货时间
     */
    private String confirmTime;

    /**
     * 取消时间
     */
    private String cancelTime;

    /**
     * 取消原因
     */
    private String cancelReason;
    
    /**
     * 收货人信息JSON
     */
    private String receiverInfo;
    
    /**
     * 订单备注
     */
    private String remark;
    
    /**
     * 物流公司
     */
    private String logisticsCompany;
    
    /**
     * 物流单号
     */
    private String trackingNumber;
    
    /**
     * 支付流水号
     */
    private String transactionId;

    // ========== 支付订单详细信息（来自 payment_order 表） ==========

    /**
     * 支付订单号
     */
    private String payOrderNo;

    /**
     * 汇付流水号（第三方支付流水号）
     */
    private String thirdPayNo;

    /**
     * 微信/支付宝原始交易号
     */
    private String channelTradeNo;

    /**
     * 用户账单商户订单号
     */
    private String partyOrderId;

    /**
     * 消费者实付金额
     */
    private BigDecimal payAmt;

    /**
     * 结算金额
     */
    private BigDecimal settlementAmt;

    /**
     * 手续费金额
     */
    private BigDecimal feeAmount;

    /**
     * 实际支付金额
     */
    private BigDecimal actualAmount;

    /**
     * 明细信息
     */
    private List<OrderItem> orderItems;

    // ========== 退货物流信息（退货退款类型） ==========

    /**
     * 退款单号
     */
    private String refundNo;

    /**
     * 退款类型: 1-仅退款, 2-退货退款
     */
    private Integer refundType;

    /**
     * 退款状态
     */
    private Integer refundStatus;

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

    // ========== 退款原因信息 ==========

    /**
     * 退款原因
     */
    private String refundReason;

    /**
     * 退款金额
     */
    private BigDecimal refundAmount;

    /**
     * 退款说明
     */
    private String refundDescription;

    // ========== 平台介入/判决信息 ==========

    /**
     * 介入编号
     */
    private String interventionNo;

    /**
     * 介入状态: 0-待受理, 1-处理中, 2-待判决, 3-已判决, 4-已关闭
     */
    private Integer interventionStatus;

    /**
     * 判决结果: 1-支持买家, 2-支持卖家, 3-部分退款
     */
    private Integer judgmentResult;

    /**
     * 判决结果文本
     */
    private String judgmentResultText;

    /**
     * 判决退款金额（部分退款时）
     */
    private BigDecimal compensationAmount;

    /**
     * 判决说明
     */
    private String judgmentDesc;

    /**
     * 判决时间
     */
    private String judgmentTime;

    // ========== 清关实名信息 ==========

    /**
     * 是否需要买家实名：0/1 或 true/false
     */
    private Boolean identityRequired;

    /**
     * 买家清关实名姓名
     */
    private String buyerRealName;

    /**
     * 买家身份证号（脱敏）
     */
    private String buyerIdCardMasked;
}