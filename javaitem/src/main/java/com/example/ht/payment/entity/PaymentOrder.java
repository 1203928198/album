package com.example.ht.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付订单实体类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@TableName("payment_order")
public class PaymentOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 支付订单号（系统生成）
     */
    private String payOrderNo;

    /**
     * 业务订单号（关联order_info.order_no）
     */
    private String bizOrderNo;

    /**
     * 付款用户ID
     */
    private Long userId;

    /**
     * 收款商户ID（商家进件后的用户ID）
     */
    private Long merchantId;

    /**
     * 商户号（进件后的商户号）
     */
    private String merchantNo;

    /**
     * 支付金额
     */
    private BigDecimal paymentAmount;

    /**
     * 实际支付金额（可能有优惠）
     */
    private BigDecimal actualAmount;

    /**
     * 消费者实付金额（汇付回调pay_amt）
     */
    private BigDecimal payAmt;

    /**
     * 结算金额（汇付回调settlement_amt）
     */
    private BigDecimal settlementAmt;

    /**
     * 手续费金额（汇付回调fee_amount）
     */
    private BigDecimal feeAmount;

    /**
     * 借贷记标识：D-借记卡，C-贷记卡，0-其他
     */
    private String debitType;

    /**
     * 通知类型：1-通道通知，2-账务通知
     */
    private Integer notifyType;

    /**
     * 币种
     */
    private String currency;

    /**
     * 支付渠道：DOUGONG-汇付,PLATFORM_WECHAT-平台微信,WECHAT_MP-直连微信， WECHAT_VIRTUAL_PAY- 微信虚拟支付
     */
    private String payMethod;

    /**
     * 实际支付方式：WECHAT-微信支付,ALIPAY-支付宝支付,UNIONPAY-银联,DCEP-数字人民币,DOUYIN-抖音支付
     */
    private String payType;

    /**
     * 支付场景：MINI_PROGRAM,APP,H5,PC等
     */
    private String payScene;

    /**
     * 支付状态：1-待支付，2-支付中，3-支付成功，4-支付失败，5-已关闭，6-已退款
     */
    private Integer payStatus;

    /**
     * 第三方支付流水号
     */
    private String thirdPayNo;

    /**
     * 渠道交易号（微信/支付宝原始交易号，汇付回调out_trans_id）
     */
    private String channelTradeNo;

    /**
     * 用户账单商户订单号（汇付回调party_order_id）
     */
    private String partyOrderId;

    /**
     * 预支付交易会话标识
     */
    private String prepayId;

    /**
     * 支付参数JSON（调起支付所需参数）
     */
    private String payParams;

    /**
     * 支付完成时间
     */
    private LocalDateTime payTime;

    /**
     * 订单过期时间
     */
    private LocalDateTime expireTime;

    /**
     * 支付主题
     */
    private String subject;

    /**
     * 支付描述
     */
    private String body;

    /**
     * 附加数据
     */
    private String attach;

    /**
     * 客户端IP
     */
    private String clientIp;

    /**
     * 备注
     */
    private String remark;

    /**
     * 回调次数统计
     */
    private Integer callbackCount;

    /**
     * 最后回调时间
     */
    private LocalDateTime lastCallbackTime;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}