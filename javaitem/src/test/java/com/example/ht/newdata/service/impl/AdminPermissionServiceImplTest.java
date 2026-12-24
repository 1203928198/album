package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.dto.AdminPermissionInfoVO;
import com.example.ht.newdata.entity.AdminPermission;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.mapper.AdminPermissionMapper;
import com.example.ht.newdata.service.AdminPermissionService;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.security.PermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * AdminPermissionServiceImpl 兼容语义单测（不需要数据库/Spring 上下文）。
 *
 * <p>用内存 List 充当 admin_permission 表，把 AdminPermissionMapper 的
 * selectCodesByAdminId / insert / delete 三个动作接到这个 List 上，
 * 从而真实验证"写进去 → 读出来 → 校验"的闭环。重点锁住三条语义：</p>
 * <ol>
 *   <li>未显式配置过权限的管理员 ⇒ 等同全部权限（兼容历史账号，不能锁死人）；</li>
 *   <li>显式配置为空集合（管理端取消全部勾选后保存）⇒ 无任何细分权限（不能反转成"全通"）；</li>
 *   <li>超管 / 已禁用账号 / 未知权限编码 的既有行为不变。</li>
 * </ol>
 */
class AdminPermissionServiceImplTest {

    /** 充当 admin_permission 表的内存存储。 */
    private final List<AdminPermission> store = new ArrayList<>();

    private AdminPermissionMapper permissionMapper;
    private AdministratorService administratorService;
    private AdminPermissionServiceImpl service;

