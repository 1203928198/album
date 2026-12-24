package com.example.ht.feed.search;

import com.example.ht.common.Result;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 动态 ES 索引人工维护接口。 */
@RestController
@RequestMapping("/admin/dynamic")
@RequiredArgsConstructor
@Tag(name = "管理后台-动态 ES", description = "动态首页 ES 索引人工维护")
public class AdminDynamicElasticsearchController {

    private final DynamicElasticsearchSyncService syncService;
    private final AdminPermissionUtil adminPermissionUtil;

    @PostMapping("/sync-es-full")
    @Operation(summary = "手动全量同步动态到 ES", description = "首次上线或数据修复时调用；不会在应用启动时自动扫描千万级动态")
    public Result<Map<String, Object>> syncEsFull() {
        adminPermissionUtil.checkAdminPermission("动态 ES 全量同步", PermissionService.PERM_ES_COLLECT);
        boolean accepted = syncService.tryStartFullSync();
        Map<String, Object> status = syncService.fullSyncStatus();
        status.put("accepted", accepted);
        return Result.success(status);
    }

    @GetMapping("/sync-es-status")
    @Operation(summary = "查看动态 ES 全量同步状态")
    public Result<Map<String, Object>> syncEsStatus() {
        adminPermissionUtil.checkAdminPermission("查看动态 ES 全量同步状态", PermissionService.PERM_ES_COLLECT);
        return Result.success(syncService.fullSyncStatus());
    }
}
