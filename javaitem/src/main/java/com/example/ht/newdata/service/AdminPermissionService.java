package com.example.ht.newdata.service;

import com.example.ht.newdata.dto.AdminPermissionInfoVO;
import com.example.ht.newdata.dto.AdminPermissionItemVO;

import java.util.Collection;
import java.util.List;

/**
 * 后台管理员（子管理员）权限分配服务
 *
 * <p><b>持久化</b>：权限分配关系存放于数据库表 {@code admin_permission}
 * （建表脚本 {@code src/main/resources/db/migration/V20260919__create_admin_permission.sql}，
 * 一行 = 某管理员被授予的一个权限编码，唯一键 {@code uk_admin_code(admin_id, permission_code)}）。
 * 此前该服务用 JVM 内存 Map 保存，后端重启即丢失，现改为数据库读写，重启不再丢配置。</p>
 *
 * <p><b>兼容语义（务必保持）</b>：超管（user_name ∈ admin/root/administrator）恒全通；
 * <b>从未被显式配置过权限的管理员等同具备全部权限</b>（兼容改动前"只校验是启用管理员"的旧行为，
 * 避免锁死历史后台账号）；只有被显式保存过一次权限的管理员才按配置精确限制。</p>
 *
 * @author ht
 */
public interface AdminPermissionService {

    /**
     * 保留权限编码：仅用于在 admin_permission 中表达
     * "该管理员已被显式配置、但不授予任何权限"这一状态。
     *
     * <p>必要性：表按"一行一个权限码"存储，"无行"已经是"从未配置（＝默认全通）"的含义，
     * 无法再用"空集合"表达"显式配置成空"。若不加区分，管理端把勾选全部取消后保存，
     * 语义会反转成"恢复全部权限"。该编码不会出现在
     * {@link #listAssignablePermissions()} 里，也不会由 {@link #getAdminPermission(Integer)}
     * 返回，外部无法传入（传入即报"未知权限编码"）。</p>
     */
    String NO_PERMISSION_SENTINEL = "__none__";

    /**
     * 获取后台管理员可分配的权限清单（与代码中 checkAdminPermission 使用的权限常量保持一致）。
     */
    List<AdminPermissionItemVO> listAssignablePermissions();

    /**
     * 查询某个管理员当前的权限配置。
     *
     * @param adminId admin_user.id
     * @return 权限配置视图；管理员不存在时返回 null
     */
    AdminPermissionInfoVO getAdminPermission(Integer adminId);

    /**
     * 更新（覆盖）某个子管理员的权限集合。
     *
     * <p>仅允许配置非超管子管理员；权限编码必须是 {@link #listAssignablePermissions()} 中存在的编码。
     * 传入空集合表示该子管理员无任何细分权限。</p>
     *
     * @param adminId 目标管理员ID
     * @param permissionCodes 权限编码集合（可为空）
     * @return true 表示更新成功；false 表示目标管理员不存在或为目标不允许
     */
    boolean assignPermissions(Integer adminId, Collection<String> permissionCodes);

    /**
     * 清除某个子管理员已配置的权限记录，恢复为“未显式配置”的默认行为（等同全部权限，旧接口兼容）。
     *
     * @param adminId 目标管理员ID
     * @return true 表示清除成功；false 表示目标管理员不存在或为目标不允许
     */
    boolean resetPermissions(Integer adminId);

    /**
     * 删除管理员时清理其权限行（不做超管判断，也不改语义，只删行）。
     *
     * <p>为什么需要：删除管理员原本只删 admin_user，admin_permission 里的行留在库中变成
     * "孤儿权限"（开发库就有一条：admin_id=13 有 3 行，但 admin_user 里已经没有 13 号账号）。
     * 这些行永远不会被用到，却会让权限审计/迁移脚本误以为"还有这么个管理员"。</p>
     *
     * @param adminId 被删除的管理员ID
     */
    void removePermissions(Integer adminId);

    /**
     * 判断某个管理员是否具备指定权限（权限校验入口，供 AdminPermissionUtil 等调用）。
     *
     * <ul>
     *   <li>超级管理员恒具备全部权限；</li>
     *   <li>账号不存在或已禁用（status != 0，与 PermissionService.isAdministratorLoginEnabled 口径一致）返回 false；</li>
     *   <li>未显式配置过权限（历史/旧默认）视为具备全部权限，保证旧接口默认兼容；</li>
     *   <li>已显式配置的，按配置集合判断。</li>
     * </ul>
     *
     * @param adminId 管理员ID（可为 null）
     * @param permission 权限编码（如 user:manage）
     */
    boolean hasPermission(Long adminId, String permission);

    /**
     * 该管理员是否"至少拥有一项权限"。
     *
     * <p>用于归属不到具体菜单的公共后台接口（如各页面共用的文件上传）：既不能让
     * "已被显式取消全部权限"的子管理员继续使用，也不该因为菜单被细分而把上传功能
     * 一并锁死给所有人。语义：超管/未配置过的旧账号 = true；已配置为空 = false。</p>
     *
     * @param adminId 管理员ID（可为 null）
     */
    boolean hasAnyAssignedPermission(Long adminId);

    /**
     * 判断是否超级管理员（admin_user.user_name ∈ admin/root/administrator）。
     */
    boolean isSuperAdmin(Integer adminId);

    /**
     * 判断某管理员是否已显式配置过权限集合。
     */
    boolean isConfigured(Integer adminId);
}
