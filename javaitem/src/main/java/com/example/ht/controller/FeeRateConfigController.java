package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.entity.FeeRateConfig;
import com.example.ht.mapper.FeeRateConfigMapper;
import com.example.ht.service.FeeRateConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 费率配置Controller
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FeeRateConfigController {

    private final FeeRateConfigService feeRateConfigService;
    private final FeeRateConfigMapper feeRateConfigMapper;

    /**
     * 获取费率配置（前端进件页面使用）
     *
     * @param merchantType 商户类型: PERSONAL=个人, ENTERPRISE=企业/个体户
     */
    @GetMapping("/merchant/fee-rate-config")
    public Result<Map<String, Object>> getFeeRateConfig(
            @RequestParam(defaultValue = "PERSONAL") String merchantType) {
        log.info("[费率配置] 查询请求: merchantType={}", merchantType);
        Map<String, Object> config = feeRateConfigService.getFeeRateConfig(merchantType);
        return Result.success(config);
    }

    /**
     * 获取所有费率配置（管理后台使用）
     */
    @GetMapping("/admin/fee-rate-config/list")
    public Result<List<FeeRateConfig>> getAllFeeRateConfig() {
        List<FeeRateConfig> list = feeRateConfigMapper.selectList(null);
        return Result.success(list);
    }

    /**
     * 更新费率配置（管理后台使用）
     */
    @PutMapping("/admin/fee-rate-config/{id}")
    public Result<Boolean> updateFeeRate(
            @PathVariable Long id,
            @RequestBody Map<String, String> params) {
        String feeRate = params.get("feeRate");
        String remark = params.get("remark");

        log.info("[费率配置] 更新请求: id={}, feeRate={}, remark={}", id, feeRate, remark);
        boolean success = feeRateConfigService.updateFeeRate(id, feeRate, remark);
        return success ? Result.success(true) : Result.error("更新失败");
    }

    /**
     * 清除费率缓存
     */
    @PostMapping("/admin/fee-rate-config/clear-cache")
    public Result<Void> clearCache(@RequestParam(required = false) String merchantType) {
        feeRateConfigService.clearCache(merchantType);
        return Result.success();
    }
}
