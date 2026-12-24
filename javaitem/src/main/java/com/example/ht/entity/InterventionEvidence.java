package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 介入补充证据实体
 * 用于存储平台介入过程中买卖双方的多次证据提交
 *
 * @author ysg
 * @date 2026-02-08
 */
@Data
@TableName("intervention_evidence")
public class InterventionEvidence {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 介入编号
     */
    private String interventionNo;

    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 提交人ID
     */
    private Long submitterId;

    /**
     * 提交人类型: 1-买家, 2-卖家, 3-平台客服
     */
    private Integer submitterType;

    /**
     * 证据类型: 1-图片, 2-视频, 3-文档
     */
    private Integer evidenceType;

    /**
     * 证据图片(JSON数组)
     */
    private String images;

    /**
     * 证据说明
     */
    private String description;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
