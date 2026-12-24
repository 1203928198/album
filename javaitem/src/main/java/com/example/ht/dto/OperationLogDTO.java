package com.example.ht.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志DTO
 *
 * @author ht
 * @since 2025-01-01
 */
@Data
@Schema(description = "操作日志DTO")
public class OperationLogDTO {

    @Schema(description = "日志ID")
    private Long id;

    @Schema(description = "日志类型")
    private String logType;

    @Schema(description = "日志类型文本")
    private String logTypeText;

    @Schema(description = "操作类型")
    private String operationType;

    @Schema(description = "操作类型文本")
    private String operationTypeText;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "用户类型：0=普通用户，1=管理员")
    private Integer userType;

    @Schema(description = "用户类型文本")
    private String userTypeText;

    @Schema(description = "操作/异常描述")
    private String action;

    @Schema(description = "请求方法")
    private String requestMethod;

    @Schema(description = "请求URL")
    private String requestUrl;

    @Schema(description = "请求参数")
    private String requestParams;

    @Schema(description = "响应数据")
    private String responseData;

    @Schema(description = "IP地址")
    private String ipAddress;

    @Schema(description = "设备类型")
    private String device;

    @Schema(description = "设备详细信息")
    private String deviceInfo;

    @Schema(description = "用户代理")
    private String userAgent;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "状态文本")
    private String statusText;

    @Schema(description = "错误信息")
    private String errorMessage;

    @Schema(description = "堆栈跟踪")
    private String stackTrace;

    @Schema(description = "执行耗时（毫秒）")
    private Integer duration;

    @Schema(description = "模块名称")
    private String module;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
