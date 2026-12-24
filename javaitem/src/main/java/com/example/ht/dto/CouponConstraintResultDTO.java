package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 优惠券约束验证结果DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "优惠券约束验证结果")
public class CouponConstraintResultDTO {

    @Schema(description = "是否可以使用")
    private Boolean canUse;

    @Schema(description = "不可用的主要原因")
    private String mainReason;

    @Schema(description = "详细的约束检查结果")
    private List<ConstraintCheckDTO> constraintChecks;

    @Schema(description = "使用提示信息")
    private List<String> tips;

    @Schema(description = "警告信息")
    private List<String> warnings;

    @Schema(description = "优惠券ID")
    private Long couponId;

    @Schema(description = "优惠券名称")
    private String couponName;

    @Schema(description = "预计优惠金额")
    private BigDecimal expectedDiscountAmount;

    @Schema(description = "需要的最小购买金额")
    private BigDecimal requiredMinAmount;

    @Schema(description = "当前购买金额")
    private BigDecimal currentAmount;

    @Schema(description = "差额（还需购买多少才能使用）")
    private BigDecimal shortfallAmount;

    /**
     * 约束检查DTO
     */
    @Data
    @Schema(description = "约束检查结果")
    public static class ConstraintCheckDTO {
        @Schema(description = "约束类型：1-金额门槛，2-商品范围，3-有效期，4-使用次数，5-叠加限制")
        private Integer constraintType;

        @Schema(description = "约束名称")
        private String constraintName;

        @Schema(description = "是否通过检查")
        private Boolean passed;

        @Schema(description = "检查结果描述")
        private String description;

        @Schema(description = "建议操作")
        private String suggestion;

        @Schema(description = "相关数据")
        private String data;
    }
}