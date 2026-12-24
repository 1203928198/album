package com.example.ht.service;

import com.example.ht.dto.AuditLogQueryDTO;
import com.example.ht.entity.AuditLog;
import com.example.ht.common.PageResult;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 审计日志服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface AuditLogService {

    /**
     * 记录操作日志
     * 
     * @param operationType 操作类型
     * @param operationModule 操作模块
     * @param operatorId 操作人ID
     * @param operatorName 操作人姓名
     * @param operatorType 操作人类型
     * @param resourceId 资源ID
     * @param resourceType 资源类型
     * @param description 操作描述
     * @param beforeData 操作前数据
     * @param afterData 操作后数据
     * @param requestIp 请求IP
     * @param userAgent 用户代理
     */
    void recordLog(String operationType, String operationModule, Long operatorId, String operatorName,
                   String operatorType, Long resourceId, String resourceType, String description,
                   Object beforeData, Object afterData, String requestIp, String userAgent);

    /**
     * 记录批量操作日志
     * 
     * @param operationType 操作类型
     * @param operationModule 操作模块
     * @param operatorId 操作人ID
     * @param operatorName 操作人姓名
     * @param batchNo 批次号
     * @param description 操作描述
     * @param totalCount 总数量
     * @param successCount 成功数量
     * @param failureCount 失败数量
     * @param requestIp 请求IP
     * @param userAgent 用户代理
     */
    void recordBatchLog(String operationType, String operationModule, Long operatorId, String operatorName,
                        String batchNo, String description, int totalCount, int successCount, int failureCount,
                        String requestIp, String userAgent);

    /**
     * 记录操作成功日志
     * 
     * @param operationType 操作类型
     * @param resourceId 资源ID
     * @param description 操作描述
     * @param executionTime 执行时间
     */
    void recordSuccessLog(String operationType, Long resourceId, String description, Long executionTime);

    /**
     * 记录操作失败日志
     * 
     * @param operationType 操作类型
     * @param resourceId 资源ID
     * @param description 操作描述
     * @param failureReason 失败原因
     * @param executionTime 执行时间
     */
    void recordFailureLog(String operationType, Long resourceId, String description, String failureReason, Long executionTime);

    /**
     * 分页查询审计日志
     * 
     * @param queryDTO 查询条件
     * @return 审计日志列表
     */
    PageResult<AuditLog> getAuditLogList(AuditLogQueryDTO queryDTO);

    /**
     * 根据资源ID查询操作历史
     * 
     * @param resourceType 资源类型
     * @param resourceId 资源ID
     * @return 操作历史
     */
    PageResult<AuditLog> getResourceHistory(String resourceType, Long resourceId, int page, int size);

    /**
     * 获取审计统计信息
     * 
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 统计信息
     */
    Map<String, Object> getAuditStatistics(LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 清理过期日志
     * 
     * @param retentionDays 保留天数
     * @return 清理数量
     */
    int cleanExpiredLogs(int retentionDays);
}