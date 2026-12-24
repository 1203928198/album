package com.example.ht.dto;

import lombok.Data;

/**
 * 管理端店铺人气明细。
 */
@Data
public class ShopPopularityDTO {

    private Long userId;
    private String username;
    private String nickname;
    private Long shopId;
    private String shopName;
    private String shopLogo;

    /**
     * 店铺单独设置的基数；为空表示跟随全局。
     */
    private Integer baseVisitCount;

    private Integer globalBaseVisitCount;
    private Integer effectiveBaseVisitCount;
    private Long realVisitCount;
    private Long currentPopularity;
    private Boolean followsGlobalBase;
}
