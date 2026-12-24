package com.example.ht.feed.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户动态实体
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("user_dynamic")
public class UserDynamic implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 动态ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 发布动态的用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 动态类型：1-商品上架, 2-购买商品, 3-普通动态
     */
    @TableField("dynamic_type")
    private Integer dynamicType;

    /**
     * 动态详细内容
     */
    @TableField("content")
    private String content;

    /**
     * 动态图片列表（JSON格式）
     */
    @TableField("images")
    private String images;

    /**
     * 关联商品ID
     */
    @TableField("product_id")
    private Long productId;

    /**
     * 点赞数
     */
    @TableField("like_count")
    private Integer likeCount;

    /**
     * 评论数
     */
    @TableField("comment_count")
    private Integer commentCount;

    /**
     * 分享数
     */
    @TableField("share_count")
    private Integer shareCount;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    // 动态类型常量
    public static final Integer DYNAMIC_TYPE_PRODUCT_PUBLISH = 1;
    public static final Integer DYNAMIC_TYPE_PRODUCT_PURCHASE = 2;
    public static final Integer DYNAMIC_TYPE_NORMAL = 3;
}
