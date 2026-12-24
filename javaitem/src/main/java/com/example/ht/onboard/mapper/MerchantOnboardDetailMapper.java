package com.example.ht.onboard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.onboard.entity.MerchantOnboardDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface MerchantOnboardDetailMapper extends BaseMapper<MerchantOnboardDetail> {

    /**
     * 查询指定申请单的最大版本号
     * @param applyNo 申请单号
     * @return 最大版本号，如果没有记录则返回null
     */
    @Select("SELECT MAX(version) FROM merchant_onboard_detail WHERE apply_no = #{applyNo}")
    Integer selectMaxVersion(@Param("applyNo") String applyNo);
}

