package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 内容表（文章/公告等）
 */
@Data
@TableName("admin_article")
public class AdminArticle implements Serializable {
    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 标题 */
    @TableField("title")
    private String title;

    /** 内容（长文本） */
    @TableField("content")
    private String content;

    /** 发布时间（未发布时可为空） */
    @TableField("publish_time")
    @JsonDeserialize(using = CustomLocalDateTimeDeserializer.class)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime publishTime;

    /** 状态（0=已发布，1=未发布；管理端公告发布页与历史数据均按此口径） */
    @TableField("status")
    private Integer status;

    /** 是否置顶（1=置顶，0=不置顶） */
    @TableField("is_top")
    private Integer isTop;

    /** 公告对象（1=买家公告，2=卖家公告） */
    @TableField("audience")
    private Integer audience;

    /** 记录创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 记录最后修改时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}