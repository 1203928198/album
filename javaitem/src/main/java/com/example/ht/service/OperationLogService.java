package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.OperationLogDTO;
import com.example.ht.dto.OperationLogQueryDTO;
import com.example.ht.entity.OperationLog;

/**
 * 操作日志服务接口
 *
 * @author ht
 * @since 2025-01-01
 */
public interface OperationLogService {

    /**
     * 记录操作日志
     *
     * @param log 日志信息
     */
    void saveLog(OperationLog log);

    /**
     * 分页查询操作日志
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<OperationLogDTO> getLogList(OperationLogQueryDTO query);

    /**
     * 获取日志详情
     *
     * @param id 日志ID
     * @return 日志详情
     */
    OperationLogDTO getLogDetail(Long id);

    /**
     * 清理过期日志
     *
     * @param logType 日志类型
     * @param days    保留天数
     * @return 删除数量
     */
    int clearExpiredLogs(String logType, Integer days);

    /**
     * 删除日志
     *
     * @param id 日志ID
     * @return 是否成功
     */
    boolean deleteLog(Long id);

    /**
     * 批量删除日志
     *
     * @param logType 日志类型
     * @return 删除数量
     */
    int clearLogsByType(String logType);
}
