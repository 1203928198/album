package com.example.ht.customertag.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 客户标签成员关联表实体类
 */
@Data
@TableName("customer_tag_member")
public class CustomerTagMember {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 标签ID
     */
    private Long tagId;
    
    /**
     * 客户ID（粉丝ID）
     */
    private Long customerId;
    
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    
    /**
     * 是否删除 0-未删除 1-已删除
     */
    @TableLogic
    private Integer deleted;
}



