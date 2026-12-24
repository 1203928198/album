package com.example.ht.config;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * URL Scheme 配置 DTO
 * <p>
 * 存储 H5 跳转微信小程序 URL Scheme 所需的完整配置（appId / appSecret / envVersion），
 * 持久化于 Redis key {@code wx:urlscheme:config}。
 * 首次 Redis 未命中时从数据库读取并自动写入 Redis。
 * </p>
 *
 * @author ht
 * @since 2026-07-14
 */
@Data
@NoArgsConstructor
@Schema(description = "URL Scheme 配置")
public class UrlSchemeConfigDTO {

    @Schema(description = "小程序 AppId", example = "wx52fa0d9cefab96cd")
    private String appId;

    @Schema(description = "小程序 AppSecret（GET 时脱敏展示，PUT 时不传或传 **** 表示保持不变）",
            example = "adac****ad43")
    private String appSecret;

    @Schema(description = "小程序环境版本", example = "develop", allowableValues = {"develop", "trial", "release"})
    private String envVersion;

    public static final String DEFAULT_ENV_VERSION = "develop";

    /** 脱敏标记 */
    private static final String MASK = "****";

    public UrlSchemeConfigDTO(String appId, String appSecret, String envVersion) {
        this.appId = appId;
        this.appSecret = appSecret;
        this.envVersion = envVersion;
    }

    /**
     * 判断前端提交的 appSecret 是否为脱敏占位值（未修改）。
     */
    @JsonIgnore
    public boolean isAppSecretMasked() {
        return appSecret == null || appSecret.isEmpty() || appSecret.contains(MASK);
    }

    /**
     * 对密钥脱敏：保留前4位和后4位，中间用 **** 替代。长度 ≤8 则全量返回 ****。
     */
    public static String maskSecret(String secret) {
        if (secret == null || secret.isEmpty()) return MASK;
        if (secret.length() <= 8) return MASK;
        return secret.substring(0, 4) + MASK + secret.substring(secret.length() - 4);
    }
}
