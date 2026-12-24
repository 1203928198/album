package com.example.ht.membership.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.membership.entity.MembershipPackageBenefit;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 套餐权益关联 Mapper 接口
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Mapper
public interface MembershipPackageBenefitMapper extends BaseMapper<MembershipPackageBenefit> {

    /**
     * 根据套餐ID查询权益关联列表
     *
     * @param packageId 套餐ID
     * @return 权益关联列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Select("SELECT * FROM membership_package_benefit WHERE package_id = #{packageId}")
    List<MembershipPackageBenefit> selectByPackageId(@Param("packageId") Long packageId);
}
