package com.example.ht.imagesearch.controller;

import com.example.ht.common.Result;
import com.example.ht.imagesearch.service.SyncHotConfigService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 搜图同步/统计动态参数"读取/保存配置"管理接口（需求 9-1 后端能力）。
 *
 * <p>路径挂载在既有管理端 {@code /admin/image-search-services} 下：
 * <ul>
 *   <li>GET /admin/image-search-services/sync/config —— 返回全部已知参数的有效值快照
 *       （含默认值/存储值/来源 source=db|default）与本分组原始行，供管理端渲染；</li>
 *   <li>PUT /admin/image-search-services/sync/config —— 请求体 {@code {"sync_xxx": "值", ...}}
 *       逐项写入 system_config（复用 SystemConfigService 写入/缓存失效先例），返回保存后快照。</li>
 * </ul>
 *
 * <p>键名清单见 {@link SyncHotConfigService} 常量；未配置/非法值回退 env/yml 默认。
 * worker 每次轮询按 config_key 直查 DB，故保存后最迟一个轮询周期生效、无需重启。
 *
 * <p>管理端修改/展示界面由 admin-panel 负责实现，本仓库仅提供后端能力；
 * 除管理员权限外不做业务校验（透传保存任意非空 key/value 到通用配置表）。
 */
@Slf4j
@RestController
@RequestMapping("/admin/image-search-services/sync/config")
@RequiredArgsConstructor
public class AdminImageSearchSyncConfigController {

    private final SyncHotConfigService syncHotConfigService;
    private final PermissionService permissionService;

    private void requireAdmin() {
        permissionService.requireAdmin(SecurityUserUtil.currentUserIdOrNull());
    }

    /**
     * 读取当前同步/统计动态参数（有效值 + 默认回退 + 存储值）。
     * 管理端界面（admin-panel）待做，可据此渲染各键编辑控件。
     */
    @GetMapping
    public Result<Map<String, Object>> getSyncConfig() {
        try {
            requireAdmin();
            return Result.success(syncHotConfigService.getSnapshot());
        } catch (Exception e) {
            // 异常细节只进日志：直接回 e.getMessage() 可能把 SQL 片段/表名/内部路径带给前端。
            log.warn("读取搜图同步/统计动态配置失败", e);
            return Result.error("读取同步参数配置失败，请查看服务端日志");
        }
    }

    /**
     * 保存/更新同步/统计动态参数（请求体 {"configKey": "configValue", ...}，可一次多键）。
     *
     * <p>采用**两阶段**写入：先对全部键做白名单 + 类型/范围校验，任何一项不合法就整体拒绝、
     * 一条都不写；全部通过后才逐项落库。原实现边校验边写，前几项已入库后才返回"保存失败"，
     * 配置会停在半生效状态，前端也无法判断哪些生效了。
     */
    @PutMapping
    public Result<Map<String, Object>> updateSyncConfig(@RequestBody Map<String, String> params) {
        try {
            requireAdmin();
            if (params == null || params.isEmpty()) {
                return Result.error("请求体为空，未保存任何改动");
            }

            List<String> invalidKeys = new ArrayList<>();
            for (Map.Entry<String, String> entry : params.entrySet()) {
                if (entry.getKey() == null || entry.getKey().trim().isEmpty() || entry.getValue() == null) {
                    invalidKeys.add(String.valueOf(entry.getKey()));
                    continue;
                }
                if (!syncHotConfigService.validateSyncParam(entry.getKey().trim(), entry.getValue())) {
                    invalidKeys.add(entry.getKey());
                }
            }
            if (!invalidKeys.isEmpty()) {
                log.warn("同步参数校验未通过，本次未写入任何配置: keys={}", invalidKeys);
                return Result.error("以下参数非法、超出允许范围或不在白名单内，本次未保存任何改动: " + invalidKeys);
            }

            List<String> failedKeys = new ArrayList<>();
            for (Map.Entry<String, String> entry : params.entrySet()) {
                if (!syncHotConfigService.setSyncParam(entry.getKey().trim(), entry.getValue())) {
                    failedKeys.add(entry.getKey());
                }
            }
            if (!failedKeys.isEmpty()) {
                log.warn("部分同步参数保存失败: keys={}", failedKeys);
                return Result.error("以下同步参数保存失败: " + failedKeys);
            }
            return Result.success(syncHotConfigService.getSnapshot());
        } catch (Exception e) {
            log.warn("保存搜图同步/统计动态配置失败", e);
            return Result.error("保存同步参数配置失败，请查看服务端日志");
        }
    }
}
