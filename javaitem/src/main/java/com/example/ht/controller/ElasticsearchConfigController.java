package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.config.ElasticsearchConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Elasticsearch 配置管理接口
 */
@Slf4j
@RestController
@RequestMapping("/api/elasticsearch/config")
@RequiredArgsConstructor
@Tag(name = "Elasticsearch配置管理", description = "Elasticsearch配置管理")
public class ElasticsearchConfigController {

    private final ElasticsearchConfig elasticsearchConfig;

    @GetMapping("/status")
    @Operation(summary = "查看当前ES配置状态")
    public Result<Map<String, Boolean>> getStatus() {
        Map<String, Boolean> status = new HashMap<>();
        status.put("enabled", elasticsearchConfig.isEnabled());
        status.put("productEnabled", elasticsearchConfig.isProductEnabled());
        status.put("categoryEnabled", elasticsearchConfig.isCategoryEnabled());
        status.put("mysqlFallbackEnabled", elasticsearchConfig.isMysqlFallbackEnabled());

        log.info("查询ES配置状态: {}", status);
        return Result.success(status);
    }

    @PostMapping("/toggle")
    @Operation(summary = "切换ES全局开关")
    public Result<String> toggleGlobal(
            @Parameter(description = "是否启用", required = true) @RequestParam Boolean enabled) {
        elasticsearchConfig.setEnabled(enabled);
        log.info("ES全局开关已切换为: {}", enabled);
        return Result.success("ES全局开关已" + (enabled ? "开启" : "关闭"));
    }

    @PostMapping("/product/toggle")
    @Operation(summary = "切换商品ES开关")
    public Result<String> toggleProduct(
            @Parameter(description = "是否启用", required = true) @RequestParam Boolean enabled) {
        elasticsearchConfig.setProductEnabled(enabled);
        log.info("商品ES开关已切换为: {}", enabled);
        return Result.success("商品ES开关已" + (enabled ? "开启" : "关闭"));
    }

    @PostMapping("/category/toggle")
    @Operation(summary = "切换分类ES开关")
    public Result<String> toggleCategory(
            @Parameter(description = "是否启用", required = true) @RequestParam Boolean enabled) {
        elasticsearchConfig.setCategoryEnabled(enabled);
        log.info("分类ES开关已切换为: {}", enabled);
        return Result.success("分类ES开关已" + (enabled ? "开启" : "关闭"));
    }
}
