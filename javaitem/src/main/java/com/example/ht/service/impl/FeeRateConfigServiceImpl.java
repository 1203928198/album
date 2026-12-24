package com.example.ht.service.impl;

import cn.hutool.core.util.StrUtil;
import com.example.ht.entity.FeeRateConfig;
import com.example.ht.mapper.FeeRateConfigMapper;
import com.example.ht.service.FeeRateConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 费率配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeeRateConfigServiceImpl implements FeeRateConfigService {

    private final FeeRateConfigMapper feeRateConfigMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    private static final String CACHE_KEY_PREFIX = "fee_rate_config:";
    private static final long CACHE_EXPIRE_HOURS = 1;

    private static final String DEFAULT_FEE_RATE = "0.05";
    private static final String DEFAULT_FIXED_AMT = "0.00";

    @Override
    public Map<String, Object> getFeeRateConfig(String merchantType) {
        // 1. 尝试从缓存获取
        String cacheKey = CACHE_KEY_PREFIX + merchantType;
        @SuppressWarnings("unchecked")
        Map<String, Object> cached = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.debug("[费率配置] 从缓存获取: merchantType={}", merchantType);
            return cached;
        }

        // 2. 从数据库查询
        List<FeeRateConfig> configs = feeRateConfigMapper.selectByMerchantType(merchantType);

        // 3. 格式化为前端需要的结构
        Map<String, Object> result = formatConfigForFrontend(configs);

        // 4. 写入缓存
        redisTemplate.opsForValue().set(cacheKey, result, CACHE_EXPIRE_HOURS, TimeUnit.HOURS);
        log.info("[费率配置] 已缓存: merchantType={}, configs={}", merchantType, configs.size());

        return result;
    }

    @Override
    public String getSettleFeeRate(String merchantType, String cycleType) {
        return getFeeRate(merchantType, FeeRateConfig.FEE_TYPE_SETTLE, cycleType);
    }

    @Override
    public String getCashFeeRate(String merchantType, String cycleType) {
        return getFeeRate(merchantType, FeeRateConfig.FEE_TYPE_CASH, cycleType);
    }

    /**
     * 获取费率（内部方法）
     */
    private String getFeeRate(String merchantType, String feeType, String cycleType) {
        // 先尝试从缓存的完整配置中获取
        Map<String, Object> config = getFeeRateConfig(merchantType);

        String typeKey = FeeRateConfig.FEE_TYPE_SETTLE.equals(feeType) ? "settle" : "cash";
        @SuppressWarnings("unchecked")
        Map<String, Map<String, String>> typeConfig = (Map<String, Map<String, String>>) config.get(typeKey);

        if (typeConfig != null && typeConfig.containsKey(cycleType)) {
            return typeConfig.get(cycleType).get("feeRate");
        }

        // 缓存没有，查数据库
        FeeRateConfig feeRateConfig = feeRateConfigMapper.selectOneFeeRate(merchantType, feeType, cycleType);
        if (feeRateConfig != null) {
            return formatFeeRate(feeRateConfig.getFeeRate());
        }

        log.warn("[费率配置] 未找到配置，使用默认值: merchantType={}, feeType={}, cycleType={}",
                merchantType, feeType, cycleType);
        return DEFAULT_FEE_RATE;
    }

    @Override
    public boolean updateFeeRate(Long id, String feeRate, String remark) {
        FeeRateConfig config = feeRateConfigMapper.selectById(id);
        if (config == null) {
            return false;
        }

        config.setFeeRate(new BigDecimal(feeRate));
        if (StrUtil.isNotBlank(remark)) {
            config.setRemark(remark);
        }

        int rows = feeRateConfigMapper.updateById(config);
        if (rows > 0) {
            clearCache(config.getMerchantType());
            log.info("[费率配置] 更新成功: id={}, feeRate={}", id, feeRate);
        }
        return rows > 0;
    }

    @Override
    public void clearCache(String merchantType) {
        if (StrUtil.isBlank(merchantType)) {
            redisTemplate.delete(CACHE_KEY_PREFIX + FeeRateConfig.MERCHANT_TYPE_PERSONAL);
            redisTemplate.delete(CACHE_KEY_PREFIX + FeeRateConfig.MERCHANT_TYPE_ENTERPRISE);
            log.info("[费率配置] 清除所有缓存");
        } else {
            redisTemplate.delete(CACHE_KEY_PREFIX + merchantType);
            log.info("[费率配置] 清除缓存: merchantType={}", merchantType);
        }
    }

    /**
     * 格式化配置为前端需要的结构
     */
    private Map<String, Object> formatConfigForFrontend(List<FeeRateConfig> configs) {
        Map<String, Map<String, String>> settleMap = new HashMap<>();
        Map<String, Map<String, String>> cashMap = new HashMap<>();

        for (FeeRateConfig config : configs) {
            Map<String, String> item = new HashMap<>();
            item.put("feeRate", formatFeeRate(config.getFeeRate()));
            item.put("fixedAmt", formatFeeRate(config.getFixedAmt()));

            if (FeeRateConfig.FEE_TYPE_SETTLE.equals(config.getFeeType())) {
                settleMap.put(config.getCycleType(), item);
            } else {
                cashMap.put(config.getCycleType(), item);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("settle", settleMap);
        result.put("cash", cashMap);
        return result;
    }

    /**
     * 格式化费率为字符串（保留2位小数）
     */
    private String formatFeeRate(BigDecimal rate) {
        if (rate == null) {
            return DEFAULT_FIXED_AMT;
        }
        DecimalFormat df = new DecimalFormat("0.00");
        return df.format(rate);
    }
}
