package com.example.ht.membership.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.CardPackage;
import com.example.ht.membership.dto.MembershipPlanDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CardPackageMapper extends BaseMapper<CardPackage> {
    List<MembershipPlanDTO> selectEnabledPlans();
    List<MembershipPlanDTO> selectPlansByPriceRange(@Param("min") Double min, @Param("max") Double max);
    MembershipPlanDTO selectPlanDetail(@Param("id") Long id);
}
