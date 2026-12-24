package com.example.ht.imagesearch.controller;

import com.example.ht.common.Result;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.es.ImageSearchEsBackfillService;
import com.example.ht.imagesearch.service.ImageSearchServiceConfigService;
import com.example.ht.imagesearch.service.ImageSearchSyncStatsService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/admin/image-search-services")
@RequiredArgsConstructor
public class AdminImageSearchServiceConfigController {

    private final ImageSearchServiceConfigService configService;
    private final ImageSearchSyncStatsService syncStatsService;
    private final ImageSearchEsBackfillService esBackfillService;
    private final PermissionService permissionService;

    private void requireAdmin() {
        permissionService.requireAdmin(SecurityUserUtil.currentUserIdOrNull());
    }

    @GetMapping
    public Result<List<ImageSearchServiceConfig>> list() {
        requireAdmin();
        return Result.success(configService.listAll());
    }

    @PostMapping
    public Result<ImageSearchServiceConfig> create(@RequestBody ImageSearchServiceConfig config) {
        try {
            requireAdmin();
            return Result.success(configService.createConfig(config));
        } catch (Exception e) {
            log.warn("新增搜图服务配置失败", e);
            return Result.error(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public Result<ImageSearchServiceConfig> update(@PathVariable Long id,
                                                   @RequestBody ImageSearchServiceConfig config) {
        try {
            requireAdmin();
            return Result.success(configService.updateConfig(id, config));
        } catch (Exception e) {
            log.warn("更新搜图服务配置失败: id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        try {
            requireAdmin();
            configService.deleteConfig(id);
            return Result.success();
        } catch (Exception e) {
            log.warn("删除搜图服务配置失败: id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{id}/test")
    public Result<Void> test(@PathVariable Long id) {
        try {
            requireAdmin();
            configService.testConnection(id);
            return Result.success();
        } catch (Exception e) {
            log.warn("测试搜图服务连接失败: id={}", id, e);
            return Result.error("连接测试失败: " + e.getMessage());
        }
    }

    @GetMapping("/{id}/status")
    public Result<Map<String, Object>> status(@PathVariable Long id) {
        try {
            requireAdmin();
            return Result.success(configService.getStatus(id));
        } catch (Exception e) {
            log.warn("获取搜图服务状态失败: id={}", id, e);
            return Result.error("获取状态失败: " + e.getMessage());
        }
    }

    @GetMapping("/sync/overview")
    public Result<Map<String, Object>> syncOverview(@RequestParam(required = false) Long serviceId,
                                                    @RequestParam(required = false, defaultValue = "total") String dateType,
                                                    @RequestParam(required = false) String startDate,
                                                    @RequestParam(required = false) String endDate) {
        try {
            requireAdmin();
            return Result.success(syncStatsService.overview(serviceId, dateType, startDate, endDate));
        } catch (Exception e) {
            log.warn("获取搜图统计概览失败: serviceId={}", serviceId, e);
            return Result.error("获取统计失败: " + e.getMessage());
        }
    }

    @PostMapping("/sync/refresh")
    public Result<Map<String, Object>> refreshSyncStats(@RequestParam(required = false) Long serviceId,
                                                        @RequestParam(required = false, defaultValue = "stats") String mode) {
        try {
            requireAdmin();
            return Result.success(syncStatsService.refresh(serviceId, mode));
        } catch (Exception e) {
            log.warn("强制刷新搜图统计失败: serviceId={}", serviceId, e);
            return Result.error("刷新失败: " + e.getMessage());
        }
    }

    @PostMapping("/sync/rebuild-facts")
    public Result<Map<String, Object>> rebuildFactsDisabled() {
        requireAdmin();
        return Result.error(410, "在线全量重建已禁用，请在维护窗口执行离线迁移任务");
    }

    @GetMapping("/sync/rebuild-facts/{jobId}")
    public Result<Map<String, Object>> rebuildFactsStatusDisabled(@PathVariable String jobId) {
        requireAdmin();
        return Result.error(410, "在线全量重建已禁用，请在维护窗口执行离线迁移任务");
    }

    @GetMapping("/sync/users")
    public Result<Map<String, Object>> syncUsers(@RequestParam(required = false) Long serviceId,
                                                 @RequestParam(defaultValue = "1") Integer page,
                                                 @RequestParam(defaultValue = "20") Integer size,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(required = false, defaultValue = "total") String dateType,
                                                 @RequestParam(required = false) String startDate,
                                                 @RequestParam(required = false) String endDate) {
        try {
            requireAdmin();
            return Result.success(syncStatsService.userStats(serviceId, page, size, keyword, status, dateType, startDate, endDate));
        } catch (Exception e) {
            log.warn("获取搜图用户统计失败: serviceId={}", serviceId, e);
            return Result.error("获取统计失败: " + e.getMessage());
        }
    }

    @GetMapping("/sync/images")
    public Result<Map<String, Object>> syncImages(@RequestParam(required = false) Long serviceId,
                                                  @RequestParam(defaultValue = "1") Integer page,
                                                  @RequestParam(defaultValue = "20") Integer size,
                                                  @RequestParam(required = false) Long userId,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String transferSourceType,
                                                  @RequestParam(required = false) String nickname,
                                                  @RequestParam(required = false, defaultValue = "total") String dateType,
                                                  @RequestParam(required = false) String startDate,
                                                  @RequestParam(required = false) String endDate) {
        try {
            requireAdmin();
            return Result.success(syncStatsService.imageItems(serviceId, page, size, userId, status, keyword, transferSourceType, nickname, dateType, startDate, endDate));
        } catch (Exception e) {
            log.warn("获取搜图图片统计失败: serviceId={}", serviceId, e);
            return Result.error("获取统计失败: " + e.getMessage());
        }
    }

    @GetMapping("/sync/workers")
    public Result<Map<String, Object>> workerStats(
            @RequestParam(required = false) Long serviceId) {
        try {
            requireAdmin();
            return Result.success(syncStatsService.workerStats(serviceId));
        } catch (Exception e) {
            log.warn("获取搜图 Worker 统计失败: serviceId={}", serviceId, e);
            return Result.error("获取 Worker 统计失败: " + e.getMessage());
        }
    }

    /**
     * 「待同步 fact 行里没有任务行」的抽样占比（下发通道是否卡住）。
     *
     * <p>2026-09-30 甲方反馈「下发任务未修复」：管理端只显示"待同步"总数，看不出这些行
     * 有没有被下发。本接口转发 Python {@code /stats/seed-gap}（有界抽样，默认 2,000 行），
     * 返回 {@code missingTask / missingTaskRatio} 等字段：占比高 = 下发卡住。</p>
     */
    @GetMapping("/sync/seed-gap")
    public Result<Map<String, Object>> seedGap(
            @RequestParam(required = false) Long serviceId,
            @RequestParam(required = false, defaultValue = "2000") Integer sample) {
        try {
            requireAdmin();
            return Result.success(syncStatsService.seedGap(serviceId, sample));
        } catch (Exception e) {
            log.warn("获取搜图下发缺口抽样失败: serviceId={}, sample={}", serviceId, sample, e);
            return Result.error("获取下发缺口抽样失败: " + e.getMessage());
        }
    }

    @GetMapping("/sync/workers/history")
    public Result<Map<String, Object>> workerHistory(
            @RequestParam(required = false) Long serviceId,
            @RequestParam(required = false, defaultValue = "24") Integer hours) {
        try {
            requireAdmin();
            return Result.success(syncStatsService.workerHistory(serviceId, hours));
        } catch (Exception e) {
            log.warn("获取搜图 Worker 小时历史失败: serviceId={}, hours={}", serviceId, hours, e);
            return Result.error("获取 Worker 历史失败: " + e.getMessage());
        }
    }

    /** 搜图统计失败修复：把指定商品图片的永久失败同步任务重置为可重试（需求8）。 */
    @PostMapping("/sync/retry-failed")
    public Result<Map<String, Object>> retryFailedSyncTasks(
            @RequestParam(required = false) Long serviceId,
            @RequestBody(required = false) Map<String, Object> body) {
        try {
            requireAdmin();
            List<Integer> indexIds = new java.util.ArrayList<>();
            Object raw = body == null ? null : body.get("indexIds");
            if (raw instanceof List) {
                for (Object item : (List<?>) raw) {
                    if (item instanceof Number) {
                        indexIds.add(((Number) item).intValue());
                    } else if (item != null) {
                        try {
                            indexIds.add(Integer.valueOf(String.valueOf(item).trim()));
                        } catch (NumberFormatException ignored) {
                            // 忽略非法项
                        }
                    }
                }
            }
            return Result.success(syncStatsService.retryFailed(serviceId, indexIds));
        } catch (Exception e) {
            log.warn("搜图统计失败重试失败: serviceId={}", serviceId, e);
            return Result.error("失败重试出错: " + e.getMessage());
        }
    }

    @GetMapping("/es/status")
    public Result<Map<String, Object>> esStatus() {
        try {
            requireAdmin();
            return Result.success(esBackfillService.status());
        } catch (Exception e) {
            log.warn("获取 ES 投影状态失败", e);
            return Result.error("获取 ES 状态失败: " + e.getMessage());
        }
    }

    @PutMapping("/es/mode")
    public Result<Map<String, Object>> switchEsMode(@RequestParam String mode) {
        try {
            requireAdmin();
            return Result.success(esBackfillService.switchAssociationStore(mode));
        } catch (Exception e) {
            log.warn("切换搜图关联存储失败: mode={}", mode, e);
            return Result.error("切换失败: " + e.getMessage());
        }
    }

    @PostMapping("/es/backfill")
    public Result<Map<String, Object>> enqueueEsBackfill(
            @RequestParam(required = false, defaultValue = "0") Long afterIndexId,
            @RequestParam(required = false) Integer limit
    ) {
        try {
            requireAdmin();
            return Result.success(esBackfillService.enqueueAfter(afterIndexId, limit));
        } catch (Exception e) {
            log.warn("提交 ES 历史投影任务失败: afterIndexId={}, limit={}", afterIndexId, limit, e);
            return Result.error("提交回填失败: " + e.getMessage());
        }
    }
}
