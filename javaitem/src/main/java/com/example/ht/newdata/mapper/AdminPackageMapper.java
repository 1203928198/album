package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminPackage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdminPackageMapper extends BaseMapper<AdminPackage> {
    @Select("select * from admin_package where status = #{status} and deleted = 0")
    List<AdminPackage> findByStatus(Integer status);

    @Select("select * from admin_package where package_name = #{packageName} and deleted = 0")
    AdminPackage findByPackageName(String packageName);

    @Select("select * from admin_package where valid_days >= #{minDays} and deleted = 0 order by valid_days desc")
    List<AdminPackage> findByValidDaysGreaterThan(Integer minDays);
    
    /**
     * 查询返佣规则列表
     * @return 返佣规则列表
     */
    List<AdminPackage> selectCommissionRules();
    
    /**
     * 获取当前最大等级值
     * @return 最大等级值，如果没有记录则返回null
     * @author BlackJack
     * @date 2026-01-15
     */
    @Select("SELECT MAX(level) FROM admin_package WHERE deleted = 0")
    Integer selectMaxLevel();
}