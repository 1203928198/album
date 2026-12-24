package com.example.ht.dto;

import lombok.Data;

/**
 * 管理端店铺人气汇总统计。
 */
@Data
public class ShopPopularityStatisticsDTO {

    private Long merchantCount;
    private Long customBaseMerchantCount;
    private Long globalBaseMerchantCount;
    private Long configuredBaseTotal;
    private Long effectiveBaseTotal;
    private Long realVisitTotal;
    private Long currentPopularityTotal;
}
