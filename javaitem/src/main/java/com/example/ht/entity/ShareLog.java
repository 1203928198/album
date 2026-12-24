package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 分享日志实体
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
@TableName("share_log")
public class ShareLog implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 分享用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 分享类型：1=商品，2=店铺，3=动态，4=邀请码
     */
    @TableField("share_type")
    private Integer shareType;

    /**
     * 分享目标：WECHAT=微信好友，MOMENTS=朋友圈，QQ，QZONE，WEIBO
     */
    @TableField("share_target")
    private String shareTarget;

    /**
     * 目标ID
     */
    @TableField("target_id")
    private Long targetId;

    /**
     * 分享链接
     */
    @TableField("share_url")
    private String shareUrl;

    /**
     * 分享标题
     */
    @TableField("share_title")
    private String shareTitle;

    /**
     * 分享描述
     */
    @TableField("share_desc")
    private String shareDesc;

    /**
     * 分享图片
     */
    @TableField("share_image")
    private String shareImage;

    /**
     * 是否成功：1=是，0=否
     */
    @TableField("is_successful")
    private Integer isSuccessful;

    /**
     * 点击次数
     */
    @TableField("click_count")
    private Integer clickCount;

    /**
     * 分享日期
     */
    @TableField("share_date")
    private LocalDate shareDate;

    @TableField("create_time")
    private LocalDateTime createTime;
}
