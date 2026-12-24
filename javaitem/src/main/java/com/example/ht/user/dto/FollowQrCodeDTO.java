package com.example.ht.user.dto;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 关注二维码DTO
 */
@Data
public class FollowQrCodeDTO {
    /**
     * 二维码图片URL
     */
    private String qrCodeUrl;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户昵称
     */
    private String nickname;

    /**
     * 用户头像
     */
    private String avatarUrl;

    /**
     * 场景值
     */
    private String scene;

    /**
     * 小程序页面路径
     */
    private String pagePath;

    /**
     * 生成时间
     */
    private LocalDateTime generateTime;

    /**
     * 提示文本
     */
    private String tipText;

    /**
     * 分享标题
     */
    private String shareTitle;

    /**
     * 分享描述
     */
    private String shareDescription;

    /**
     * 二维码有效天数
     */
    private Integer validDays = 30;
}