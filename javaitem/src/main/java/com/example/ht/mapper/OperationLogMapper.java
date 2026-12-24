package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.OperationLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 操作日志Mapper接口
 *
 * @author ht
 * @since 2025-01-01
 */
@Mapper
public interface OperationLogMapper extends BaseMapper<OperationLog> {

    /**
     * 清理过期日志
     *
     * @param logType  日志类型
     * @param days     保留天数
     * @return 删除数量
     */
    int deleteExpiredLogs(@Param("logType") String logType, @Param("days") Integer days);
}
