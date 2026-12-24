package com.example.ht.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 支付模块退款订单实体类
 * 与entity.RefundOrder区分，用于完整的支付退款流程
 *
 * @author ht
 * @since 2024-01-01
 *
 * @deprecated 此类已废弃，请使用 {@link com.example.ht.entity.RefundOrder} 代替。
 * <p>废弃原因：</p>
 * <ul>
 *   <li>此类只有14个字段，缺少seller_id、evidence_images、seller_response等关键字段</li>
 *   <li>小程序前端已全部对接OrderRefundService (使用RefundOrder实体)</li>
 *   <li>RefundOrder有完整的买家申请→卖家审批→平台介入流程支持</li>
 * </ul>
 * <p>两个实体类映射同一张数据库表refund_order，保留此类仅用于历史数据兼容。</p>
 * @see com.example.ht.entity.RefundOrder
 */
@Deprecated
@Data
@TableName("refund_order")
public class PaymentRefundOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 退款单号
     */
    private String refundNo;

    /**
     * 原支付订单号
     */
    private String payOrderNo;

    /**
     * 业务订单号
     */
    private String bizOrderNo;

    /**
     * 申请退款用户ID
     */
    private Long userId;

    /**
     * 退款金额
     */
    private BigDecimal refundAmount;

    /**
     * 退款原因
     */
    private String refundReason;

    /**
     * 退款状态：1-申请中，2-退款中，3-退款成功，4-退款失败，5-已关闭
     */
    private Integer refundStatus;

    /**
     * 第三方退款流水号
     */
    private String thirdRefundNo;

    /**
     * 退款完成时间
     */
    private LocalDateTime refundTime;

    /**
     * 操作人ID（管理员审核）
     */
    private Long operatorId;

    /**
     * 审核时间
     */
    private LocalDateTime auditTime;

    /**
     * 审核备注
     */
    private String auditRemark;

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
