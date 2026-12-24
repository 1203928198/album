package com.example.ht.config;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 前端微信扫码登录配置 VO
 * <p>
 * 仅包含前端扫码登录流程所需的配置字段，通过公开接口 {@code GET /api/wx/config} 返回。
 * 刻意不继承 {@link WxOpenConfigDTO}，防止敏感字段（appSecret 等）意外泄露到前端。
 * </p>
 *
 * @author ht
 * @since 2026-06-05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "前端微信扫码登录配置")
public class WechatScanLoginVO {

    @Schema(description = "签名密钥，用于前端验证回调签名", example = "VlZsUNWEwi8gJwN3VrqmCAOr8vJBcJaeZmMcks2vHQA")
    private String signKey;

    @Schema(description = "授权发起接口地址（仅接收 redirect 参数）", example = "https://3.100xc.top/api/wx/authorize")
    private String authEntryUrl;

    @Schema(description = "微信回调接口地址（接收 code、state）", example = "https://3.100xc.top/api/wx/callback")
    private String authCallbackUrl;

    /**
     * 从 DTO 构建前端配置 VO（安全映射：仅提取前端所需字段）
     *
     * @param dto 完整配置 DTO
     * @return 前端配置 VO
     */
    public static WechatScanLoginVO from(WxOpenConfigDTO dto) {
        if (dto == null) {
            return new WechatScanLoginVO();
        }
        return WechatScanLoginVO.builder()
                .signKey(dto.getSignKey())
                .authEntryUrl(dto.getAuthEntryUrl())
                .authCallbackUrl(dto.getAuthCallbackUrl())
                .build();
    }
}
