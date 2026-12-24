package com.example.ht.dto;

import com.example.ht.entity.RefundEvidence;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 退款订单详情DTO
 *
 * @author system
 * @date 2026-02-09
 */
@Data
public class RefundOrderDTO {

    /**
     * 退款单ID
     */
    private Long id;

    /**
     * 退款单号
     */
    private String refundNo;

    /**
     * 支付订单号
     */
    private String payOrderNo;

    /**
     * 业务订单号
     */
    private String bizOrderNo;

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 买家ID
     */
    private Long userId;

    /**
     * 买家昵称
     */
    private String userNickname;

    /**
     * 买家手机号
     */
    private String userPhone;

    /**
     * 卖家ID
     */
    private Long sellerId;

    /**
     * 卖家昵称
     */
    private String sellerNickname;

    /**
     * 卖家手机号
     */
    private String sellerPhone;

    /**
     * 退款类型: 1-仅退款, 2-退货退款
     */
    private Integer refundType;

    /**
     * 退款类型描述
     */
    private String refundTypeDesc;

    /**
     * 退款金额
     */
    private BigDecimal refundAmount;

    /**
     * 退款原因
     */
    private String refundReason;

    /**
     * 证据图片（JSON数组）
     */
    private String evidenceImages;

    /**
     * 退款说明
     */
    private String description;

    /**
     * 退款状态: 1-申请中, 2-退款中, 3-退款成功, 4-退款失败, 5-已关闭
     */
    private Integer refundStatus;

    /**
     * 退款状态描述
     */
    private String refundStatusDesc;

    /**
     * 第三方退款流水号
     */
    private String thirdRefundNo;

    /**
     * 退款完成时间
     */
    private LocalDateTime refundTime;

    /**
     * 操作人ID
     */
    private Long operatorId;

    /**
     * 操作人姓名
     */
    private String operatorName;

    /**
     * 审核时间
     */
    private LocalDateTime auditTime;

    /**
     * 审核备注
     */
    private String auditRemark;

    /**
     * 卖家回复
     */
    private String sellerResponse;

    /**
     * 卖家回复时间
     */
    private LocalDateTime sellerResponseTime;

    /**
     * 卖家凭证图片（JSON数组）
     */
    private String sellerEvidenceImages;

    /**
     * 补充凭证图片（JSON数组）
     */
    private String supplementImages;

    /**
     * 补充凭证说明
     */
    private String supplementDescription;

    /**
     * 补充凭证时间
     */
    private LocalDateTime supplementTime;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    // ========== 订单相关信息 ==========

    /**
     * 订单总金额
     */
    private BigDecimal orderTotalAmount;

    /**
     * 订单已退款金额
     */
    private BigDecimal orderRefundedAmount;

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
     * 购买数量
     */
    private Integer quantity;

    // ========== 退货物流信息（退货退款类型） ==========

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
    private LocalDateTime returnShipTime;

    /**
     * 退货备注
     */
    private String returnRemark;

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
     * 判决结果: 1-支持买家, 2-支持卖家, 3-部分退款, 4-支持买家(退货退款)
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

    // ========== 补充凭证记录 ==========

    /**
     * 补充凭证记录列表（来自 refund_evidence 表）
     */
    private List<RefundEvidence> refundEvidenceList;
}
