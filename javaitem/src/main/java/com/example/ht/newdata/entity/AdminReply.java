package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自动回复信息表
 */
@Data
@TableName("admin_reply")
public class AdminReply implements Serializable {
    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 回复内容 */
    private String content;

    /** 是否置顶（1=置顶，0=不置顶） */
    @TableField("is_top")
    private Integer isTop;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}