package com.example.ht.user.dto;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 用户信息响应DTO
 */
@Data
public class UserProfileDTO {
    private Long userId;
    private String username;
    private String nickname;
    private String email;
    private String wxNumber;
    private String qrCodeUrl;
    private String qqNumber;  // QQ号
    private String phone;
    private String overseasContact; // 海外联系方式（WhatsApp/Line等）
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String openid;
    private String unionid;
    private String avatarName;
    /** 头像可访问 URL（由 avatarDocId 解析或兼容旧 avatarUrl） */
    private String avatarUrl;
    private Integer gender;
    private String country;
    private String province;
    private String city;
    private Integer isVip;
    private LocalDateTime vipExpireTime;
    /** VIP套餐图标URL */
    private String vipIconUrl;
    private String memo;
    private String backgroundImageName; // 背景图文件名
    private String viewMode;

    // 店铺相关字段
    private String shopLink;  // 店铺链接
    private String shopLogo;  // 店铺Logo（H5店铺头像）
    private String shopQrCode; // 店铺小程序码

    // 相册预览（最多9张）
    private java.util.List<String> albumPhotos;

    // 支付开通状态
    private Boolean hasWechatPay; // 是否已开通支付（任一商户类型有渠道开通成功）

    /** 支付图标URL（管理端动态配置，上传图片） */
    private String payIconUrl;

    // 新增在线状态字段
    private Integer isOnline; // 0-离线，1-在线
    private LocalDateTime lastActiveTime; // 最后活跃时间
    private Integer onlineStatus; // 详细在线状态：0-离线，1-在线，2-忙碌，3-隐身

    private Boolean chatEnabled; // 是否开启了在线聊天

    // 代理商相关字段
    private Integer isAgent; // 是否为代理商：0=否，1=是
    /** 代理商套餐图标URL */
    private String agentIconUrl;
    /** mine 页广告横幅图片URL */
    private String mineBannerUrl;
}
