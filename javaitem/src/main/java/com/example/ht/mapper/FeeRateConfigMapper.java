package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.entity.FeeRateConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 费率配置Mapper
 */
@Mapper
public interface FeeRateConfigMapper extends BaseMapper<FeeRateConfig> {

    /**
     * 根据商户类型查询所有启用的费率配置
     */
    List<FeeRateConfig> selectByMerchantType(@Param("merchantType") String merchantType);

    /**
     * 根据商户类型、费率类型、周期类型查询单条配置
     */
    FeeRateConfig selectOneFeeRate(@Param("merchantType") String merchantType,
                                   @Param("feeType") String feeType,
                                   @Param("cycleType") String cycleType);
}
