package com.example.ht.config.escollect;

import com.example.ht.common.Result;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import com.example.ht.productsync.service.EsFullSyncRoundService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * ES 采集配置管理接口（系统设置 → ES采集配置）。
 *
 * <p>配置存储于 system_config（group_data=17），启动时由
 * {@link EsCollectEnvironmentPostProcessor} 注入 Environment 供 ES 客户端与 Canal 使用。
 */
@Slf4j
@RestController
@RequestMapping("/admin/es-collect")
@RequiredArgsConstructor
@Tag(name = "管理后台-ES采集配置", description = "ES 与 Canal 采集配置管理及健康监控")
public class AdminEsCollectConfigController {

    private final EsCollectConfigService esCollectConfigService;
    private final EsFullSyncRoundService roundService;
    private final AdminPermissionUtil adminPermissionUtil;

    @GetMapping("/config")
    @Operation(summary = "查询 ES 采集配置快照")
    public Result<Map<String, Object>> getConfig() {
        requireAdmin("查看 ES 采集配置");
        try {
            return Result.success(esCollectConfigService.getSnapshot());
        } catch (Exception e) {
            log.warn("查询 ES 采集配置失败", e);
            return Result.error("查询配置失败: " + e.getMessage());
        }
    }

    @PutMapping("/config")
    @Operation(summary = "保存 ES 采集配置",
            description = "开关类保存后立即生效；连接类需重启 Java 生效")
    public Result<Map<String, Object>> updateConfig(@RequestBody Map<String, String> values) {
        requireAdmin("修改 ES 采集配置");
        try {
            return Result.success(esCollectConfigService.update(values));
        } catch (Exception e) {
            log.warn("保存 ES 采集配置失败", e);
            return Result.error("保存配置失败: " + e.getMessage());
        }
    }

    @PostMapping("/test")
    @Operation(summary = "测试 ES 与 Canal 连通性")
    public Result<Map<String, Object>> testConnection() {
        requireAdmin("测试 ES 采集链路连通性");
        try {
            return Result.success(esCollectConfigService.testConnection());
        } catch (Exception e) {
            log.warn("测试 ES 采集链路失败", e);
            return Result.error("连通性测试失败: " + e.getMessage());
        }
    }

    @GetMapping("/health")
    @Operation(summary = "查询 ES 采集健康状态", description = "只读：聚合 ES 集群健康与 Canal 采集指标")
    public Result<Map<String, Object>> getHealth() {
        requireAdmin("查看 ES 采集健康状态");
        try {
            return Result.success(esCollectConfigService.getHealth());
        } catch (Exception e) {
            log.warn("查询 ES 采集健康状态失败", e);
            return Result.error("查询健康状态失败: " + e.getMessage());
        }
    }

    // ==================== 全量同步轮次统计（只读） ====================

    @GetMapping("/full-sync/rounds")
    @Operation(summary = "全量同步轮次列表",
            description = "一次「开启 → 关闭」记为一轮；断点续跑会产生多轮，这里按时间倒序分页")
    public Result<Map<String, Object>> fullSyncRounds(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireAdmin("查看 ES 全量同步轮次");
        try {
            return Result.success(roundService.rounds(page, size));
        } catch (Exception e) {
            log.warn("查询全量同步轮次列表失败", e);
            return Result.error("查询轮次列表失败: " + e.getMessage());
        }
    }

    @GetMapping("/full-sync/last-round")
    @Operation(summary = "最近一轮全量同步结果",
            description = "总览（已同步/失败/耗时/结束方式/是否续跑）+ 大分类、小分类明细")
    public Result<Map<String, Object>> fullSyncLastRound() {
        requireAdmin("查看 ES 全量同步轮次");
        try {
            return Result.success(roundService.lastRound());
        } catch (Exception e) {
            log.warn("查询最近一轮全量同步结果失败", e);
            return Result.error("查询最近一轮结果失败: " + e.getMessage());
        }
    }

    @GetMapping("/full-sync/round/{batchId}/categories")
    @Operation(summary = "指定轮次的分类明细",
            description = "level：1-大分类，2-小分类，不传返回全部；支持分页与排序下推")
    public Result<Map<String, Object>> fullSyncRoundCategories(
            @PathVariable("batchId") Long batchId,
            @RequestParam(required = false) Integer level,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sortField,
            @RequestParam(required = false) String sortOrder) {
        requireAdmin("查看 ES 全量同步轮次");
        try {
            return Result.success(roundService.categories(batchId, level, page, size, sortField, sortOrder));
        } catch (Exception e) {
            log.warn("查询轮次分类明细失败, batchId={}", batchId, e);
            return Result.error("查询轮次分类明细失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/full-sync/rounds")
    @Operation(summary = "清空历史同步轮次",
            description = "只保留最近 keep 条，其余轮次及其分类明细一并删除；keep 最小为 1")
    public Result<Map<String, Object>> clearFullSyncRounds(@RequestParam(defaultValue = "1") int keep) {
        requireAdmin("清空 ES 全量同步轮次");
        try {
            return Result.success(roundService.clearRounds(keep));
        } catch (Exception e) {
            log.warn("清空同步轮次失败", e);
            return Result.error("清空轮次失败: " + e.getMessage());
        }
    }

    /**
     * 权限校验放在 try 之外：未登录(401)/无权限(403)需要按原语义抛出，
     * 不能被业务异常的兜底 catch 改写为 400。
     */
    private void requireAdmin(String operation) {
        adminPermissionUtil.checkAdminPermission(operation, PermissionService.PERM_ES_COLLECT);
    }
}
