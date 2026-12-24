package com.example.ht.service;

import java.util.Map;

/**
 * 费率配置服务
 */
public interface FeeRateConfigService {

    /**
     * 获取费率配置（供前端使用）
     *
     * @param merchantType 商户类型: PERSONAL / ENTERPRISE
     * @return 格式化的费率配置Map
     */
    Map<String, Object> getFeeRateConfig(String merchantType);

    /**
     * 获取结算费率
     *
     * @param merchantType 商户类型
     * @param cycleType    周期类型 T1/D1/TS
     * @return 费率字符串，如 "0.05"
     */
    String getSettleFeeRate(String merchantType, String cycleType);

    /**
     * 获取取现费率
     *
     * @param merchantType 商户类型
     * @param cycleType    周期类型 T1/D1/D0/DM
     * @return 费率字符串，如 "0.05"
     */
    String getCashFeeRate(String merchantType, String cycleType);

    /**
     * 更新费率配置
     *
     * @param id      配置ID
     * @param feeRate 新费率
     * @param remark  备注
     * @return 是否成功
     */
    boolean updateFeeRate(Long id, String feeRate, String remark);

    /**
     * 清除缓存
     *
     * @param merchantType 商户类型，为空则清除所有
     */
    void clearCache(String merchantType);
}
