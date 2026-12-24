package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 审计日志响应DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "审计日志信息")
public class AuditLogDTO {

    @Schema(description = "日志ID")
    private Long id;

    @Schema(description = "操作类型")
    private String operationType;

    @Schema(description = "操作类型文本")
    private String operationTypeText;

    @Schema(description = "操作模块")
    private String operationModule;

    @Schema(description = "操作模块文本")
    private String operationModuleText;

    @Schema(description = "操作人ID")
    private Long operatorId;

    @Schema(description = "操作人姓名")
    private String operatorName;

    @Schema(description = "操作人类型")
    private String operatorType;

    @Schema(description = "操作人类型文本")
    private String operatorTypeText;

    @Schema(description = "目标资源ID")
    private Long resourceId;

    @Schema(description = "目标资源类型")
    private String resourceType;

    @Schema(description = "操作描述")
    private String description;

    @Schema(description = "操作前数据")
    private String beforeData;

    @Schema(description = "操作后数据")
    private String afterData;

    @Schema(description = "操作结果")
    private String operationResult;

    @Schema(description = "操作结果文本")
    private String operationResultText;

    @Schema(description = "失败原因")
    private String failureReason;

    @Schema(description = "请求IP地址")
    private String requestIp;

    @Schema(description = "用户代理")
    private String userAgent;

    @Schema(description = "操作耗时（毫秒）")
    private Long executionTime;

    @Schema(description = "批次号")
    private String batchNo;

    @Schema(description = "业务流水号")
    private String businessNo;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "操作风险等级")
    private String riskLevel;

    @Schema(description = "是否敏感操作")
    private Boolean sensitive;
}