package com.example.ht.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.sms.entity.SmsLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 短信日志Mapper
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Mapper
public interface SmsLogMapper extends BaseMapper<SmsLog> {
}

