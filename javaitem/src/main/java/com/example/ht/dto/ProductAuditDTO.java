package com.example.ht.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品审核数据传输对象
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class ProductAuditDTO {

    /**
     * 审核记录ID
     */
    private Long auditId;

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
     * 商品描述
     */
    private String productDescription;

    /**
     * 商品价格
     */
    private String productPrice;

    /**
     * 创建者ID
     */
    private Long createUserId;

    /**
     * 创建者昵称
     */
    private String createUserNickname;

    /**
     * 审核状态：0-待审核，1-审核通过，2-审核拒绝
     */
    private Integer auditStatus;

    /**
     * 审核状态文本
     */
    private String auditStatusText;

    /**
     * 审核人ID
     */
    private Long auditorId;

    /**
     * 审核人昵称
     */
    private String auditorNickname;

    /**
     * 审核时间
     */
    private String auditTime;

    /**
     * 审核意见
     */
    private String auditComment;

    /**
     * 违规类型
     */
    private Integer violationType;

    /**
     * 违规类型文本
     */
    private String violationTypeText;

    /**
     * 违规原因
     */
    private String violationReason;

    /**
     * 提交审核时间
     */
    private String createTime;

    /**
     * 系统检测结果
     */
    private String detectionResult;

    /**
     * 优先级：1-高，2-中，3-低
     */
    private Integer priority;

    /**
     * 是否自动审核
     */
    private Boolean autoAudit;
}