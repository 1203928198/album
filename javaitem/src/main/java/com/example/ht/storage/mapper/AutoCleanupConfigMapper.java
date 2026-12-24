package com.example.ht.storage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.storage.entity.StorageAutoCleanupConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 自动清理配置Mapper
 */
@Mapper
public interface AutoCleanupConfigMapper extends BaseMapper<StorageAutoCleanupConfig> {
}
