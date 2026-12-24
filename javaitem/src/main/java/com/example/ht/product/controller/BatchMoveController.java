package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.moveProducts.MoveRequest;
import com.example.ht.product.entity.AdminTaskRecord;
import com.example.ht.product.entity.MoveConfig;
import com.example.ht.service.BatchMoveService;
import com.example.ht.service.impl.move.ProductService;
import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/move-batch")
@Tag(name = "Batch", description = "批量搬家相关接口")
public class BatchMoveController {

    @Autowired
    private BatchMoveService batchMoveService;

    @Autowired
    private ProductService productService;

    @GetMapping("/query-config/{userId}")
    @Operation(summary = "查询用户资源配置", description = "一次性获取用户资源链接的配置数据")
    public Result<MoveRequest> queryConfig(@PathVariable Long userId,
                                           @RequestParam(value = "resourceUrl") String resourceUrl)
            throws JsonProcessingException {
        log.info("[批量搬家] 查询用户资源配置, userId={}", userId);
        MoveRequest moveRequest = batchMoveService.selectConfig(resourceUrl, userId);
        fillStoreInfo(moveRequest, resourceUrl);
        return Result.success(moveRequest);
    }

    @PostMapping("/save-config")
    @Operation(summary = "保存配置", description = "保存用户资源链接配置")
    public Result<String> saveConfig(@RequestBody MoveRequest moveRequest) throws JsonProcessingException {
        log.info("[批量搬家] 保存用户配置, request={}", moveRequest);
        fillStoreInfo(moveRequest, moveRequest.getResourceUrl());
        batchMoveService.saveConfig(moveRequest);
        return Result.success("保存成功");
    }

    @GetMapping("/delete-config/{userId}")
    @Operation(summary = "删除配置", description = "删除用户资源链接配置")
    public Result<String> deleteConfig(@PathVariable Long userId,
                                       @RequestParam(value = "resourceUrl") String resourceUrl)
            throws JsonProcessingException {
        log.info("[批量搬家] 删除用户配置, resourceUrl={}", resourceUrl);
        batchMoveService.deleteConfig(userId, resourceUrl);
        return Result.success("删除成功");
    }

    @GetMapping("/queryUrlList/{userId}")
    @Operation(summary = "查询配置列表", description = "查询用户配置列表")
    public Result<List<MoveConfig>> queryUrlList(@PathVariable Long userId) {
        log.info("[批量搬家] 查询用户配置列表, userId={}", userId);
        List<MoveConfig> result = batchMoveService.queryUrlList(userId);
        return Result.success(result);
    }

    @PostMapping("/auto-move")
    @com.example.ht.feature.FeatureEntryRequired("materialSync")
    @Operation(summary = "自动搬家登记", description = "登记自动搬家任务")
    public Result<String> autoMove(@RequestBody MoveRequest moveRequest) throws JsonProcessingException {
        log.info("[批量搬家] 自动搬家登记, request={}", moveRequest);
        batchMoveService.checkMoveTask(moveRequest, "1");
        batchMoveService.registerMoveTask(moveRequest, "1");
        return Result.success("登记成功");
    }

    @PostMapping("/one-key-move")
    @com.example.ht.feature.FeatureEntryRequired("materialSync")
    @Operation(summary = "一键搬家登记", description = "登记一键搬家任务")
    public Result<Map<String, Object>> oneKeyMove(@RequestBody MoveRequest moveRequest) {
        log.info("[批量搬家] 一键搬家登记, request={}", moveRequest);

        boolean isExist = batchMoveService.checkMoveTaskByCache(moveRequest, "2");
        if (isExist) {
            return Result.error("已存在一键搬家任务");
        }

        boolean isLimit = batchMoveService.checkMoveTaskLimit(moveRequest);
        if (isLimit) {
            return Result.error("单日一键搬家任务超限");
        }

        Map<String, Object> submitResult = batchMoveService.oneKeyMove(moveRequest);
        String queueStatus = String.valueOf(submitResult.get("queue_status"));
        long estimatedWaitSeconds = submitResult.get("estimated_wait_seconds") != null
                ? ((Number) submitResult.get("estimated_wait_seconds")).longValue() : 0;
        if ("waiting".equals(queueStatus)) {
            int queuePosition = ((Number) submitResult.get("queue_position")).intValue();
            return Result.success(
                    200,
                    String.format("已进入队列，当前排队第%d位，预计等待%d秒", queuePosition, estimatedWaitSeconds),
                    submitResult
            );
        }
        if ("running".equals(queueStatus) && estimatedWaitSeconds > 0) {
            return Result.success(
                    200,
                    String.format("任务执行中，预计还需%d秒", estimatedWaitSeconds),
                    submitResult
            );
        }
        return Result.success(200, "登记成功，任务已开始执行", submitResult);
    }

