package com.example.ht.config.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.config.entity.CustomerServiceConfig;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 客服配置Mapper接口
 *
 * @author ht
 * @since 2024-12-02
 */
@Mapper
public interface CustomerServiceConfigMapper extends BaseMapper<CustomerServiceConfig> {

    /**
     * 查询所有启用的客服配置（按sort_order排序）
     *
     * @return 启用的客服配置列表
     */
    List<CustomerServiceConfig> selectEnabledList();
}
