package com.example.ht.canal;

import com.example.ht.common.Result;
import com.example.ht.product.service.EsFullSyncLock;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ES 采集兜底巡检 —— 管理端状态接口。
 *
 * <p>核心兜底逻辑（{@link CanalEsFallbackTask} + {@link CanalEsFallbackStatus}）已由定时任务每 60s
 * 写入内存快照，但此前结果只落在日志里，管理端无从查看。本接口把最近一轮的「任务运行健康」
 * 与水位置快照以只读方式暴露给管理端，<b>不触发任何巡检或写操作</b>，不影响生产链路。</p>
 *
 * <p>交付背景：客户希望能在后台直接看到兜底任务状态（最近巡检时间 / 是否在运行 / 是否持有锁），
 * 以便测试和判断任务是否正常工作。</p>
 */
@Slf4j
@RestController
@RequestMapping("/admin/es-fallback")
@RequiredArgsConstructor
@Tag(name = "管理后台-ES兜底巡检状态", description = "只读暴露兜底巡检任务的健康状态与水位置快照")
public class AdminEsFallbackStatusController {

    /** 巡检周期（ms），与 {@link CanalEsFallbackTask#inspectAndRefill()} 的 fixedDelay 对齐 */
    private static final long INSPECT_INTERVAL_MS = 60_000L;

    /**
     * 心跳新鲜度阈值：距上次巡检超过该值（2.5 个巡检周期）即判定任务未在运行。
     * 采用 2.5 倍而非 1 倍，容忍单轮偶发卡顿，避免误报。
     */
    private static final long STALE_THRESHOLD_MS = (long) (INSPECT_INTERVAL_MS * 2.5);

    private final CanalEsFallbackStatus fallbackStatus;
    private final EsFullSyncLock esFullSyncLock;
    private final AdminPermissionUtil adminPermissionUtil;

    @Value("${app.scheduling.enabled:true}")
    private boolean schedulingEnabled;

    @GetMapping("/status")
    @Operation(summary = "查询 ES 兜底巡检状态",
            description = "只读：返回任务运行健康（最近巡检时间/是否在运行/是否持有锁）与水位置快照，不触发巡检")
    public Result<Map<String, Object>> status() {
        requireAdmin("查看 ES 兜底巡检状态");
        try {
            long now = System.currentTimeMillis();
            long lastInspectAt = fallbackStatus.getLastInspectAt();
            boolean inspectedBefore = lastInspectAt > 0;
            boolean running = schedulingEnabled && inspectedBefore
                    && (now - lastInspectAt <= STALE_THRESHOLD_MS);

            Map<String, Object> taskHealth = new LinkedHashMap<>();
            taskHealth.put("lastInspectAt", lastInspectAt > 0 ? lastInspectAt : null);
            taskHealth.put("running", running);
            taskHealth.put("schedulingEnabled", schedulingEnabled);
            taskHealth.put("lockHeld", esFullSyncLock.isLocked());
            taskHealth.put("lastInspectAgeSeconds", inspectedBefore ? (now - lastInspectAt) / 1000 : null);

            long lastErrorAt = fallbackStatus.getLastErrorAt();
            taskHealth.put("lastInspectSuccess", fallbackStatus.isLastInspectSuccess());
            taskHealth.put("lastErrorAt", lastErrorAt > 0 ? lastErrorAt : null);
            taskHealth.put("lastErrorAgeSeconds", lastErrorAt > 0 ? (now - lastErrorAt) / 1000 : null);
            taskHealth.put("lastErrorMessage", fallbackStatus.getLastErrorMessage());

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("taskHealth", taskHealth);
            Map<String, Object> cfg = new LinkedHashMap<>();
            cfg.put("inspectIntervalMs", INSPECT_INTERVAL_MS);
            cfg.put("staleThresholdMs", STALE_THRESHOLD_MS);
            // 定向补齐触发阈值：单一事实源为 CanalEsFallbackTask 常量（只读展示，仍不可配置），
            // 避免前端硬编码 2000/200/30 与后端脱节，导致「有差值却不补」无法解释。
            cfg.put("productIdLagThreshold", CanalEsFallbackTask.PRODUCT_ID_LAG_THRESHOLD);
            cfg.put("categoryIdLagThreshold", CanalEsFallbackTask.CATEGORY_ID_LAG_THRESHOLD);
            cfg.put("timeLagThresholdMinutes", CanalEsFallbackTask.TIME_LAG_THRESHOLD_MINUTES);
            cfg.put("productUpdateTimeWatermarkEnabled", CanalEsFallbackTask.UPDATE_TIME_WATERMARK_ENABLED);
            // 单轮补齐上限：滞后量超过它时不会一轮补完，页面须说明「剩余下轮继续」，否则会被误判为没补
            cfg.put("refillBatchSize", CanalEsFallbackTask.REFILL_BATCH_SIZE);
            cfg.put("refillMaxBatches", CanalEsFallbackTask.REFILL_MAX_BATCHES);
            cfg.put("refillMaxRecords", CanalEsFallbackTask.REFILL_MAX_RECORDS);
            result.put("config", cfg);
            result.put("watermark", fallbackStatus.snapshot());
            result.put("generatedAt", now);
            return Result.success(result);
        } catch (Exception e) {
            log.warn("查询 ES 兜底巡检状态失败", e);
            return Result.error("查询兜底巡检状态失败: " + e.getMessage());
        }
    }

    /**
     * 权限校验放在业务之外：未登录(401)/无权限(403)需按原语义抛出，不被业务异常兜底改写。
     */
    private void requireAdmin(String operation) {
        adminPermissionUtil.checkAdminPermission(operation, PermissionService.PERM_ES_FALLBACK);
    }
}