    @BeforeEach
    void setUp() {
        store.clear();
        // 脱离 Spring 运行，需要手工注册实体元数据，LambdaQueryWrapper 才能把 getAdminId 解析成 admin_id
        TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new MybatisConfiguration(), ""),
                AdminPermission.class);

        permissionMapper = mock(AdminPermissionMapper.class);
        administratorService = mock(AdministratorService.class);

        when(permissionMapper.selectCodesByAdminId(anyInt())).thenAnswer(invocation -> {
            Integer adminId = invocation.getArgument(0);
            return store.stream()
                    .filter(row -> adminId.equals(row.getAdminId()))
                    .map(AdminPermission::getPermissionCode)
                    .collect(Collectors.toList());
        });
        when(permissionMapper.insert(any(AdminPermission.class))).thenAnswer(invocation -> {
            store.add(invocation.getArgument(0));
            return 1;
        });
        when(permissionMapper.delete(any())).thenAnswer(invocation -> {
            LambdaQueryWrapper<AdminPermission> wrapper = invocation.getArgument(0);
            // MyBatis-Plus 的 eq 值是懒渲染的：先取一次 SQL 片段，paramNameValuePairs 才会被填充
            wrapper.getSqlSegment();
            Integer adminId = (Integer) wrapper.getParamNameValuePairs().values().iterator().next();
            int before = store.size();
            store.removeIf(row -> adminId.equals(row.getAdminId()));
            return before - store.size();
        });

        service = new AdminPermissionServiceImpl(permissionMapper, administratorService);
    }

    /** 某个管理员在"表"里的行数（等价 SELECT COUNT(*) FROM admin_permission WHERE admin_id = ?）。 */
    private long rowsOf(int adminId) {
        return store.stream().filter(row -> Integer.valueOf(adminId).equals(row.getAdminId())).count();
    }

    private Administrator admin(int id, String userName, int status) {
        Administrator administrator = new Administrator();
        administrator.setId(id);
        administrator.setUserName(userName);
        administrator.setStatus(status);
        return administrator;
    }

    /**
     * 注册管理员账号。注意要同时桩住 Integer 与 Long 两种入参：
     * hasPermission(adminId) 传的是 Long（来自登录态），
     * getAdminPermission / assignPermissions / isSuperAdmin 传的是 Integer，
     * 而 Mockito 的 equals 匹配区分 Long(1) 与 Integer(1)。
     */
    private Administrator stubAdmin(int id, String userName, int status) {
        Administrator administrator = admin(id, userName, status);
        when(administratorService.getById(id)).thenReturn(administrator);
        when(administratorService.getById((long) id)).thenReturn(administrator);
        return administrator;
    }

    @Test
    void 未显式配置的管理员等同全部权限_不会锁死历史账号() {
        stubAdmin(1, "q63571037", 0);

        // 生产库当前唯一的后台账号：admin_permission 无任何行
        assertTrue(store.isEmpty());
        for (String code : Arrays.asList(
                PermissionService.PERM_USER_MANAGE,
                PermissionService.PERM_PRODUCT_MANAGE,
                PermissionService.PERM_ORDER_MANAGE,
                PermissionService.PERM_PAYMENT_MANAGE,
                PermissionService.PERM_SYSTEM_CONFIG,
                PermissionService.PERM_DATA_EXPORT,
                PermissionService.PERM_STATISTICS_VIEW,
                PermissionService.PERM_ADMIN_MANAGE)) {
            assertTrue(service.hasPermission(1L, code), "未配置的管理员应放行 " + code);
        }

        AdminPermissionInfoVO vo = service.getAdminPermission(1);
        assertNotNull(vo);
        assertFalse(vo.getConfigured(), "未配置过应返回 configured=false");
        assertEquals(8, vo.getPermissionCodes().size(), "未配置时应回显全部可分配权限");
        assertFalse(service.isConfigured(1));
    }

    @Test
    void 显式配置为空集合等于无任何权限_不能反转成全通() {
        stubAdmin(2, "sub01", 0);

        // 管理端把勾选全部取消后保存
        assertTrue(service.assignPermissions(2, Collections.<String>emptyList()));

        assertEquals(1, rowsOf(2), "应写入一行保留编码，用于区分'未配置'");
        assertEquals(AdminPermissionService.NO_PERMISSION_SENTINEL, store.get(0).getPermissionCode());

        assertFalse(service.hasPermission(2L, PermissionService.PERM_USER_MANAGE));
        assertFalse(service.hasPermission(2L, PermissionService.PERM_ADMIN_MANAGE));
        assertFalse(service.hasPermission(2L, AdminPermissionService.NO_PERMISSION_SENTINEL),
                "保留编码本身不能作为可放行权限");

        AdminPermissionInfoVO vo = service.getAdminPermission(2);
        assertTrue(vo.getConfigured(), "有保留行也算已配置");
        assertTrue(vo.getPermissionCodes().isEmpty(), "保留编码不能出现在回显里");
    }

    @Test
    void 被配置过的管理员只放行被勾选的权限() {
        stubAdmin(3, "sub02", 0);

        assertTrue(service.assignPermissions(3, Arrays.asList(PermissionService.PERM_PRODUCT_MANAGE)));

        assertTrue(service.hasPermission(3L, PermissionService.PERM_PRODUCT_MANAGE));
        assertFalse(service.hasPermission(3L, PermissionService.PERM_USER_MANAGE));
        assertTrue(service.isConfigured(3));

        // 覆盖式保存：先删后插，不会留下上一次的授权
        assertTrue(service.assignPermissions(3, Arrays.asList(PermissionService.PERM_ORDER_MANAGE)));
        assertEquals(1, rowsOf(3));
        assertFalse(service.hasPermission(3L, PermissionService.PERM_PRODUCT_MANAGE));
        assertTrue(service.hasPermission(3L, PermissionService.PERM_ORDER_MANAGE));
    }

    @Test
    void 恢复默认后重新回到未配置全通() {
        stubAdmin(4, "sub03", 0);

        assertTrue(service.assignPermissions(4, Arrays.asList(PermissionService.PERM_USER_MANAGE)));
        assertFalse(service.hasPermission(4L, PermissionService.PERM_ORDER_MANAGE));

        assertTrue(service.resetPermissions(4));
        assertEquals(0, rowsOf(4), "恢复默认应删除该管理员的全部权限行");
        assertTrue(service.hasPermission(4L, PermissionService.PERM_ORDER_MANAGE));
        assertFalse(service.isConfigured(4));
    }

    @Test
    void 超级管理员恒全通且不可被配置() {
        stubAdmin(5, "admin", 0);

        assertTrue(service.hasPermission(5L, PermissionService.PERM_PAYMENT_MANAGE));
        assertTrue(service.isSuperAdmin(5));
        assertFalse(service.assignPermissions(5, Arrays.asList(PermissionService.PERM_USER_MANAGE)));
        assertFalse(service.resetPermissions(5));
        assertEquals(0, rowsOf(5), "超管不应产生任何权限行");

        AdminPermissionInfoVO vo = service.getAdminPermission(5);
        assertTrue(vo.getSuperAdmin());
        assertFalse(vo.getConfigured());
        assertEquals(8, vo.getPermissionCodes().size());
    }

    @Test
    void 已禁用账号与不存在的账号一律拒绝() {
        stubAdmin(6, "sub04", 1);

        assertFalse(service.hasPermission(6L, PermissionService.PERM_USER_MANAGE), "status!=0 视为禁用");
        assertFalse(service.hasPermission(7L, PermissionService.PERM_USER_MANAGE), "账号不存在");
        assertFalse(service.hasPermission(7L, null));
        assertFalse(service.hasPermission(null, PermissionService.PERM_USER_MANAGE));
        assertNull(service.getAdminPermission(7), "管理员不存在时查询权限配置返回 null");
        assertNull(service.getAdminPermission(null));
        assertFalse(service.isConfigured(null));
        assertFalse(service.isSuperAdmin(null));
    }

    @Test
    void 未知权限编码被拒绝且不落库() {
        stubAdmin(8, "sub05", 0);

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.assignPermissions(8, Arrays.asList("not:a:code")));
        assertTrue(error.getMessage().contains("未知权限编码"));
        assertEquals(0, rowsOf(8), "校验失败不应写入任何数据");
        assertFalse(service.isConfigured(8), "校验失败后不应被标记为已配置");
        assertTrue(service.hasPermission(8L, PermissionService.PERM_USER_MANAGE),
                "保存失败时该管理员应保持'未配置=全通'的原状态，不能被写成半成品");
    }

    @Test
    void 权限目录保持8个编码与校验常量一致() {
        assertEquals(8, service.listAssignablePermissions().size());
        assertTrue(service.listAssignablePermissions().stream()
                .noneMatch(item -> AdminPermissionService.NO_PERMISSION_SENTINEL.equals(item.getCode())),
                "保留编码不能出现在可分配清单里");
    }
}
