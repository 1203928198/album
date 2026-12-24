package com.example.ht.config.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.config.entity.CustomerServiceInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 客服信息Mapper接口
 */
@Mapper
public interface CustomerServiceInfoMapper extends BaseMapper<CustomerServiceInfo> {

    /**
     * 查询所有启用的客服信息（按显示顺序排序）
     */
    @Select("SELECT * FROM customer_service_info WHERE is_enabled = 1 AND deleted = 0 ORDER BY display_order ASC")
    List<CustomerServiceInfo> selectEnabledList();

    /**
     * 根据类型查询启用的客服信息
     */
    @Select("SELECT * FROM customer_service_info WHERE type = #{type} AND is_enabled = 1 AND deleted = 0 ORDER BY display_order ASC")
    List<CustomerServiceInfo> selectByType(String type);
}