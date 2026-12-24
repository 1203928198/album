package com.example.ht.newdata.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 订单清关实名校验 API 配置（管理端）
 * <p>仅允许免费服务商；收费通道不开放。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderIdentityApiConfigVO {

    /** 当前选用服务商：LOCAL（本地校验，免费） */
    private String provider;

    /** 是否启用二要素姓名+身份证一致性校验（仅 LOCAL 时做格式/校验位） */
    private Boolean enabled;

    /** 可选服务商列表（仅免费） */
    private List<ProviderOption> availableProviders;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderOption {
        private String code;
        private String name;
        private String description;
        /** 是否收费；本配置仅展示 free=true */
        private Boolean free;
    }
}
