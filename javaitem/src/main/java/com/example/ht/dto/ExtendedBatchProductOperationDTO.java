package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * 扩展商品批量操作DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "扩展商品批量操作请求")
public class ExtendedBatchProductOperationDTO {

    @Schema(description = "商品ID列表")
    @NotEmpty(message = "商品ID列表不能为空")
    private List<Long> productIds;

    @Schema(description = "操作类型：1-批量上架，2-批量下架，3-批量删除，4-批量修改价格，5-批量修改分类，6-批量修改标签，7-批量审核")
    @NotNull(message = "操作类型不能为空")
    private Integer operationType;

    @Schema(description = "操作人ID")
    @NotNull(message = "操作人ID不能为空")
    private Long operatorId;

    @Schema(description = "操作原因/备注")
    private String reason;

    @Schema(description = "幂等性键，用于防重复提交")
    private String idempotentKey;

    // 批量修改价格相关字段
    @Schema(description = "价格调整类型：FIXED-固定价格，PERCENT-按百分比调整，AMOUNT-按金额调整")
    private String priceAdjustType;

    @Schema(description = "目标价格（当priceAdjustType=FIXED时使用）")
    private BigDecimal targetPrice;

    @Schema(description = "调整百分比（当priceAdjustType=PERCENT时使用，如：10表示涨价10%，-10表示降价10%）")
    private BigDecimal adjustPercent;

    @Schema(description = "调整金额（当priceAdjustType=AMOUNT时使用）")
    private BigDecimal adjustAmount;

    @Schema(description = "最低价格限制")
    private BigDecimal minPrice;

    @Schema(description = "最高价格限制")
    private BigDecimal maxPrice;

    // 批量修改分类相关字段
    @Schema(description = "目标分类ID")
    private Long targetCategoryId;

    @Schema(description = "目标分类名称")
    private String targetCategoryName;

    // 批量修改标签相关字段
    @Schema(description = "操作标签类型：ADD-添加标签，REMOVE-移除标签，REPLACE-替换标签")
    private String tagOperationType;

    @Schema(description = "标签列表")
    private List<String> tags;

    // 批量审核相关字段
    @Schema(description = "审核状态：1-通过，2-拒绝")
    private Integer auditStatus;

    @Schema(description = "审核意见")
    private String auditComment;

    @Schema(description = "违规类型（审核拒绝时使用）")
    private Integer violationType;

    @Schema(description = "违规原因（审核拒绝时使用）")
    private String violationReason;

    // 通用字段
    @Schema(description = "是否发送站内信通知商家")
    private Boolean sendNotification = true;

    @Schema(description = "操作备注（供审计日志使用）")
    private String auditRemark;

    @Schema(description = "是否异步执行（大批量操作时建议异步）")
    private Boolean asyncExecution = false;

    @Schema(description = "预估处理时间（秒）")
    private Integer estimatedTime;
}