package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作审计日志实体
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@TableName("audit_log")
public class AuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 操作类型：PRODUCT_CREATE-商品创建，PRODUCT_UPDATE-商品更新，ORDER_CREATE-订单创建等
     */
    private String operationType;

    /**
     * 操作模块：PRODUCT-商品模块，ORDER-订单模块，USER-用户模块等
     */
    private String operationModule;

    /**
     * 操作人ID
     */
    private Long operatorId;

    /**
     * 操作人姓名
     */
    private String operatorName;

    /**
     * 操作人类型：ADMIN-管理员，USER-普通用户，SYSTEM-系统
     */
    private String operatorType;

    /**
     * 目标资源ID（如商品ID、订单ID等）
     */
    private Long resourceId;

    /**
     * 目标资源类型
     */
    private String resourceType;

    /**
     * 操作描述
     */
    private String description;

    /**
     * 操作前数据（JSON格式）
     */
    private String beforeData;

    /**
     * 操作后数据（JSON格式）
     */
    private String afterData;

    /**
     * 操作结果：SUCCESS-成功，FAILURE-失败
     */
    private String operationResult;

    /**
     * 失败原因（操作失败时记录）
     */
    private String failureReason;

    /**
     * 请求IP地址
     */
    private String requestIp;

    /**
     * 用户代理
     */
    private String userAgent;

    /**
     * 操作耗时（毫秒）
     */
    private Long executionTime;

    /**
     * 批次号（批量操作时使用）
     */
    private String batchNo;

    /**
     * 业务流水号
     */
    private String businessNo;

    /**
     * 扩展信息（JSON格式）
     */
    private String extendInfo;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 逻辑删除标识：0-未删除，1-已删除
     */
    private Integer deleted;
}