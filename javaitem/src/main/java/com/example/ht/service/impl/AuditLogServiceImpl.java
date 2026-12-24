package com.example.ht.service.impl;

import com.example.ht.common.PageResult;
import com.example.ht.dto.AuditLogQueryDTO;
import com.example.ht.entity.AuditLog;
import com.example.ht.service.AuditLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 审计日志服务 - 最小可用实现（用于联调启动）
 * 说明：当前仅做日志记录与空实现返回，避免阻塞应用启动；后续可接入真实持久化与查询
 */
@Slf4j
@Service
public class AuditLogServiceImpl implements AuditLogService {

    @Override
    public void recordLog(String operationType, String operationModule, Long operatorId, String operatorName,
                          String operatorType, Long resourceId, String resourceType, String description,
                          Object beforeData, Object afterData, String requestIp, String userAgent) {
        log.info("[AUDIT] type={}, module={}, operatorId={}, operatorName={}, desc={}, ip={}, ua={}",
                operationType, operationModule, operatorId, operatorName, description, requestIp, userAgent);
    }

    @Override
    public void recordBatchLog(String operationType, String operationModule, Long operatorId, String operatorName,
                               String batchNo, String description, int totalCount, int successCount, int failureCount,
                               String requestIp, String userAgent) {
        log.info("[AUDIT-BATCH] type={}, module={}, operatorId={}, batchNo={}, total={}, ok={}, fail={}",
                operationType, operationModule, operatorId, batchNo, totalCount, successCount, failureCount);
    }

    @Override
    public void recordSuccessLog(String operationType, Long resourceId, String description, Long executionTime) {
        log.info("[AUDIT-SUCCESS] type={}, resourceId={}, desc={}, cost={}ms", operationType, resourceId, description, executionTime);
    }

    @Override
    public void recordFailureLog(String operationType, Long resourceId, String description, String failureReason, Long executionTime) {
        log.warn("[AUDIT-FAIL] type={}, resourceId={}, desc={}, reason={}, cost={}ms", operationType, resourceId, description, failureReason, executionTime);
    }

    @Override
    public PageResult<AuditLog> getAuditLogList(AuditLogQueryDTO queryDTO) {
        return new PageResult<>(Collections.emptyList(), 0L, 1, 20);
    }

    @Override
    public PageResult<AuditLog> getResourceHistory(String resourceType, Long resourceId, int page, int size) {
        return new PageResult<>(Collections.emptyList(), 0L, page, size);
    }

    @Override
    public Map<String, Object> getAuditStatistics(LocalDateTime startTime, LocalDateTime endTime) {
        return new HashMap<>();
    }

    @Override
    public int cleanExpiredLogs(int retentionDays) {
        log.info("[AUDIT-CLEAN] retentionDays={}", retentionDays);
        return 0;
    }
}

