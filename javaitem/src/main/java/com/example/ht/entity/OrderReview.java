package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单评价实体
 *
 * @author ysg
 * @date 2026-02-08
 */
@Data
@TableName("order_review")
public class OrderReview {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 评价编号
     */
    private String reviewNo;

    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 订单商品项ID(可选,支持单品评价)
     */
    private Long orderItemId;

    /**
     * 评价人ID(买家)
     */
    private Long userId;

    /**
     * 评价人昵称
     */
    private String userName;

    /**
     * 评价人头像
     */
    private String userAvatar;

    /**
     * 店铺ID
     */
    private Long shopId;

    /**
     * 卖家ID
     */
    private Long sellerId;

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
     * 商品规格
     */
    private String productSpec;

    /**
     * 综合评分(1-5星)
     */
    private Integer rating;

    /**
     * 商品质量评分
     */
    private Integer ratingQuality;

    /**
     * 服务态度评分
     */
    private Integer ratingService;

    /**
     * 物流速度评分
     */
    private Integer ratingLogistics;

    /**
     * 评价内容
     */
    private String content;

    /**
     * 评价图片(JSON数组)
     */
    private String images;

    /**
     * 是否匿名: 0-否, 1-是
     */
    private Integer isAnonymous;

    /**
     * 商家回复内容
     */
    private String replyContent;

    /**
     * 商家回复时间
     */
    private LocalDateTime replyTime;

    /**
     * 追加评价内容
     */
    private String appendContent;

    /**
     * 追加评价图片(JSON数组)
     */
    private String appendImages;

    /**
     * 追加评价时间
     */
    private LocalDateTime appendTime;

    /**
     * 追加评价商家回复
     */
    private String appendReply;

    /**
     * 追加评价回复时间
     */
    private LocalDateTime appendReplyTime;

    /**
     * 状态: 0-隐藏/删除, 1-正常显示, 2-待审核
     */
    private Integer status;

    /**
     * 是否置顶: 0-否, 1-是
     */
    private Integer isTop;

    /**
     * 点赞数
     */
    private Integer likeCount;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
