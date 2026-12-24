package com.example.ht.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 相册可见性检查响应DTO
 *
 * @author ht
 * @since 2024-12-03
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlbumVisibilityResponse {

    /**
     * 相册可见性：0=所有人可见，1=密码访问
     */
    private Integer albumVisibility;

    /**
     * 是否需要密码
     */
    private Boolean needPassword;

    /**
     * 是否已验证（访问者是否已通过密码验证）
     */
    private Boolean verified;

    /**
     * 是否为相册所有者
     */
    private Boolean isOwner;

    /**
     * 提示信息
     */
    private String message;

    /**
     * 创建"所有人可见"响应
     */
    public static AlbumVisibilityResponse publicAccess() {
        return new AlbumVisibilityResponse(0, false, true, false, "相册公开可见");
    }

    /**
     * 创建"需要密码"响应
     */
    public static AlbumVisibilityResponse needPassword() {
        return new AlbumVisibilityResponse(1, true, false, false, "需要输入密码访问");
    }

    /**
     * 创建"已验证"响应
     */
    public static AlbumVisibilityResponse verified() {
        return new AlbumVisibilityResponse(1, true, true, false, "密码验证成功");
    }

    /**
     * 创建"所有者"响应
     */
    public static AlbumVisibilityResponse owner() {
        return new AlbumVisibilityResponse(null, false, true, true, "您是相册所有者");
    }
}