    @GetMapping("/query-task/{userId}")
    @Operation(summary = "任务查询", description = "查询用户搬家任务")
    public Result<Map<String, Object>> queryTask(@PathVariable Long userId,
                                                 @RequestParam(value = "resourceUrl") String resourceUrl) {
        log.info("[批量搬家] 查询任务, userId={}", userId);
        Map<String, Object> result = batchMoveService.queryTask(userId, resourceUrl);
        if (result == null) {
            return Result.success(200, "当前无一键搬家任务", null);
        }
        if (result != null) {
            return Result.success(200, "查询成功", result);
        }
        if (result == null) {
            return Result.success(200, "当前无一键搬家任务", null);
        }
        return Result.success(200, "查询成功", result);
    }

    @GetMapping("/stop-task/{userId}")
    @Operation(summary = "任务终止", description = "终止一键搬家任务")
    public Result<Map<String, Object>> stopTask(@PathVariable Long userId,
                                                @RequestParam(value = "resourceUrl") String resourceUrl,
                                                @RequestParam(value = "oprType", required = false) String oprType) {
        Map<String, Object> result = batchMoveService.stopTask(userId, resourceUrl, oprType);
        if (result == null) {
            return Result.success(200, "当前无一键搬家任务", null);
        }
        return Result.success(200, String.valueOf(result.getOrDefault("message", "取消请求已受理")), result);
    }

    @GetMapping("/latest-completed-task/{userId}")
    @Operation(summary = "查询最近完成的一键搬家记录", description = "查询指定用户最近一次已完成的一键搬家任务记录")
    public Result<AdminTaskRecord> latestCompletedTask(@PathVariable Long userId, @RequestParam(value = "resourceUrl") String resourceUrl) {
        log.info("[批量搬家] 查询最近完成的一键搬家记录, userId={}, resourceUrl={}", userId, resourceUrl);
        AdminTaskRecord record = batchMoveService.findLatestCompletedOneKeyTask(userId, resourceUrl);
        if (record == null) {
            return Result.success(200, "暂无已完成的一键搬家记录", null);
        }
        return Result.success(200, "查询成功", record);
    }

    private void fillStoreInfo(MoveRequest moveRequest, String resourceUrl) {
        if (moveRequest == null || !hasText(resourceUrl)) {
            return;
        }
        boolean needFill = !hasText(moveRequest.getAlbumId())
                || !hasText(moveRequest.getStoreName())
                || !hasText(moveRequest.getStoreAvatar());
        if (!needFill) {
            return;
        }
        try {
            ProductService.StoreInfo storeInfo = productService.resolveStoreInfo(resourceUrl);
            if (storeInfo == null) {
                return;
            }
            if (!hasText(moveRequest.getAlbumId())) {
                moveRequest.setAlbumId(storeInfo.getAlbumId());
            }
            if (!hasText(moveRequest.getStoreName())) {
                moveRequest.setStoreName(storeInfo.getStoreName());
            }
            if (!hasText(moveRequest.getStoreAvatar())) {
                moveRequest.setStoreAvatar(storeInfo.getStoreAvatar());
            }
        } catch (Exception e) {
            log.warn("[批量搬家] 解析店铺信息失败, resourceUrl={}, error={}", resourceUrl, e.getMessage());
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
