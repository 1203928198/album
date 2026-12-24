package com.example.ht.storage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 自动清理配置DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutoCleanupConfigDTO {

    /**
     * 是否启用自动清理
     */
    private Boolean enabled;

    /**
     * 保留近几个月的图文
     */
    private Integer retainMonths;

    /**
     * 定时清理类别列表：orphan/duplicate/has_video/upstream_delisted/no_view
     */
    private List<String> cleanupCategories;

    /**
     * 近N个月无浏览类别阈值（默认6）
     */
    private Integer noViewMonths;

    /**
     * 排除的商品ID列表(不允许清理)
     */
    private List<Long> excludeProductIds;
}
