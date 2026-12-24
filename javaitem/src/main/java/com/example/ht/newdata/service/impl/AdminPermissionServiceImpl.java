package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.dto.AdminPermissionInfoVO;
import com.example.ht.newdata.dto.AdminPermissionItemVO;
import com.example.ht.newdata.entity.AdminPermission;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.mapper.AdminPermissionMapper;
import com.example.ht.newdata.service.AdminPermissionService;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.security.AdminPermissionCatalog;
import com.example.ht.security.PermissionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 子管理员权限分配服务——数据库持久化实现
 *
 * <p><b>历史问题</b>：本类此前用 JVM 内存 {@code ConcurrentHashMap<Integer, Set<String>>} 记录
 * "adminId → 已分配权限编码集合"，全仓既无建表脚本也无实体/Mapper，生产库 ht_db 里权限相关表为 0 张。
 * 后果是后端一重启权限分配全部丢失、界面回显又变回"未配置＝全通"，同时新建子管理员一律回到全权，
 * 等于"子管理员权限分配"始终不生效。</p>
 *
 * <p><b>本实现</b>：读写数据库表 {@code admin_permission}
 * （建表脚本 {@code db/migration/V20260919__create_admin_permission.sql}，
 * 一行 = 授予某管理员一个权限码，唯一键 {@code uk_admin_code(admin_id, permission_code)}）。
 * 对外方法签名与返回结构保持完全不变，Controller 契约无需改动。</p>
 *
 * <p><b>兼容语义（与改动前逐条一致，务必保持）</b>：
 * <ol>
 *   <li>超级管理员（admin_user.user_name ∈ admin/root/administrator，见 {@link PermissionService}）恒具备全部权限，
 *       不受本表影响，也不能被分配/清除权限；</li>
 *   <li><b>从未被显式配置过的管理员（本表中该 admin_id 一行都没有）＝ 等同具备全部权限</b>。
 *       这是兼容历史后台账号的关键取舍：改动前所有 Controller 走一参重载
 *       {@code checkAdminPermission(String)}，只判断"是启用的后台管理员"就放行，
 *       因此历史账号事实上拥有全部权限。若这里改成"无记录＝无权限"，会把现有后台用户（含生产库里
 *       唯一的账号 q63571037）直接锁死在后台外——所以本表默认不写入任何数据，
 *       新增子管理员也继承同一默认。权限只会在管理员被显式保存过一次之后才开始生效。</li>
 *   <li>被显式配置过的管理员：仅具备被分配的权限；其中"显式配置为空集合"
 *       （管理端把勾选全部取消后保存）＝ 无任何细分权限，与"从未配置"是两种不同状态。
 *       表里用保留编码 {@link AdminPermissionService#NO_PERMISSION_SENTINEL}（{@code __none__}）表达前者，
 *       对外查询时被过滤掉，业务代码看不到该编码。</li>
 * </ol>
 * </p>
 *
 * <p><b>写入策略</b>：覆盖式保存＝"先按 admin_id 删除该管理员的全部权限行，再按新集合逐行插入"，
 * 整体包在同一事务里（失败回滚，不会出现"删完没插上"导致管理员掉权限的中间态）；
 * 唯一键 {@code uk_admin_code} 保证重复执行同一份清单不会产生重复行，因此保存是幂等的。</p>
 *
 * @author ht
 */
@Slf4j
@Service
public class AdminPermissionServiceImpl implements AdminPermissionService {

    /**
     * 权限关系表 Mapper（admin_permission）。
     */
    private final AdminPermissionMapper adminPermissionMapper;

    private final AdministratorService administratorService;

    /** 引导管理员（id 最小的 admin_user）缓存，见 {@link #isBootstrapAdmin}。 */
    private volatile Integer bootstrapAdminId;
    private volatile long bootstrapAdminLoadedAt;

    private static final long BOOTSTRAP_ADMIN_CACHE_MS = 60_000L;

    public AdminPermissionServiceImpl(AdminPermissionMapper adminPermissionMapper,
                                      AdministratorService administratorService) {
        this.adminPermissionMapper = adminPermissionMapper;
        this.administratorService = administratorService;
    }

    @Override
    public List<AdminPermissionItemVO> listAssignablePermissions() {
        List<AdminPermissionItemVO> items = new ArrayList<>();
        // 唯一事实来源：AdminPermissionCatalog（每个侧边栏可见菜单一项，分组名与菜单一致）。
        // 改造前这里是手写的 38 条"接口簇"级清单，与侧边栏对不上——系统设置/三方配置下 14 个页面
        // 共用一个 system:settings，搬家 4 个页面共用 move:config，管理员无法只分配某个子菜单。
        for (AdminPermissionCatalog.MenuItem menu : AdminPermissionCatalog.menus()) {
            add(items, menu.getCode(), menu.getName(), menu.getGroup(), menu.getDescription());
        }
        return items;
    }

    private void add(List<AdminPermissionItemVO> items, String code, String name, String group, String description) {
        items.add(new AdminPermissionItemVO(code, name, group, description));
    }

    @Override
    public AdminPermissionInfoVO getAdminPermission(Integer adminId) {
        Administrator admin = administratorService.getById(adminId);
        if (admin == null) {
            return null;
        }
        AdminPermissionInfoVO vo = new AdminPermissionInfoVO();
        vo.setAdminId(admin.getId());
        vo.setUserName(admin.getUserName());
        vo.setRealName(admin.getRealName());
        boolean superAdmin = isSuperAdminName(admin.getUserName()) || isBootstrapAdmin(admin.getId());
        vo.setSuperAdmin(superAdmin);
        // "已配置"以库里是否存在该 admin_id 的权限行为准（只有保留行 __none__ 也算已配置）
        Set<String> rawCodes = loadRawCodes(admin.getId());
        boolean configured = !rawCodes.isEmpty();
        vo.setConfigured(configured && !superAdmin);
        if (superAdmin || !configured) {
            // 超管恒全通；未显式配置过的（历史/新建）管理员同样等同全部权限——兼容旧行为
            vo.setPermissionCodes(allPermissionCodes());
        } else {
            // 对外过滤掉保留编码：__none__ 只表示"已配置但无权限"，勾选列表回显为空
            Set<String> visible = new LinkedHashSet<>();
            for (String code : rawCodes) {
                if (!NO_PERMISSION_SENTINEL.equals(code)) {
                    visible.add(code);
                }
            }
            expandLegacyPermissions(visible);
            vo.setPermissionCodes(new ArrayList<>(visible));
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean assignPermissions(Integer adminId, Collection<String> permissionCodes) {
        Administrator admin = administratorService.getById(adminId);
        if (admin == null) {
            log.warn("分配权限失败：管理员不存在 adminId={}", adminId);
            return false;
        }
        if (isSuperAdminName(admin.getUserName()) || isBootstrapAdmin(admin.getId())) {
            log.warn("分配权限失败：不能修改超级管理员权限 adminId={}", adminId);
            return false;
        }
        // 校验权限编码合法（保留编码不允许由外部传入）
        Set<String> assignable = new HashSet<>(allPermissionCodes());
        assignable.addAll(legacyPermissionCodes());
        Set<String> stored = new LinkedHashSet<>();
        if (!CollectionUtils.isEmpty(permissionCodes)) {
            for (String code : permissionCodes) {
                if (!assignable.contains(code)) {
                    throw new BusinessException(400, "未知权限编码: " + code);
                }
                stored.add(code);
            }
        }
        if (stored.isEmpty()) {
            // 显式配置为空集合 = 该管理员无任何细分权限，用保留编码落库，
            // 以便与"从未配置（默认全通）"区分开，避免把"取消全部勾选后保存"误当成"恢复默认全通"。
            stored.add(NO_PERMISSION_SENTINEL);
        }
        // 先删后插（覆盖式保存），整体在事务内，失败回滚；唯一键保证幂等
        deleteByAdminId(admin.getId());
        for (String code : stored) {
            AdminPermission row = new AdminPermission();
            row.setAdminId(admin.getId());
            row.setPermissionCode(code);
            adminPermissionMapper.insert(row);
        }
        log.info("子管理员权限已更新（持久化到 admin_permission）: adminId={}, userName={}, codes={}",
                adminId, admin.getUserName(), stored);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resetPermissions(Integer adminId) {
        Administrator admin = administratorService.getById(adminId);
        if (admin == null) {
            log.warn("清除权限失败：管理员不存在 adminId={}", adminId);
            return false;
        }
        if (isSuperAdminName(admin.getUserName()) || isBootstrapAdmin(admin.getId())) {
            log.warn("清除权限失败：不能修改超级管理员 adminId={}", adminId);
            return false;
        }
        deleteByAdminId(admin.getId());
        log.info("子管理员权限记录已清除（恢复默认全权限）: adminId={}, userName={}", adminId, admin.getUserName());
        return true;
    }

    @Override
    public boolean hasPermission(Long adminId, String permission) {
        if (adminId == null || permission == null || permission.isEmpty()) {
            return false;
        }
        // 保留编码只用于内部表达"已配置但无权限"，绝不能被当成一个可校验通过的权限
        if (NO_PERMISSION_SENTINEL.equals(permission)) {
            return false;
        }
        Administrator admin = administratorService.getById(adminId);
        if (admin == null) {
            return false;
        }
        // 与 PermissionService.isAdministratorLoginEnabled 口径一致：status == 0 视为启用
        if (!Integer.valueOf(0).equals(admin.getStatus())) {
            return false;
        }
        if (isSuperAdminName(admin.getUserName()) || isBootstrapAdmin(admin.getId())) {
            return true;
        }
        Set<String> stored = loadRawCodes(admin.getId());
        if (stored.isEmpty()) {
            // 历史/旧默认：从未显式配置 => 全部权限通过（保持改动前行为，避免锁死历史后台账号）
            return true;
        }
        // 已显式配置：只放行被授予的编码；若仅存在 __none__ 保留行，则此处必然为 false（无任何权限）
        return stored.contains(permission) || hasLegacyParentPermission(stored, permission);
    }

    @Override
    public boolean hasAnyAssignedPermission(Long adminId) {
        if (adminId == null) {
            return false;
        }
        Administrator admin = administratorService.getById(adminId);
        if (admin == null || !Integer.valueOf(0).equals(admin.getStatus())) {
            return false;
        }
        if (isSuperAdminName(admin.getUserName()) || isBootstrapAdmin(admin.getId())) {
            return true;
        }
        Set<String> stored = loadRawCodes(admin.getId());
        if (stored.isEmpty()) {
            // 未显式配置 = 等同全部权限（旧账号兼容）
            return true;
        }
        for (String code : stored) {
            if (!NO_PERMISSION_SENTINEL.equals(code)) {
                return true;
            }
        }
        return false;
    }

    /** Existing assignments made before fine-grained permissions keep their former scope. */
    private boolean hasLegacyParentPermission(Set<String> stored, String permission) {
        if (permission == null) {
            return false;
        }
        // ===== 2026-10-20 菜单级权限细分后的兼容映射 =====
        // 改造前「订单投诉」挂在 order:refund、「评价管理」挂在 product:catalog、
        // 「三方配置」下 14 个页面挂在 system:settings、「搬家」4 个页面挂在 move:config。
        // 已经按旧码分配过的管理员，细分后必须继续能进这些页面，否则一上线就等于被收回权限。
        //
        // ⚠ 这里每个分支都必须写成「命中就 return true」，**不能直接 return 表达式结果**：
        // 早退会把后面的通用分支（order:* → order:manage、product:* → product:manage）跳过去。
        // 开发库 admin_id=13 的真实数据 {user:manage, order:manage, system:config} 就是这种老账号，
        // 写成直接 return 的话，它的「订单投诉/评价管理」会因为 order:refund / product:catalog
        // 都不在其集合里而被判无权——明明它有 order:manage 却进不去订单菜单。
        if (permission.startsWith("config:")) {
            // 老账号可能持有 system:settings（细分前的"系统与三方配置"），
            // 也可能只持有更早的 system:config（八码时代），两者都应继续看到三方配置。
            if (stored.contains(PermissionService.PERM_SYSTEM_SETTINGS)
                    || stored.contains(PermissionService.PERM_SYSTEM_CONFIG)) {
                return true;
            }
        }
        if (permission.startsWith("move:")
                && !PermissionService.PERM_MOVE_CONFIG.equals(permission)
                && stored.contains(PermissionService.PERM_MOVE_CONFIG)) {
            return true;
        }
        if (PermissionService.PERM_ORDER_REVIEW.equals(permission)
                && stored.contains(PermissionService.PERM_PRODUCT_CATALOG)) {
            return true;
        }
        if (PermissionService.PERM_ORDER_COMPLAINT.equals(permission)
                && stored.contains(PermissionService.PERM_ORDER_REFUND)) {
            return true;
        }

        if (permission.startsWith("dashboard:")) return stored.contains(PermissionService.PERM_STATISTICS_VIEW);
        if (permission.startsWith("user:") || permission.startsWith("merchant:") || permission.startsWith("agent:")) {
            return stored.contains(PermissionService.PERM_USER_MANAGE);
        }
        if (permission.startsWith("product:") || permission.startsWith("image-search:")
                || permission.startsWith("sync:") || permission.startsWith("move:")
                || permission.startsWith("es:") || permission.startsWith("ocr:")) {
            return stored.contains(PermissionService.PERM_PRODUCT_MANAGE);
        }
        if (permission.startsWith("order:")) return stored.contains(PermissionService.PERM_ORDER_MANAGE);
        if (permission.startsWith("finance:")) return stored.contains(PermissionService.PERM_PAYMENT_MANAGE);
        if (permission.startsWith("admin:")) return stored.contains(PermissionService.PERM_ADMIN_MANAGE);
        if (permission.startsWith("notice:") || permission.startsWith("message:")
                || permission.startsWith("system:") || permission.startsWith("third-party:")) {
            return stored.contains(PermissionService.PERM_SYSTEM_CONFIG);
        }
        return false;
    }

    /** Expand old broad codes for menu rendering while retaining the stored legacy rows. */
    private void expandLegacyPermissions(Set<String> codes) {
        List<String> assignable = allPermissionCodes();
        for (String candidate : assignable) {
            if (hasLegacyParentPermission(codes, candidate)) {
                codes.add(candidate);
            }
        }
    }

    @Override
    public boolean isSuperAdmin(Integer adminId) {
        if (adminId == null) {
            return false;
        }
        Administrator admin = administratorService.getById(adminId);
        if (admin == null) {
            return false;
        }
        return isSuperAdminName(admin.getUserName()) || isBootstrapAdmin(admin.getId());
    }

    /**
     * 是否为"引导管理员"（admin_user 中 id 最小的那个账号）。
     *
     * <p><b>为什么必须留这个兜底</b>：超管判定原本只认固定账号名（admin/root/administrator），
     * 而生产库 admin_user 里唯一的账号是 {@code q63571037}，既不在默认名单里，
     * 部署时也没配 {@code ADMIN_SUPER_USERNAMES} 环境变量。结果是
     * {@code PUT /administrator/permissions}（保存子管理员权限）被
     * {@code requireSuperAdmin} 挡成 403——"权限分配"这个功能在真实环境下根本存不进去，
     * 也就谈不上"分配完成登录才展示对应菜单"。</p>
     *
     * <p>id 最小的管理员是随系统初始化创建的第一个账号，等价于"系统所有者"，
     * 因此把它一并视为超管：无需改配置、无需改数据，任何环境都能立刻把权限分配用起来。
     * 这里做 60 秒缓存，避免每次权限校验都查一次库。</p>
     */
    private boolean isBootstrapAdmin(Integer adminId) {
        if (adminId == null) {
            return false;
        }
        Integer bootstrapId = resolveBootstrapAdminId();
        return bootstrapId != null && bootstrapId.equals(adminId);
    }

    private Integer resolveBootstrapAdminId() {
        long now = System.currentTimeMillis();
        Integer cached = bootstrapAdminId;
        if (cached != null && now - bootstrapAdminLoadedAt < BOOTSTRAP_ADMIN_CACHE_MS) {
            return cached;
        }
        try {
            LambdaQueryWrapper<Administrator> wrapper = new LambdaQueryWrapper<>();
            wrapper.select(Administrator::getId)
                    .orderByAsc(Administrator::getId)
                    .last("LIMIT 1");
            List<Administrator> list = administratorService.list(wrapper);
            Integer id = (list == null || list.isEmpty()) ? null : list.get(0).getId();
            bootstrapAdminId = id;
            bootstrapAdminLoadedAt = now;
            return id;
        } catch (Exception e) {
            log.warn("解析引导管理员（id 最小的 admin_user）失败，本次按无引导管理员处理", e);
            return null;
        }
    }

    @Override
    public boolean isConfigured(Integer adminId) {
        if (adminId == null) {
            return false;
        }
        return !loadRawCodes(adminId).isEmpty();
    }

    @Override
    public void removePermissions(Integer adminId) {
        if (adminId == null) {
            return;
        }
        try {
            deleteByAdminId(adminId);
            log.info("已清理被删除管理员的权限行: adminId={}", adminId);
        } catch (Exception e) {
            // 管理员已经删掉了，权限行清理失败不应让删除接口整体失败（否则前端看到"删除失败"但账号已经没了）
            log.warn("清理被删除管理员的权限行失败: adminId={}", adminId, e);
        }
    }

    /**
     * 读取某管理员在 admin_permission 中持久化的全部权限编码（<b>包含</b>保留编码
     * {@link AdminPermissionService#NO_PERMISSION_SENTINEL}）。
     *
     * <p>之所以返回原始集合而不是"过滤后的业务编码集合"，是因为"是否已显式配置"
     * 必须与"配置了哪些编码"区分开：<br>
     *   * 返回空集合 ⇒ 该管理员从未被配置过 ⇒ 按旧语义等同全部权限；<br>
     *   * 返回仅含 __none__ 的集合 ⇒ 已配置但不授予任何权限 ⇒ 校验时全部拒绝。<br>
     * 若在此处就把 __none__ 过滤掉，上面第二种情况会退化成"未配置＝全通"，
     * 从而把"取消全部勾选后保存"错误地放成全部权限（权限反转）。</p>
     */
    private Set<String> loadRawCodes(Integer adminId) {
        if (adminId == null) {
            return Collections.emptySet();
        }
        List<String> codes = adminPermissionMapper.selectCodesByAdminId(adminId);
        if (CollectionUtils.isEmpty(codes)) {
            return Collections.emptySet();
        }
        Set<String> result = new HashSet<>();
        for (String code : codes) {
            if (code != null) {
                result.add(code);
            }
        }
        return result;
    }

    /**
     * 删除某管理员的全部权限行（覆盖式保存与"恢复默认"共用）。
     */
    private void deleteByAdminId(Integer adminId) {
        LambdaQueryWrapper<AdminPermission> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminPermission::getAdminId, adminId);
        adminPermissionMapper.delete(wrapper);
    }

    private boolean isSuperAdminName(String userName) {
        return userName != null && PermissionService.isSuperAdminUserName(userName);
    }

    private List<String> allPermissionCodes() {
        return listAssignablePermissions().stream()
                .map(AdminPermissionItemVO::getCode)
                .collect(Collectors.toList());
    }

    private Set<String> legacyPermissionCodes() {
        return new HashSet<>(Arrays.asList(
                PermissionService.PERM_USER_MANAGE,
                PermissionService.PERM_PRODUCT_MANAGE,
                PermissionService.PERM_ORDER_MANAGE,
                PermissionService.PERM_PAYMENT_MANAGE,
                PermissionService.PERM_SYSTEM_CONFIG,
                PermissionService.PERM_STATISTICS_VIEW,
                PermissionService.PERM_ADMIN_MANAGE));
    }
}
