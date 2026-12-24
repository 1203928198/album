package com.example.ht.util;

import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.service.AdminPermissionService;
import com.example.ht.security.AdminPermissionCatalog;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 管理员权限验证工具类
 *
 * <p><b>现状与子权限关系</b>：方法 {@link #checkAdminPermission(String)} 只判断“当前登录者是启用的后台管理员
 * （isAdmin）即放行”，传入的操作名仅用于日志，不参与权限位判断。因此历史上所有 admin_user 管理员（包括子管理员）
 * 都拥有全部后台能力，这正是“子管理员权限分配”修复要解决的问题。</p>
 *
 * <p><b>子权限生效的最小改造点</b>：调用带权限编码的重载
 * {@link #checkAdminPermission(String, String)}——先沿用 isAdmin 校验（超管恒通过、旧账号未配置时默认全通过，保证旧接口兼容），
 * 再按 AdminPermissionService 中该管理员已分配的权限集合判断。权限分配数据当前为内存最小实现，见 AdminPermissionService。</p>
 *
 * @author ht
 * @since 2024-01-01
 */
@Component
@Slf4j
public class AdminPermissionUtil {

    @Autowired
    private PermissionService permissionService;

    @Autowired
    private AdminPermissionService adminPermissionService;

    /**
     * 验证管理员权限（旧接口，语义不变：仅校验是启用的后台管理员即放行）。
     */
    public void checkAdminPermission(String operation) {
        checkAdminPermission(operation, null);
    }

    /**
     * 验证管理员权限 + 子权限位。
     *
     * <p>执行顺序：先执行与旧方法一致的管理员校验（登录 + 启用管理员）；
     * 若传入权限编码为空则到此为止（兼容仅需要管理员身份的旧调用）；
     * 否则再按子管理员已分配权限集合校验。超级管理员与“未显式配置权限”的管理员恒通过（旧接口默认兼容）。</p>
     *
     * @param operation 操作描述（用于日志）
     * @param permissionCode 权限编码（与 AdminPermissionService 可分配清单一致，可为空）
     */
    public void checkAdminPermission(String operation, String permissionCode) {
        log.debug("执行管理员权限验证: operation={}, permissionCode={}", operation, permissionCode);

        // 获取当前用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            throw new BusinessException(401, "用户未登录");
        }

        // 使用权限服务验证管理员权限（登录 + 启用状态 + 后台管理员角色）
        try {
            permissionService.requireAdmin(userId);
        } catch (SecurityException e) {
            log.warn("管理员权限验证失败: userId={}, operation={}, error={}", userId, operation, e.getMessage());
            throw new BusinessException(403, "权限不足，需要管理员权限");
        }

        if (!StringUtils.hasText(permissionCode)) {
            return;
        }
        if (!adminPermissionService.hasPermission(userId, permissionCode)) {
            log.warn("子管理员权限校验失败: userId={}, operation={}, permissionCode={}",
                    userId, operation, permissionCode);
            throw new BusinessException(403, "权限不足，缺少权限: " + permissionCode);
        }
    }

    /**
     * 验证管理员权限 + "任一权限满足即可"的子权限校验。
     *
     * <p>用于一个接口被多个菜单共用的场景：例如 {@code /admin/system-config} 同时服务
     * 「系统设置」与「三方配置」下 14 个页面（配置 key 在请求体里，拦截器无法区分），
     * 只能按"拥有其中任意一项菜单权限"放行。权限码列表中若含
     * {@link AdminPermissionCatalog#ANY_GRANTED}，表示"该管理员被授予了任意一项权限即可"。</p>
     *
     * @param operation 操作描述（用于日志）
     * @param permissionCodes 权限编码候选（任一满足即通过；为空表示只校验管理员身份）
     */
    public void checkAnyAdminPermission(String operation, java.util.Collection<String> permissionCodes) {
        log.debug("执行管理员权限验证(任一): operation={}, codes={}", operation, permissionCodes);

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            throw new BusinessException(401, "用户未登录");
        }
        try {
            permissionService.requireAdmin(userId);
        } catch (SecurityException e) {
            log.warn("管理员权限验证失败: userId={}, operation={}, error={}", userId, operation, e.getMessage());
            throw new BusinessException(403, "权限不足，需要管理员权限");
        }

        if (permissionCodes == null || permissionCodes.isEmpty()) {
            return;
        }
        for (String code : permissionCodes) {
            if (AdminPermissionCatalog.ANY_GRANTED.equals(code)) {
                if (adminPermissionService.hasAnyAssignedPermission(userId)) {
                    return;
                }
                continue;
            }
            if (adminPermissionService.hasPermission(userId, code)) {
                return;
            }
        }
        log.warn("子管理员权限校验失败(任一不满足): userId={}, operation={}, codes={}", userId, operation, permissionCodes);
        throw new BusinessException(403, "权限不足，缺少权限: " + permissionCodes);
    }

    /**
     * 检查指定权限（用户侧老接口，语义保留不变）。
     */
    public void checkPermission(String permission) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            throw new BusinessException(401, "用户未登录");
        }

        try {
            permissionService.requirePermission(userId, permission);
        } catch (SecurityException e) {
            throw new BusinessException(403, "权限不足: " + permission);
        }
    }
}
