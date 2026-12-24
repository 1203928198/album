package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.product.entity.ProductParseResult;
import com.example.ht.product.service.ProductSyncService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 商品同步API控制器
 *
 * @author ysg
 * @date 2025-11-30
 */
@Slf4j
@RestController
@RequestMapping("/productSync")
@RequiredArgsConstructor
@Tag(name = "ProductSync", description = "商品同步接口")
public class ProductSyncController {

    private final ProductSyncService productSyncService;

    /**
     * 解析商品URL
     * 从商品详情页URL提取商品信息
     */
    @PostMapping("/parse")
    @Operation(summary = "解析商品URL")
    public Result<ProductParseResult> parseProductUrl(@RequestBody Map<String, String> request) {
        String url = request.get("url");
        String priceStrategy = request.get("priceStrategy");

        if (url == null || url.trim().isEmpty()) {
            return Result.error("商品URL不能为空");
        }

        try {
            ProductParseResult result = productSyncService.parseProductUrl(url, priceStrategy);
            return Result.success(result);
        } catch (Exception e) {
            log.error("解析商品URL失败 url={}", url, e);
            return Result.error("解析失败: " + e.getMessage());
        }
    }

    /**
     * 批量同步商品
     * 创建同步任务，异步处理商品同步
     */
    @PostMapping("/sync/batch")
    @com.example.ht.feature.FeatureEntryRequired("materialSync")
    @Operation(summary = "批量同步商品")
    public Result<Map<String, Object>> batchSyncProducts(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 解析请求参数
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> products = (List<Map<String, Object>>) request.get("products");
        @SuppressWarnings("unchecked")
        Map<String, Object> globalSettings = (Map<String, Object>) request.get("globalSettings");

        if (products == null || products.isEmpty()) {
            return Result.error("商品列表不能为空");
        }

        // 提取URL列表
        List<String> urls = new java.util.ArrayList<>();
        for (Map<String, Object> product : products) {
            String url = (String) product.get("url");
            if (url != null && !url.trim().isEmpty()) {
                urls.add(url);
            }
        }

        if (urls.isEmpty()) {
            return Result.error("没有有效的商品URL");
        }

        // 提取全局设置
        String priceStrategy = products.get(0).get("priceStrategy") != null ?
                              (String) products.get(0).get("priceStrategy") : null;
        Long categoryId = products.get(0).get("categoryId") != null ?
                         Long.valueOf(products.get(0).get("categoryId").toString()) : null;
        Integer defaultStock = globalSettings != null && globalSettings.get("defaultStock") != null ?
                              Integer.valueOf(globalSettings.get("defaultStock").toString()) : 999;

        try {
            // 创建同步任务
            String taskNo = productSyncService.batchSyncProducts(
                urls, userId, priceStrategy, categoryId, defaultStock
            );

            // 返回任务信息
            Map<String, Object> response = new java.util.HashMap<>();
            response.put("taskNo", taskNo);
            response.put("totalCount", urls.size());
            response.put("message", "同步任务已创建");

            return Result.success(response);

        } catch (Exception e) {
            log.error("批量同步商品失败 userId={}", userId, e);
            return Result.error("同步失败: " + e.getMessage());
        }
    }

    /**
     * 查询同步任务状态
     * 用于轮询任务进度
     */
    @GetMapping("/sync/task/{taskNo}")
    @Operation(summary = "查询同步任务状态")
    public Result<Map<String, Object>> getSyncTaskStatus(@PathVariable String taskNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> taskStatus = productSyncService.getSyncTaskStatus(taskNo);

            if (taskStatus == null) {
                return Result.error("任务不存在");
            }

            return Result.success(taskStatus);

        } catch (Exception e) {
            log.error("查询同步任务失败 taskNo={}", taskNo, e);
            return Result.error("查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取同步任务历史列表
     * 分页查询当前用户的所有同步任务
     */
    @GetMapping("/sync/tasks")
    @Operation(summary = "获取同步任务历史列表")
    public Result<Map<String, Object>> getSyncTaskHistory(
            @RequestParam(required = false, defaultValue = "all") String status,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            // 解析日期参数
            java.time.LocalDateTime startDateTime = null;
            java.time.LocalDateTime endDateTime = null;

            if (startDate != null && !startDate.trim().isEmpty()) {
                startDateTime = java.time.LocalDate.parse(startDate).atStartOfDay();
            }
            if (endDate != null && !endDate.trim().isEmpty()) {
                endDateTime = java.time.LocalDate.parse(endDate).atTime(23, 59, 59);
            }

            Map<String, Object> result = productSyncService.getTaskHistory(
                userId, status, startDateTime, endDateTime, page, pageSize
            );

            return Result.success(result);

        } catch (Exception e) {
            log.error("查询同步任务历史失败 userId={}", userId, e);
            return Result.error("查询失败: " + e.getMessage());
        }
    }
}
