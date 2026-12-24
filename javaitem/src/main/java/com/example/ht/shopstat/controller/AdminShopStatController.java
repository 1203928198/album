package com.example.ht.shopstat.controller;

import com.example.ht.common.Result;
import com.example.ht.security.PermissionService;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/admin/shop-stat")
@RequiredArgsConstructor
@Tag(name = "管理后台-店铺统计", description = "店铺统计人工维护接口")
public class AdminShopStatController {

    private final ShopStatService shopStatService;
    private final AdminPermissionUtil adminPermissionUtil;

    @PostMapping("/rebuild-all")
    @Operation(summary = "手动全量重建店铺统计", description = "仅供管理员在代码上线或数据修复时人工调用，不会被业务或定时任务自动调用")
    public Result<Map<String, Object>> rebuildAll() {
        adminPermissionUtil.checkAdminPermission("店铺统计全量重建", PermissionService.PERM_DASHBOARD_OVERVIEW);
        long startedAt = System.currentTimeMillis();
        log.warn("管理员开始手动全量重建店铺统计");
        shopStatService.rebuildAll();
        // 重建后必须立即同步 ES：rebuildAll() 内部只写 Redis（预热默认关闭时不生效）、不写 ES 脏集合，
        // 不同步的话 shop_stat 已修正而 shop_stat_view 仍是旧值，页面看不到变化，只能等次日 02:20。
        shopStatService.syncAllShopStatView();

        Map<String, Object> result = new HashMap<>();
        result.put("durationMs", System.currentTimeMillis() - startedAt);
        result.put("completedAt", LocalDateTime.now());
        return Result.success(result);
    }

    @PostMapping("/sync-es-full")
    @Operation(summary = "手动全量同步店铺统计到 ES", description = "上线首次灌入 shop_stat_view 时使用；不重建数据库统计，后续由增量队列持续同步")
    public Result<Map<String, Object>> syncEsFull() {
        adminPermissionUtil.checkAdminPermission("店铺统计ES全量同步", PermissionService.PERM_DASHBOARD_OVERVIEW);
        long startedAt = System.currentTimeMillis();
        log.warn("管理员开始手动全量同步店铺统计到 ES");
        shopStatService.syncAllShopStatView();

        Map<String, Object> result = new HashMap<>();
        result.put("durationMs", System.currentTimeMillis() - startedAt);
        result.put("completedAt", LocalDateTime.now());
        return Result.success(result);
    }
}
