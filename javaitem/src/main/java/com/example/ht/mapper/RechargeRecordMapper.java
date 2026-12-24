package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.RechargeRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 充值记录Mapper接口
 */
@Mapper
public interface RechargeRecordMapper extends BaseMapper<RechargeRecord> {
    
    /**
     * 根据充值单号查询充值记录
     */
    RechargeRecord selectByRechargeNo(@Param("rechargeNo") String rechargeNo);
    
    /**
     * 根据用户ID查询充值记录列表
     */
    java.util.List<RechargeRecord> selectByUserId(@Param("userId") Long userId);
}