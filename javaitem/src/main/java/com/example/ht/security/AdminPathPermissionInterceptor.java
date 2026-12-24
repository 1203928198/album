package com.example.ht.security;

import com.example.ht.annotation.AdminRequired;
import com.example.ht.util.AdminPermissionUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 后台接口统一门禁。
 *
 * <p><b>两层职责</b>：</p>
 * <ol>
 *   <li><b>身份层</b>（修复第 1 条「全部 /admin 开头后台接口增加管理员权限校验，普通用户禁止访问」）：
 *       凡是后台路径，或带 {@link AdminRequired} 注解的接口，都必须是"启用的后台管理员"。
 *       路径清单不再写死在这里，而是与 {@link AdminPermissionCatalog} 共用；</li>
 *   <li><b>子权限层</b>（修复第 2 条「后端同步权限校验」）：按接口路径查
 *       {@link AdminPermissionCatalog#codesForPath(String)}，要求当前管理员拥有可接受权限码中的任意一个。
 *       这样"未分配的菜单"即使被直接调用接口也会被拒，而不是只在前端隐藏入口。</li>
 * </ol>
 *
 * <p><b>注册范围</b>：注册在 {@code /**} 上但内部快速短路（非后台路径且无注解时立即放行），
 * 这样 {@code @AdminRequired} 不再是"只具有说明意义的装饰注解"，
 * 也让 {@code /ocr/transfer-stats}、{@code /marketing-config} 这类没有 /admin 前缀的
 * 后台接口同样受控。</p>
 *
 * @author ht
 * @since 2024-01-01（2026-10-20 重构：路径规则迁到 AdminPermissionCatalog，支持"任一权限码"与注解）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminPathPermissionInterceptor implements HandlerInterceptor {

    /**
     * 无 /admin 前缀但属于后台的路径前缀。
     *
     * <p>历史实现只拦 {@code /admin/**}，于是
     * {@code /ocr/stats}、{@code /ocr/transfer-stats}、{@code /marketing-config}
     * 这些被管理端页面直接调用的接口在 Spring Security 里落到
     * {@code anyRequest().authenticated()}，任何登录用户（含 C 端买家）都能读到后台统计数据。</p>
     */
    private static final List<String> ADMIN_PATH_PREFIXES = Arrays.asList(
            "/admin", "/api/admin",
            "/administrator", "/api/administrator",
            "/move/admin", "/api/move/admin", "/api_move/move/admin",
            "/ocr/stats", "/ocr/transfer-stats",
            "/marketing-config", "/admin/marketing-config"
    );

    private final AdminPermissionUtil permissionUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 预检不带业务语义，放行；不拦会让浏览器端跨域请求直接报错
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String path = normalize(request.getRequestURI(), request.getContextPath());

        // 收款码 H5：登录用户可读 group=12，不走子管理员权限（与 SimpleSecurityConfig 放行一致）
        if ("GET".equalsIgnoreCase(request.getMethod())
                && "/admin/system-config/by-group/12".equals(path)) {
            return true;
        }

        boolean adminPath = isAdminPath(path, request.getMethod());
        boolean annotated = hasAdminRequired(handler);
        if (!adminPath && !annotated) {
            return true;
        }

        // 读取本人菜单权限：任何后台管理员（含零权限子管理员）都必须能拿到，
        // 否则前端无法判断"该显示哪些菜单"。
        if ("/administrator/permissions/current".equals(path)) {
            permissionUtil.checkAdminPermission("读取本人后台权限");
            return true;
        }

        // 短信重置密码：本人改自己的密码属于"每个管理员都要能做"的自助操作，
        // 不能要求 admin:accounts（那是"管理别人"的权限），否则子管理员永远改不了自己的密码。
        // 是否允许改"别人"的密码，由 Controller 里按目标账号再判一次 admin:accounts。
        if (path.startsWith("/administrator/password/")) {
            permissionUtil.checkAdminPermission("重置管理员密码 " + path);
            return true;
        }

        // 在线心跳：任何管理员的会话都要能被统计为"在线"，
        // 不能因为没分配「在线人员统计」菜单就一直不在线；只要求是启用的后台管理员。
        if ("/admin/online-sessions/heartbeat".equals(path)) {
            permissionUtil.checkAdminPermission("在线心跳");
            return true;
        }

        if (!AdminPermissionCatalog.hasExplicitRule(path)) {
            // 不是报错，只是提醒：新加的后台接口没登记规则时会落到"系统设置簇"兜底，
            // 权限粒度会变粗，发现这行日志就该去 AdminPermissionCatalog 补一条 rule。
            log.warn("后台接口未在 AdminPermissionCatalog 登记权限规则，按系统设置簇兜底: {}", path);
        }
        List<String> codes = AdminPermissionCatalog.codesForPath(path);
        permissionUtil.checkAnyAdminPermission("访问后台接口 " + path, codes);
        return true;
    }

    /** 控制器方法/类上是否标了 {@link AdminRequired}。 */
    private boolean hasAdminRequired(Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return false;
        }
        HandlerMethod method = (HandlerMethod) handler;
        return method.getMethodAnnotation(AdminRequired.class) != null
                || method.getBeanType().isAnnotationPresent(AdminRequired.class);
    }

    private static boolean isAdminPath(String path, String method) {
        // /marketing-config 是"C 端与管理端共用"的接口：
        // GET /marketing-config/{type} 给 H5 读分享/下载/关注配置（匿名也在用），
        // 只有读取历史与所有写操作属于后台。
        if (path.equals("/marketing-config") || path.startsWith("/marketing-config/")) {
            if (!"GET".equalsIgnoreCase(method)) {
                return true;
            }
            return path.startsWith("/marketing-config/history");
        }
        for (String prefix : ADMIN_PATH_PREFIXES) {
            if (prefix.equals("/marketing-config")) {
                continue;
            }
            if (path.equals(prefix) || path.startsWith(prefix + "/")) {
                return true;
            }
        }
        return false;
    }

    /**
     * 规范化路径：去掉 context-path（本服务是 {@code /api}）以及请求里可能重复出现的 {@code /api} 前缀，
     * 保证 {@code /api/admin/x}、{@code /admin/x} 在规则表里是同一个 key。
     */
    private static String normalize(String uri, String contextPath) {
        String path = uri == null ? "" : uri;
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        while (path.startsWith("/api/")) {
            path = path.substring(4);
        }
        return path.isEmpty() ? "/" : path;
    }

    /**
     * 兼容旧调用点：返回某路径的"首个"可接受权限码（新代码请直接用
     * {@link AdminPermissionCatalog#codesForPath(String)}）。
     */
    static String permissionFor(String path) {
        List<String> codes = AdminPermissionCatalog.codesForPath(path);
        List<String> filtered = new ArrayList<>(codes);
        filtered.remove(AdminPermissionCatalog.ANY_GRANTED);
        return filtered.isEmpty() ? null : filtered.get(0);
    }
}
