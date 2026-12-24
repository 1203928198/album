package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 介入回复记录实体
 *
 * @author ysg
 * @date 2026-02-22
 */
@Data
@TableName("intervention_reply")
public class InterventionReply {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 介入单号
     */
    private String interventionNo;

    /**
     * 回复类型: 1-普通回复, 2-要求买家补充, 3-要求卖家补充
     */
    private Integer replyType;

    /**
     * 回复内容
     */
    private String content;

    /**
     * 附件图片(JSON数组)
     */
    private String images;

    /**
     * 操作人ID
     */
    private Long operatorId;

    /**
     * 操作人姓名
     */
    private String operatorName;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
