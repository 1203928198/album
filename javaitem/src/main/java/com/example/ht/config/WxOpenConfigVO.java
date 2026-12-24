package com.example.ht.config;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 微信开放平台配置响应 VO
 * <p>
 * 包含配置数据、数据来源及缓存剩余时间等元信息。
 * </p>
 *
 * @author ht
 * @since 2026-06-03
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "微信开放平台配置响应")
public class WxOpenConfigVO {

    @Schema(description = "微信开放平台配置")
    private WxOpenConfigDTO config;

    @Schema(description = "数据来源", example = "redis", allowableValues = {"redis", "yaml"})
    private String source;

    @Schema(description = "缓存总有效期（秒）", example = "3600")
    private Long cacheTtlSeconds;

    @Schema(description = "缓存剩余时间（秒），前端可据此做倒计时", example = "3597")
    private Long cacheRemainingSeconds;

    public static WxOpenConfigVO of(WxOpenConfigDTO config, String source, Long cacheTtlSeconds, Long cacheRemainingSeconds) {
        return WxOpenConfigVO.builder()
                .config(config)
                .source(source)
                .cacheTtlSeconds(cacheTtlSeconds)
                .cacheRemainingSeconds(cacheRemainingSeconds)
                .build();
    }
}
