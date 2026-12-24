package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 审计日志查询DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "审计日志查询条件")
public class AuditLogQueryDTO {

    @Schema(description = "页码，默认1")
    private Integer page = 1;

    @Schema(description = "每页大小，默认20")
    private Integer size = 20;

    @Schema(description = "操作类型")
    private String operationType;

    @Schema(description = "操作模块")
    private String operationModule;

    @Schema(description = "操作人ID")
    private Long operatorId;

    @Schema(description = "操作人姓名")
    private String operatorName;

    @Schema(description = "操作人类型")
    private String operatorType;

    @Schema(description = "资源ID")
    private Long resourceId;

    @Schema(description = "资源类型")
    private String resourceType;

    @Schema(description = "操作结果")
    private String operationResult;

    @Schema(description = "批次号")
    private String batchNo;

    @Schema(description = "业务流水号")
    private String businessNo;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "关键词搜索（搜索描述、失败原因等）")
    private String keyword;

    @Schema(description = "请求IP地址")
    private String requestIp;

    @Schema(description = "排序字段，默认create_time")
    private String orderBy = "create_time";

    @Schema(description = "排序方向，默认desc")
    private String orderDirection = "desc";
}