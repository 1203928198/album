package com.example.ht.move.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.dto.MoveTaskQueueConfigDTO;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.product.dto.MoveTaskQueueOverviewVO;
import com.example.ht.service.BatchMoveService;
import com.example.ht.service.impl.move.MoveTaskQueue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/move/admin")
@RequiredArgsConstructor
@Tag(name = "管理后台-搬家模块", description = "搬家管理端私有接口（抓取配置/队列配置/任务历史）")
public class MoveAdminController {

    private final SystemConfigService systemConfigService;
    private final BatchMoveService batchMoveService;
    private final MoveTaskQueue moveTaskQueue;

    @GetMapping("/fetch-config")
    @Operation(summary = "读取商品抓取配置", description = "系统级抓取API地址和Cookie配置")
    public Result<Object> getFetchConfig() {
        return Result.success(systemConfigService.getProductFetchConfig());
    }

    @PostMapping("/fetch-config")
    @Operation(summary = "更新商品抓取配置", description = "更新系统级抓取API地址和Cookie配置")
    public Result<String> updateFetchConfig(
            @RequestParam(value = "apiBase", required = false) String apiBase,
            @RequestParam(value = "newApiBase", required = false) String newApiBase,
            @RequestParam(value = "tagsApi", required = false) String tagsApi,
            @RequestParam(value = "cookie", required = false) String cookie) {
        com.example.ht.newdata.dto.ProductFetchConfigDTO configDTO = new com.example.ht.newdata.dto.ProductFetchConfigDTO();
        configDTO.setApiBase(apiBase);
        configDTO.setNewApiBase(newApiBase);
        configDTO.setTagsApi(tagsApi);
        configDTO.setCookie(cookie);

        boolean success = systemConfigService.updateProductFetchConfig(configDTO);
        if (!success) {
            return Result.error(500, "商品抓取配置更新失败");
        }
        return Result.success("商品抓取配置更新成功");
    }

    @GetMapping("/queue-config")
    @Operation(summary = "查询搬家队列配置", description = "获取当前队列并行数、批次大小、休眠时长及活跃任务")
    public Result<MoveTaskQueueOverviewVO> getQueueConfig() {
        return Result.success(batchMoveService.getMoveTaskQueueOverview(null, null));
    }

    @PostMapping("/queue-config")
    @Operation(summary = "修改搬家队列配置", description = "设置最大并行数、批次大小、休眠时长，修改后立即生效")
    public Result<String> updateQueueConfig(
            @RequestParam(value = "maxParallelTasks", required = false) Integer maxParallelTasks,
            @RequestParam(value = "batchSize", required = false) Integer batchSize,
            @RequestParam(value = "batchSleepMs", required = false) Long batchSleepMs) {
        MoveTaskQueueConfigDTO configDTO = new MoveTaskQueueConfigDTO();
        configDTO.setMaxParallelTasks(maxParallelTasks);
        configDTO.setBatchSize(batchSize);
        configDTO.setBatchSleepMs(batchSleepMs);

        boolean success = systemConfigService.updateMoveTaskQueueConfig(configDTO);
        if (!success) {
            return Result.error(500, "配置更新失败");
        }

        moveTaskQueue.refreshConfigFromSystemConfig();
        return Result.success("配置更新成功");
    }

    @GetMapping("/task-history")
    @Operation(summary = "搬家任务历史", description = "分页查询全量用户搬家任务历史，支持多条件筛选")
    public Result<PageResult<MoveTaskQueueOverviewVO.MoveTaskItemVO>> getTaskHistory(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize,
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "userName", required = false) String userName,
            @RequestParam(value = "taskStatus", required = false) String taskStatus) {
        return Result.success(batchMoveService.getMoveTaskHistory(page, pageSize, userId, userName, taskStatus));
    }
}