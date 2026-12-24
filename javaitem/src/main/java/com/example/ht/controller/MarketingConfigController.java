package com.example.ht.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.Result;
import com.example.ht.entity.MarketingConfig;
import com.example.ht.entity.MarketingConfigHistory;
import com.example.ht.service.MarketingConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/marketing-config")
@RequiredArgsConstructor
public class MarketingConfigController {

    private final MarketingConfigService marketingConfigService;

    /**
     * 获取配置（管理后台与小程序共用）
     */
    @GetMapping("/{type}")
    public Result<MarketingConfig> getConfig(@PathVariable String type) {
        return Result.success(marketingConfigService.getByType(type));
    }

    /**
     * 更新配置
     */
    @PostMapping("/update")
    public Result<Boolean> updateConfig(@RequestBody Map<String, Object> params) {
        String type = (String) params.get("configType");
        String content = (String) params.get("configContent");
        Integer isEnabled = (Integer) params.get("isEnabled");
        String remark = (String) params.get("remark");
        return Result.success(marketingConfigService.updateConfig(type, content, isEnabled, remark));
    }

    /**
     * 获取历史记录
     */
    @GetMapping("/history/{type}")
    public Result<Page<MarketingConfigHistory>> getHistory(
            @PathVariable String type,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        return Result.success(marketingConfigService.getHistory(type, current, size));
    }

    /**
     * 回滚
     */
    @PostMapping("/rollback/{historyId}")
    public Result<Boolean> rollback(@PathVariable Long historyId) {
        return Result.success(marketingConfigService.rollback(historyId));
    }
}
