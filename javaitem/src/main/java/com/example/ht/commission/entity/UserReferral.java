package com.example.ht.commission.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户推荐关系实体
 * 
 * @author Sky
 * @since 2025-10-17
 * @update BlackJack 2026-01-12 增加 bindSource 字段
 */
@Data
@TableName("user_referral")
public class UserReferral {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 推荐人ID（NULL表示无推荐人）
     */
    @TableField("referrer_id")
    private Long referrerId;

    /**
     * 用户的推荐码（唯一）
     */
    @TableField("referral_code")
    private String referralCode;

    /**
     * 推荐层级：1-直接推荐，2-二级推荐
     */
    @TableField("level")
    private Integer level;

    /**
     * 推荐路径（如：1001,1002,1003）
     */
    @TableField("referral_path")
    private String referralPath;

    /**
     * 绑定来源：1-专属二维码，2-店铺链接，3-商品链接，4-其他延伸链接
     */
    @TableField("bind_source")
    private Integer bindSource;

    /**
     * 历史微信 URL Link（推荐分享入口不再使用此字段）
     */
    @TableField("url_link")
    private String urlLink;

    /**
     * 状态：0-失效，1-有效
     */
    @TableField("status")
    private Integer status;

    /**
     * 绑定时间
     */
    @TableField("bind_time")
    private LocalDateTime bindTime;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    // 常量定义
    public static final Integer STATUS_INVALID = 0;
    public static final Integer STATUS_VALID = 1;
    
    public static final Integer LEVEL_DIRECT = 1;
    public static final Integer LEVEL_INDIRECT = 2;

    /** 绑定来源：专属二维码 */
    public static final Integer BIND_SOURCE_QR_CODE = 1;
    /** 绑定来源：店铺链接 */
    public static final Integer BIND_SOURCE_SHOP_LINK = 2;
    /** 绑定来源：商品链接 */
    public static final Integer BIND_SOURCE_PRODUCT_LINK = 3;
    /** 绑定来源：其他延伸链接 */
    public static final Integer BIND_SOURCE_OTHER = 4;
}

