package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 退款凭证记录实体
 * 支持买家/卖家多次补充凭证，每次一条记录
 */
@Data
@TableName("refund_evidence")
public class RefundEvidence {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 退款单号 */
    @TableField("refund_no")
    private String refundNo;

    /** 提交人类型：1-买家 2-卖家 */
    @TableField("submitter_type")
    private Integer submitterType;

    /** 提交人ID */
    @TableField("submitter_id")
    private Long submitterId;

    /** 凭证图片（JSON数组） */
    @TableField("images")
    private String images;

    /** 凭证说明 */
    @TableField("description")
    private String description;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
