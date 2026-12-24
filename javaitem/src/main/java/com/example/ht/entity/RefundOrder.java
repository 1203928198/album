package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款订单实体
 * 与数据库 refund_order 表字段一一对应
 *
 * @author ysg
 * @date 2025-11-30
 * @update 2026-02-09 重构：字段与数据库完全对应
 */
@Data
@TableName("refund_order")
public class RefundOrder {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 退款单号
     */
    @TableField("refund_no")
    private String refundNo;

    /**
     * 支付订单号
     */
    @TableField("pay_order_no")
    private String payOrderNo;

    /**
     * 业务订单号
     */
    @TableField("biz_order_no")
    private String bizOrderNo;

    /**
     * 订单ID
     */
    @TableField("order_id")
    private Long orderId;

    /**
     * 买家ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 卖家ID
     */
    @TableField("seller_id")
    private Long sellerId;

    /**
     * 退款类型: 1-仅退款, 2-退货退款
     */
    @TableField("refund_type")
    private Integer refundType;

    /**
     * 退款金额
     */
    @TableField("refund_amount")
    private BigDecimal refundAmount;

    /**
     * 退款原因
     */
    @TableField("refund_reason")
    private String refundReason;

    /**
     * 证据图片（JSON数组）
     */
    @TableField("evidence_images")
    private String evidenceImages;

    /**
     * 补充凭证图片（JSON数组）
     */
    @TableField("supplement_images")
    private String supplementImages;

    /**
     * 补充凭证说明
     */
    @TableField("supplement_description")
    private String supplementDescription;

    /**
     * 补充凭证时间
     */
    @TableField("supplement_time")
    private LocalDateTime supplementTime;

    /**
     * 退款说明
     */
    @TableField("description")
    private String description;

    /**
     * 退款状态: 1-申请中, 2-退款中, 3-退款成功, 4-退款失败, 5-已关闭
     */
    @TableField("refund_status")
    private Integer refundStatus;

    /**
     * 第三方退款流水号
     */
    @TableField("third_refund_no")
    private String thirdRefundNo;

    /**
     * 退款完成时间
     */
    @TableField("refund_time")
    private LocalDateTime refundTime;

    /**
     * 操作人ID
     */
    @TableField("operator_id")
    private Long operatorId;

    /**
     * 审核时间
     */
    @TableField("audit_time")
    private LocalDateTime auditTime;

    /**
     * 审核备注
     */
    @TableField("audit_remark")
    private String auditRemark;

    /**
     * 卖家回复
     */
    @TableField("seller_response")
    private String sellerResponse;

    /**
     * 卖家回复时间
     */
    @TableField("seller_response_time")
    private LocalDateTime sellerResponseTime;

    /**
     * 卖家凭证图片（JSON数组）
     */
    @TableField("seller_evidence_images")
    private String sellerEvidenceImages;

    /**
     * 退货快递公司
     */
    @TableField("return_express_company")
    private String returnExpressCompany;

    /**
     * 退货快递单号
     */
    @TableField("return_express_no")
    private String returnExpressNo;

    /**
     * 退货发货时间
     */
    @TableField("return_ship_time")
    private LocalDateTime returnShipTime;

    /**
     * 退货备注
     */
    @TableField("return_remark")
    private String returnRemark;

    /**
     * 退款通知地址
     */
    @TableField("notify_url")
    private String notifyUrl;

    /**
     * 回调次数
     */
    @TableField("callback_count")
    private Integer callbackCount;

    /**
     * 最后回调时间
     */
    @TableField("last_callback_time")
    private LocalDateTime lastCallbackTime;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
