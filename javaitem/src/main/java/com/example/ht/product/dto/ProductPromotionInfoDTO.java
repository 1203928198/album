package com.example.ht.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品促销信息DTO
 */
@Data
@Schema(description = "商品促销信息")
public class ProductPromotionInfoDTO {

    @Schema(description = "促销ID")
    private Long promotionId;

    @Schema(description = "促销名称")
    private String promotionName;

    @Schema(description = "促销类型：1-折扣，2-满减，3-限时优惠")
    private Integer promotionType;

    @Schema(description = "促销折扣")
    private BigDecimal discount;

    @Schema(description = "满减条件")
    private BigDecimal conditionAmount;

    @Schema(description = "满减优惠")
    private BigDecimal reductionAmount;

    @Schema(description = "促销开始时间")
    private LocalDateTime startTime;

    @Schema(description = "促销结束时间")
    private LocalDateTime endTime;

    @Schema(description = "是否有效")
    private Boolean valid;
}