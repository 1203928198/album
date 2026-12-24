package com.example.ht.dto;

import lombok.Data;

/**
 * 商品浏览上报请求
 *
 * <p>用于"看货人数"统计：user_visit_log.visit_type = 1（商品浏览），target_id = 商品ID。</p>
 */
@Data
public class ProductVisitLogRequest {
    /** 商品ID */
    private Long productId;
    /** 页面地址（可选） */
    private String pageUrl;
    /** 来源页地址（可选） */
    private String referrerUrl;
    /** 设备类型（可选） */
    private String deviceType;
}
