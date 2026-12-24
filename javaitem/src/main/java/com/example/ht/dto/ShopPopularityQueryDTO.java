package com.example.ht.dto;

import lombok.Data;

/**
 * 管理端店铺人气查询条件。
 */
@Data
public class ShopPopularityQueryDTO {

    /**
     * 店铺名、昵称、用户名或用户ID。
     */
    private String keyword;

    /**
     * 基数来源：all、custom、global。
     */
    private String baseSource = "all";

    private Long minPopularity;
    private Long maxPopularity;
    private Long minRealVisitCount;
    private Long maxRealVisitCount;

    private Integer page = 1;
    private Integer size = 20;

    /**
     * currentPopularity、realVisitCount、effectiveBaseVisitCount、userId。
     */
    private String sortField = "currentPopularity";

    /**
     * asc、desc。
     */
    private String sortDirection = "desc";
}
