package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志实体
 *
 * @author ht
 * @since 2025-01-01
 */
@Data
@TableName("operation_log")
public class OperationLog {

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 日志类型：userOperation/adminOperation/userException/adminException
     */
    @TableField("log_type")
    private String logType;

    /**
     * 操作类型：login/profile/password/order/payment等
     */
    @TableField("operation_type")
    private String operationType;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 用户名
     */
    @TableField("user_name")
    private String userName;

    /**
     * 用户类型：0=普通用户，1=管理员
     */
    @TableField("user_type")
    private Integer userType;

    /**
     * 操作/异常描述
     */
    @TableField("action")
    private String action;

    /**
     * 请求方法：GET/POST/PUT/DELETE
     */
    @TableField("request_method")
    private String requestMethod;

    /**
     * 请求URL
     */
    @TableField("request_url")
    private String requestUrl;

    /**
     * 请求参数（JSON格式）
     */
    @TableField("request_params")
    private String requestParams;

    /**
     * 响应数据（JSON格式）
     */
    @TableField("response_data")
    private String responseData;

    /**
     * IP地址
     */
    @TableField("ip_address")
    private String ipAddress;

    /**
     * 设备类型：手机/PC
     */
    @TableField("device")
    private String device;

    /**
     * 设备详细信息（JSON格式）
     */
    @TableField("device_info")
    private String deviceInfo;

    /**
     * 用户代理
     */
    @TableField("user_agent")
    private String userAgent;

    /**
     * 状态：success/failed
     */
    @TableField("status")
    private String status;

    /**
     * 错误信息
     */
    @TableField("error_message")
    private String errorMessage;

    /**
     * 堆栈跟踪
     */
    @TableField("stack_trace")
    private String stackTrace;

    /**
     * 执行耗时（毫秒）
     */
    @TableField("duration")
    private Integer duration;

    /**
     * 模块名称
     */
    @TableField("module")
    private String module;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 逻辑删除：0=未删除，1=已删除
     */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
