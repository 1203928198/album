package com.example.ht.membership.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.membership.entity.CommissionConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 返佣配置 Mapper 接口
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Mapper
public interface CommissionConfigMapper extends BaseMapper<CommissionConfig> {

    /**
     * 根据套餐ID查询返佣配置
     *
     * @param packageId 套餐ID
     * @return 返佣配置
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM commission_config WHERE package_id = #{packageId} AND config_type = 1")
    CommissionConfig selectByPackageId(@Param("packageId") Long packageId);

    /**
     * 查询所有启用的返佣配置（会员）
     *
     * @return 启用的返佣配置列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM commission_config WHERE status = 1 AND config_type = 1")
    List<CommissionConfig> selectAllEnabled();

    /**
     * 根据套餐ID和配置类型查询返佣配置
     */
    @Select("SELECT * FROM commission_config WHERE package_id = #{packageId} AND config_type = #{configType}")
    CommissionConfig selectByPackageIdAndType(@Param("packageId") Long packageId, @Param("configType") Integer configType);

    /**
     * 查询指定类型所有启用的返佣配置
     */
    @Select("SELECT * FROM commission_config WHERE status = 1 AND config_type = #{configType}")
    List<CommissionConfig> selectAllEnabledByType(@Param("configType") Integer configType);
}
