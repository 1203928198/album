package com.example.ht.config;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 微信开放平台配置 DTO
 * <p>
 * 用于管理后台接口传输完整的微信扫码登录及多域名配置信息。
 * 字段与 {@link WxOpenConfig}（YAML）和 Redis 存储保持一致。
 * </p>
 *
 * @author ht
 * @since 2026-06-03
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "微信开放平台配置")
public class WxOpenConfigDTO {

    @Schema(description = "微信开放平台 appId（网站应用）", example = "wx55fb9c47999e1571")
    private String appId;

    @Schema(description = "微信开放平台 appSecret（网站应用）", example = "61994cce9da144dd9c5832d745427bf8")
    private String appSecret;

    @Schema(description = "扫码登录回调地址", example = "https://example.com/api/auth/wx-callback")
    private String callbackUrl;

    @Schema(description = "签名密钥", example = "your-sign-key")
    private String signKey;

    @Schema(description = "允许的重定向域名列表（多域名支持）", example = "[\"example.com\", \"www.example.com\"]")
    private List<String> allowedRedirectHosts = new ArrayList<>();

    @Schema(description = "是否启用微信扫码登录", example = "true")
    private Boolean enableScanLogin = true;

    @Schema(description = "登录 token 过期时间（秒）", example = "7200")
    private Integer tokenExpireSeconds = 7200;

    @Schema(description = "前端扫码登录入口地址（授权发起接口）", example = "https://example.com/api/wx/authorize")
    private String authEntryUrl;

    @Schema(description = "前端扫码登录回调地址（微信回调接口）", example = "https://example.com/api/wx/callback")
    private String authCallbackUrl;

    /**
     * 从 YAML 兜底配置构建 DTO
     *
     * @param yaml YAML 配置对象
     * @return DTO 实例
     */
    public static WxOpenConfigDTO from(WxOpenConfig yaml) {
        WxOpenConfigDTO dto = new WxOpenConfigDTO();
        if (yaml == null) {
            return dto;
        }
        dto.setAppId(yaml.getAppId());
        dto.setAppSecret(yaml.getAppSecret());
        dto.setCallbackUrl(yaml.getCallbackUrl());
        dto.setSignKey(yaml.getSignKey());
        dto.setAllowedRedirectHosts(
                yaml.getAllowedRedirectHosts() != null
                        ? new ArrayList<>(yaml.getAllowedRedirectHosts())
                        : new ArrayList<>()
        );
        dto.setEnableScanLogin(yaml.getEnableScanLogin());
        dto.setTokenExpireSeconds(yaml.getTokenExpireSeconds());
        dto.setAuthEntryUrl(yaml.getAuthEntryUrl());
        dto.setAuthCallbackUrl(yaml.getAuthCallbackUrl());
        return dto;
    }
}
