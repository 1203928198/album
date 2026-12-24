package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品规格校验结果DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "商品规格校验结果")
public class ProductSpecValidationResultDTO {

    @Schema(description = "校验是否通过")
    private Boolean passed;

    @Schema(description = "错误消息列表")
    private List<String> errors;

    @Schema(description = "警告消息列表")
    private List<String> warnings;

    @Schema(description = "建议消息列表")
    private List<String> suggestions;

    @Schema(description = "详细校验结果")
    private List<ValidationDetailDTO> validationDetails;

    @Schema(description = "规格统计信息")
    private SpecStatisticsDTO statistics;

    /**
     * 校验详情DTO
     */
    @Data
    @Schema(description = "校验详情")
    public static class ValidationDetailDTO {
        @Schema(description = "校验类型：1-命名规范，2-组合数量，3-价格合理性，4-库存配置，5-完整性")
        private Integer validationType;

        @Schema(description = "校验项名称")
        private String validationName;

        @Schema(description = "校验是否通过")
        private Boolean passed;

        @Schema(description = "错误信息")
        private String errorMessage;

        @Schema(description = "建议信息")
        private String suggestion;

        @Schema(description = "影响的规格项")
        private List<String> affectedSpecs;
    }

    /**
     * 规格统计信息DTO
     */
    @Data
    @Schema(description = "规格统计信息")
    public static class SpecStatisticsDTO {
        @Schema(description = "规格维度数量")
        private Integer specDimensionCount;

        @Schema(description = "规格选项总数")
        private Integer specOptionCount;

        @Schema(description = "规格组合总数")
        private Integer specCombinationCount;

        @Schema(description = "已配置的组合数量")
        private Integer configuredCombinationCount;

        @Schema(description = "缺失的组合数量")
        private Integer missingCombinationCount;

        @Schema(description = "价格范围")
        private PriceRangeDTO priceRange;

        @Schema(description = "库存总量")
        private Integer totalInventory;

        @Schema(description = "是否为大规格商品（组合数>50）")
        private Boolean isLargeSpec;
    }

    /**
     * 价格范围DTO
     */
    @Data
    @Schema(description = "价格范围")
    public static class PriceRangeDTO {
        @Schema(description = "最低价格")
        private BigDecimal minPrice;

        @Schema(description = "最高价格")
        private BigDecimal maxPrice;

        @Schema(description = "平均价格")
        private BigDecimal avgPrice;

        @Schema(description = "价格差异率")
        private BigDecimal priceVariationRate;
    }
}