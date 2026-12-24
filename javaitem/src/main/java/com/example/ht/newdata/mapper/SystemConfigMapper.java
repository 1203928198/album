package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.SystemConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 系统配置表Mapper接口
 */
@Mapper
public interface SystemConfigMapper extends BaseMapper<SystemConfig> {

    /**
     * 根据配置键查询配置
     * @param configKey 配置键
     * @return 配置信息
     */
    @Select("select * from system_config where config_key = #{configKey}")
    SystemConfig findByConfigKey(String configKey);

    /**
     * 根据分组查询配置列表
     * @param group 分组
     * @return 配置列表
     */
    @Select("select * from system_config where `group_data` = #{group}")
    List<SystemConfig> findByGroup(Integer group);

    /**
     * 查询所有有效配置
     * @return 配置列表
     */
    @Select("select * from system_config")
    List<SystemConfig> findAll();
}