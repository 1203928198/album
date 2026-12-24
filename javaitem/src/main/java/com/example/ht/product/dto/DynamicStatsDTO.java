package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "商品动态统计DTO")
public class DynamicStatsDTO {

    @Schema(description = "全部动态数量（全部未删除商品总数，含下架）", example = "156")
    private Integer totalDynamicCount;

    @Schema(description = "今日动态数量（今日创建或更新的商品）", example = "12")
    private Integer todayDynamicCount;

    // 可选：如果需要返回百分比或趋势
    @Schema(description = "今日动态占比", example = "7.69")
    private Double todayPercentage;

    @Schema(description = "昨日动态数量", example = "8")
    private Integer yesterdayDynamicCount;

    @Schema(description = "较昨日增减", example = "4")
    private Integer dailyChange;

    @Schema(description = "较昨日增减百分比", example = "50.0")
    private Double dailyChangePercentage;
}