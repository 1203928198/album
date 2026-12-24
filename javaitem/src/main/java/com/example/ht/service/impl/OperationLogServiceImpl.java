package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.PageResult;
import com.example.ht.dto.OperationLogDTO;
import com.example.ht.dto.OperationLogQueryDTO;
import com.example.ht.entity.OperationLog;
import com.example.ht.mapper.OperationLogMapper;
import com.example.ht.service.OperationLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 操作日志服务实现
 *
 * @author ht
 * @since 2025-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperationLogServiceImpl implements OperationLogService {

    private final OperationLogMapper operationLogMapper;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveLog(OperationLog operationLog) {
        try {
            if (operationLog.getCreateTime() == null) {
                operationLog.setCreateTime(LocalDateTime.now());
            }
            operationLogMapper.insert(operationLog);
            log.info("保存操作日志成功: logType={}, action={}, user={}",
                operationLog.getLogType(), operationLog.getAction(), operationLog.getUserName());
        } catch (Exception e) {
            log.error("保存操作日志失败", e);
            // 日志记录失败不应影响主业务流程，因此不抛出异常
        }
    }

    @Override
    public PageResult<OperationLogDTO> getLogList(OperationLogQueryDTO query) {
        // 构建查询条件
        LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<>();

        // 日志类型
        if (StringUtils.hasText(query.getLogType())) {
            wrapper.eq(OperationLog::getLogType, query.getLogType());
        }

        // 操作类型
        if (StringUtils.hasText(query.getOperationType())) {
            wrapper.eq(OperationLog::getOperationType, query.getOperationType());
        }

        // 状态
        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(OperationLog::getStatus, query.getStatus());
        }

        // 用户类型
        if (query.getUserType() != null) {
            wrapper.eq(OperationLog::getUserType, query.getUserType());
        }

        // IP地址
        if (StringUtils.hasText(query.getIpAddress())) {
            wrapper.like(OperationLog::getIpAddress, query.getIpAddress());
        }

        // 关键词搜索（用户名、操作描述）
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.and(w -> w
                .like(OperationLog::getUserName, query.getKeyword())
                .or()
                .like(OperationLog::getAction, query.getKeyword())
            );
        }

        // 时间范围
        if (StringUtils.hasText(query.getStartTime())) {
            LocalDateTime startTime = parseDateTime(query.getStartTime());
            wrapper.ge(OperationLog::getCreateTime, startTime);
        }
        if (StringUtils.hasText(query.getEndTime())) {
            LocalDateTime endTime = parseDateTime(query.getEndTime());
            wrapper.le(OperationLog::getCreateTime, endTime);
        }

        // 按创建时间倒序
        wrapper.orderByDesc(OperationLog::getCreateTime);

        // 分页查询
        Page<OperationLog> page = new Page<>(query.getPage(), query.getLimit());
        Page<OperationLog> resultPage = operationLogMapper.selectPage(page, wrapper);

        // 转换为DTO
        List<OperationLogDTO> dtoList = resultPage.getRecords().stream()
            .map(this::convertToDTO)
            .collect(Collectors.toList());

        return new PageResult<>(
            dtoList,
            resultPage.getTotal(),
            (int) resultPage.getCurrent(),
            (int) resultPage.getSize()
        );
    }

    @Override
    public OperationLogDTO getLogDetail(Long id) {
        OperationLog log = operationLogMapper.selectById(id);
        if (log == null) {
            return null;
        }
        return convertToDTO(log);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int clearExpiredLogs(String logType, Integer days) {
        try {
            int count = operationLogMapper.deleteExpiredLogs(logType, days);
            log.info("清理过期日志成功: logType={}, days={}, count={}", logType, days, count);
            return count;
        } catch (Exception e) {
            log.error("清理过期日志失败: logType={}, days={}", logType, days, e);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLog(Long id) {
        try {
            int count = operationLogMapper.deleteById(id);
            log.info("删除操作日志成功: id={}", id);
            return count > 0;
        } catch (Exception e) {
            log.error("删除操作日志失败: id={}", id, e);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int clearLogsByType(String logType) {
        try {
            LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(OperationLog::getLogType, logType);
            int count = operationLogMapper.delete(wrapper);
            log.info("清理日志成功: logType={}, count={}", logType, count);
            return count;
        } catch (Exception e) {
            log.error("清理日志失败: logType={}", logType, e);
            throw e;
        }
    }

    /**
     * 转换为DTO
     */
    private OperationLogDTO convertToDTO(OperationLog log) {
        OperationLogDTO dto = new OperationLogDTO();
        BeanUtils.copyProperties(log, dto);

        // 设置文本描述
        dto.setLogTypeText(getLogTypeText(log.getLogType()));
        dto.setOperationTypeText(getOperationTypeText(log.getOperationType()));
        dto.setUserTypeText(log.getUserType() != null && log.getUserType() == 1 ? "管理员" : "普通用户");
        dto.setStatusText("success".equals(log.getStatus()) ? "成功" : "失败");

        return dto;
    }

    /**
     * 获取日志类型文本
     */
    private String getLogTypeText(String logType) {
        Map<String, String> typeMap = new HashMap<>();
        typeMap.put("userOperation", "用户端操作日志");
        typeMap.put("adminOperation", "管理端操作日志");
        typeMap.put("userException", "用户端异常日志");
        typeMap.put("adminException", "管理端异常日志");
        return typeMap.getOrDefault(logType, logType);
    }

    /**
     * 获取操作类型文本
     */
    private String getOperationTypeText(String operationType) {
        Map<String, String> typeMap = new HashMap<>();
        // 用户操作类型
        typeMap.put("login", "登录/登出");
        typeMap.put("profile", "个人信息变更");
        typeMap.put("password", "密码修改");
        typeMap.put("order", "订单操作");
        typeMap.put("payment", "支付相关");
        typeMap.put("account", "账户变更");

        // 管理员操作类型
        typeMap.put("user", "用户管理");
        typeMap.put("withdrawal", "提现管理");
        typeMap.put("config", "系统配置");
        typeMap.put("product", "商品管理");

        // 异常类型
        typeMap.put("api", "接口异常");
        typeMap.put("auth", "认证异常");
        typeMap.put("permission", "权限异常");
        typeMap.put("operation", "操作异常");
        typeMap.put("system", "系统异常");
        typeMap.put("other", "其他异常");

        return typeMap.getOrDefault(operationType, operationType);
    }

    /**
     * 解析日期时间字符串
     */
    private LocalDateTime parseDateTime(String dateTimeStr) {
        try {
            // 尝试解析完整的日期时间格式
            return LocalDateTime.parse(dateTimeStr, DATE_TIME_FORMATTER);
        } catch (Exception e1) {
            try {
                // 尝试解析日期格式，补充时间部分
                return LocalDateTime.parse(dateTimeStr + " 00:00:00", DATE_TIME_FORMATTER);
            } catch (Exception e2) {
                log.warn("解析日期时间失败: {}", dateTimeStr);
                return LocalDateTime.now();
            }
        }
    }
}
