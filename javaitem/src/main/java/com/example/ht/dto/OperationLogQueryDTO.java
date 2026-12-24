package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 操作日志查询DTO
 *
 * @author ht
 * @since 2025-01-01
 */
@Data
@Schema(description = "操作日志查询DTO")
public class OperationLogQueryDTO {

    @Schema(description = "页码", example = "1")
    private Integer page = 1;

    @Schema(description = "每页数量", example = "10")
    private Integer limit = 10;

    @Schema(description = "日志类型", example = "userOperation")
    private String logType;

    @Schema(description = "操作类型", example = "login")
    private String operationType;

    @Schema(description = "用户名关键词")
    private String keyword;

    @Schema(description = "状态", example = "success")
    private String status;

    @Schema(description = "开始时间", example = "2024-01-01")
    private String startTime;

    @Schema(description = "结束时间", example = "2024-01-31")
    private String endTime;

    @Schema(description = "IP地址")
    private String ipAddress;

    @Schema(description = "用户类型：0=普通用户，1=管理员")
    private Integer userType;
}
