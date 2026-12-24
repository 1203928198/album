package com.example.ht.dto;

import lombok.Data;

import java.util.List;

/**
 * 管理端店铺人气分页结果，列表和汇总使用同一套筛选条件。
 */
@Data
public class ShopPopularityPageDTO {

    private List<ShopPopularityDTO> items;
    private Long total;
    private Integer page;
    private Integer size;
    private ShopPopularityStatisticsDTO statistics;
}
