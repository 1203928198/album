package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.security.AdminOnlineSessionService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.util.AdminPermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/online-sessions")
@RequiredArgsConstructor
public class AdminOnlineSessionController {
    private final AdminOnlineSessionService onlineSessionService;
    private final AdminPermissionUtil permissionUtil;

    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        permissionUtil.checkAdminPermission("查看在线人员", PermissionService.PERM_ADMIN_ONLINE);
        return Result.success(onlineSessionService.listOnlineSessions());
    }

    /**
     * 在线心跳（管理端每 60 秒调一次，见 admin-panel layout）。
     *
     * <p>用 GET 而不是 POST：写方法会被 AdminOperationCodeInterceptor 要求输入操作码，
     * 每分钟弹一次操作码框显然不可接受；本接口也不产生业务写操作，只更新 last_seen_time。</p>
     *
     * <p>权限上只要求"是启用的后台管理员"：任何子管理员都应该能被统计为在线，
     * 不能因为没分配「在线人员统计」菜单就永远不在线（拦截器已对该路径特判）。</p>
     */
    @GetMapping("/heartbeat")
    public Result<Boolean> heartbeat(@RequestHeader(value = "Authorization", required = false) String authorization) {
        permissionUtil.checkAdminPermission("在线心跳");
        String token = null;
        if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            token = authorization.substring(7).trim();
        }
        return Result.success(onlineSessionService.heartbeat(token));
    }

    @PostMapping("/{sessionId}/kick")
    public Result<Boolean> kick(@PathVariable Long sessionId,
                                @RequestHeader(value = "Authorization", required = false) String authorization) {
        permissionUtil.checkAdminPermission("强制在线人员下线", PermissionService.PERM_ADMIN_ONLINE);
        Long operatorId = SecurityUserUtil.currentUserIdOrNull();
        if (operatorId == null) return Result.error(401, "管理员登录状态已失效");
        String token = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                ? authorization.substring(7).trim() : null;
        boolean success = onlineSessionService.kick(sessionId, operatorId, token);
        return success ? Result.success(true) : Result.error(404, "在线会话不存在或已下线");
    }

    /**
     * 把当前所有在线会话一起踢下线（列表页顶部按钮）。
     *
     * <p>只踢"在线"的会话，操作者自己的当前会话保留。</p>
     */
    @PostMapping("/kick-all-online")
    public Result<Integer> kickAllOnline(@RequestHeader(value = "Authorization", required = false) String authorization) {
        permissionUtil.checkAdminPermission("强制全部在线会话下线", PermissionService.PERM_ADMIN_ONLINE);
        String currentToken = null;
        if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            currentToken = authorization.substring(7).trim();
        }
        int revoked = onlineSessionService.kickAllOnlineSessions(currentToken);
        return revoked > 0
                ? Result.success(revoked)
                : Result.error(400, "没有其它在线会话可下线");
    }

    /**
     * 把某个账号的全部在线会话一起踢下线（聚合视图的"全部踢下线"）。
     *
     * <p>踢自己账号时会保留当前这次操作的会话，避免点完自己也被踢回登录页。</p>
     */
    @PostMapping("/{adminId}/kick-all")
    public Result<Integer> kickAll(@PathVariable Integer adminId,
                                   @RequestHeader(value = "Authorization", required = false) String authorization) {
        permissionUtil.checkAdminPermission("强制账号全部会话下线", PermissionService.PERM_ADMIN_ONLINE);
        Long operatorId = SecurityUserUtil.currentUserIdOrNull();
        if (operatorId == null) return Result.error(401, "管理员登录状态已失效");
        String currentToken = null;
        if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            currentToken = authorization.substring(7).trim();
        }
        int revoked = onlineSessionService.kickAllSessionsForAdmin(adminId, currentToken);
        return revoked > 0
                ? Result.success(revoked)
                : Result.error(400, "没有可下线的会话（可能只剩你当前这个会话）");
    }
}
