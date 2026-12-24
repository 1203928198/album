package com.example.ht.newdata.controller;

import cn.hutool.core.util.StrUtil;
import com.example.ht.annotation.AuditLog;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.dto.AdminPasswordResetDTO;
import com.example.ht.newdata.dto.AdminPermissionInfoVO;
import com.example.ht.newdata.dto.AdminPermissionItemVO;
import com.example.ht.newdata.dto.AdminPermissionUpdateDTO;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.service.AdminPermissionService;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/administrator")
@RequiredArgsConstructor
@Tag(name = "AdminUser", description = "用户信息管理接口")
@Validated
public class AdministratorController {

    private final AdministratorService userService;

    private final AdminPermissionService adminPermissionService;

    private final AdminPermissionUtil adminPermissionUtil;

    // ==================== 账号基础管理 ====================

    @GetMapping("/list")
    @Operation(summary = "分页查询用户列表")
    public Result<PageResult<Administrator>> getUserList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer status,
            // keyword：管理端「设置 - 管理员」页搜索框一直会带这个参数，但接口此前没声明它，
            // Spring 静默忽略 → 搜索框点了等于没点（2026-09-19 接口契约审计发现）。
            // 现按 用户名 / 真实姓名 / 手机号 模糊匹配；不传时行为与改动前一致。
            @RequestParam(required = false) String keyword) {
        log.info("查询用户列表，页码：{}，每页数量：{}，状态：{}，关键字：{}", page, pageSize, status, keyword);
        PageResult<Administrator> result = userService.getUserList(page, pageSize, status, keyword);
        return Result.success(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询用户详情")
    public Result<Administrator> getUserDetail(@PathVariable @NotNull Integer id) {
        log.info("查询用户详情，ID：{}", id);
        Administrator user = userService.getById(id);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }
        return Result.success(user);
    }

    @GetMapping("/by-username")
    @Operation(summary = "根据用户名查询用户")
    public Result<Administrator> getByUsername(@RequestParam @NotNull @Size(min = 1, max = 50) String username) {
        log.info("根据用户名查询用户，用户名：{}", username);
        Administrator user = userService.getByUsername(username);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }
        return Result.success(user);
    }

    @GetMapping("/by-phone")
    @Operation(summary = "根据手机号查询用户")
    public Result<Administrator> getByPhone(@RequestParam @NotNull @Size(min = 11, max = 11) String phone) {
        log.info("根据手机号查询用户，手机号：{}", phone);
        Administrator user = userService.getByPhone(phone);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }
        return Result.success(user);
    }

    @PostMapping
    @Operation(summary = "添加用户")
    public Result<Boolean> addUser(@RequestBody Administrator user) {
        // 子权限生效示例：管理员账号维护需要 admin:manage（超管恒通过）
        adminPermissionUtil.checkAdminPermission("添加管理员", PermissionService.PERM_ADMIN_ACCOUNTS);
        if (user == null) {
            return Result.error(400, "请求体不能为空");
        }
        if (StrUtil.isBlank(user.getOperationCode())) {
            return Result.error(400, "操作码不能为空");
        }
        if (user.getOperationCode().trim().length() < 6 || user.getOperationCode().length() > 64) {
            return Result.error(400, "操作码长度应为6到64个字符");
        }
        log.info("添加用户，用户名：{}", user.getUserName());
        boolean success = userService.addUser(user);
        // 走到这里说明账号/手机号判重都通过了（判重失败在 Service 里抛 BusinessException，
        // 由 GlobalExceptionHandler 带着"具体哪个字段重复"的文案返回），
        // 所以兜底文案不能再写"用户名可能已存在"——那正是 2026-09-22 甲方被误导的原因。
        return success ? Result.success(true) : Result.error(500, "添加管理员失败，请稍后重试");
    }

    @PutMapping
    @Operation(summary = "更新用户")
    public Result<Boolean> updateUser(@RequestBody(required = false) Administrator user) {
        adminPermissionUtil.checkAdminPermission("更新管理员", PermissionService.PERM_ADMIN_ACCOUNTS);
        if (user == null) {
            log.error("更新用户失败，请求体为空");
            return Result.error(400, "请求体不能为空");
        }
        log.info("更新用户，ID：{}", user.getId());
        boolean success = userService.updateUser(user);
        // 同 addUser：账号/手机号冲突已由 Service 抛明确文案，这里只兜底真正的写库失败
        return success ? Result.success(true) : Result.error(500, "更新管理员失败，请稍后重试");
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除用户")
    public Result<Boolean> deleteUser(@PathVariable @NotNull Integer id) {
        adminPermissionUtil.checkAdminPermission("删除管理员", PermissionService.PERM_ADMIN_ACCOUNTS);
        if (isSuperAdminTarget(id)) {
            return Result.error(403, "不能删除超级管理员");
        }
        log.info("删除用户，ID：{}", id);
        boolean success = userService.deleteUser(id);
        if (success) {
            // 连带清理权限行，避免 admin_permission 留下"账号已不存在"的孤儿权限。
            // 历史数据里就有一条：admin_id=13 至今还挂着 3 行旧码，而 admin_user 里早就没有 13 号了。
            adminPermissionService.removePermissions(id);
        }
        return success ? Result.success(true) : Result.error(500, "删除失败");
    }

    @PutMapping("/status/{id}")
    @Operation(summary = "更新用户状态")
    public Result<Boolean> updateUserStatus(@PathVariable @NotNull Integer id, @RequestParam @NotNull Integer status) {
        adminPermissionUtil.checkAdminPermission("更新管理员状态", PermissionService.PERM_ADMIN_ACCOUNTS);
        if (isSuperAdminTarget(id)) {
            return Result.error(403, "不能禁用/操作超级管理员账号");
        }
        log.info("更新用户状态，ID：{}，状态：{}", id, status);
        boolean success = userService.updateUserStatus(id, status);
        return success ? Result.success(true) : Result.error(500, "更新失败");
    }

    @PutMapping("/reset")
    @Operation(summary = "重置密码")
    public Result<Boolean> resetPassword(@RequestBody(required = false) Administrator user) {
        adminPermissionUtil.checkAdminPermission("重置管理员密码", PermissionService.PERM_ADMIN_ACCOUNTS);
        if (user == null) {
            log.error("重置密码失败，请求体为空");
            return Result.error(400, "请求体不能为空");
        }
        log.info("重置密码，ID：{}", user.getId());
        boolean success = userService.resetPassword(user);
        return success ? Result.success(true) : Result.error(500, "重置密码失败");
    }

    @GetMapping("/validate-password")
    @Operation(summary = "验证密码是否正确")
    public Result<String> validatePassword(@RequestParam @NotNull String id,@RequestParam @NotNull String currentPassword) {
        if (id!=null && StrUtil.isNotBlank(currentPassword)) {
            log.error("请求体为空");
            return Result.error(400, "请求体不能为空");
        }
        log.info("重置密码，ID：{}", id);
        String success = userService.validatePassword(id,currentPassword);
        return Result.success(success);
    }

    // ==================== 短信重置登录密码 / 操作密码（需求 4）====================

    /**
     * 向目标管理员绑定手机号发送重置验证码。
     *
     * <p>两个接口都不要求 X-Admin-Operation-Code（见 AdminOperationCodeInterceptor 的白名单）：
     * 操作密码忘记时，如果重置操作本身还要操作码，就形成死锁。身份凭证改用短信验证码。</p>
     */
    @PostMapping("/password/reset-code")
    @Operation(summary = "发送管理员密码重置短信验证码")
    @AuditLog(operationType = "UPDATE", operationModule = "管理员账号",
            description = "发送密码重置验证码", logParams = false, logResult = false)
    public Result<Boolean> sendPasswordResetCode(@RequestBody @Valid AdminPasswordResetDTO dto) {
        requirePasswordResetPermission(dto.getAdminId(), "发送密码重置验证码");
        userService.sendPasswordResetCode(dto.getAdminId(), dto.getPasswordType());
        return Result.success(true);
    }

    /**
     * 用短信验证码重置登录密码 / 操作密码。
     *
     * <p>重置成功后该账号其它在线会话会被吊销（本人当前会话保留）。</p>
     */
    @PostMapping("/password/reset")
    @Operation(summary = "短信验证码重置管理员密码")
    @AuditLog(operationType = "UPDATE", operationModule = "管理员账号",
            description = "短信重置管理员密码", logParams = false, logResult = false)
    public Result<Boolean> resetPasswordBySms(@RequestBody @Valid AdminPasswordResetDTO dto,
                                              @RequestHeader(value = "Authorization", required = false) String authorization) {
        requirePasswordResetPermission(dto.getAdminId(), "重置管理员密码");
        String currentToken = null;
        if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            currentToken = authorization.substring(7).trim();
        }
        userService.resetPasswordBySms(dto.getAdminId(), dto.getPasswordType(),
                dto.getSmsCode(), dto.getNewPassword(), currentToken);
        return Result.success(true);
    }

    /**
     * 重置密码的目标权限校验：
     * <ul>
     *   <li>本人（adminId == 当前登录ID）：只要求是启用的后台管理员——子管理员也必须能改自己的密码；</li>
     *   <li>他人：需要「管理员权限」菜单（admin:accounts），防止普通子管理员重置超管密码。</li>
     * </ul>
     */
    private void requirePasswordResetPermission(Integer targetAdminId, String operation) {
        Long operatorId = SecurityUserUtil.currentUserIdOrNull();
        if (operatorId == null) {
            throw new com.example.ht.exception.BusinessException(401, "用户未登录");
        }
        if (targetAdminId != null && targetAdminId.longValue() == operatorId.longValue()) {
            adminPermissionUtil.checkAdminPermission(operation);
            return;
        }
        adminPermissionUtil.checkAdminPermission(operation, PermissionService.PERM_ADMIN_ACCOUNTS);
    }

    // ==================== 子管理员权限分配 ====================

    /**
     * 可分配权限清单（管理端权限配置界面渲染权限树）
     */
    @GetMapping("/permissions/catalog")
    @Operation(summary = "查询后台管理员可分配的权限清单")
    public Result<List<AdminPermissionItemVO>> listPermissionCatalog() {
        adminPermissionUtil.checkAdminPermission("查看可分配权限清单");
        return Result.success(adminPermissionService.listAssignablePermissions());
    }

    @GetMapping("/permissions/current")
    @Operation(summary = "查询当前登录管理员的菜单权限")
    public Result<AdminPermissionInfoVO> currentPermissions() {
        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "用户未登录");
        }
        adminPermissionUtil.checkAdminPermission("查询本人菜单权限");
        AdminPermissionInfoVO vo = adminPermissionService.getAdminPermission(adminId.intValue());
        return vo == null ? Result.error(404, "管理员不存在") : Result.success(vo);
    }

    /**
     * 查询某个管理员的权限配置
     */
    @GetMapping("/permissions/{adminId}")
    @Operation(summary = "查询指定管理员的权限配置")
    public Result<AdminPermissionInfoVO> getAdminPermission(@PathVariable @NotNull Integer adminId) {
        adminPermissionUtil.checkAdminPermission("查询管理员权限配置", PermissionService.PERM_ADMIN_ACCOUNTS);
        AdminPermissionInfoVO vo = adminPermissionService.getAdminPermission(adminId);
        if (vo == null) {
            return Result.error(404, "管理员不存在");
        }
        return Result.success(vo);
    }

    /**
     * 更新（覆盖）子管理员的权限集合。
     *
     * <p>2026-10-20 调整：原来这里硬性要求"超管"，而超管只认固定账号名
     * （admin/root/administrator）+ 环境变量 ADMIN_SUPER_USERNAMES。生产库 admin_user
     * 里唯一账号是 {@code q63571037}，两项都不满足，于是"保存权限"永远 403，
     * 权限分配功能形同不可用。现在改为：拥有「管理员权限」菜单的启用管理员即可操作，
     * 非超管只能分配自己已拥有的权限码（防提权）。</p>
     */
    @PutMapping("/permissions")
    @Operation(summary = "更新子管理员的权限集合")
    public Result<Boolean> assignPermissions(@RequestBody @Valid AdminPermissionUpdateDTO updateDTO) {
        requireAssignPermission("分配权限", updateDTO.getPermissionCodes());
        boolean success = adminPermissionService.assignPermissions(updateDTO.getAdminId(), updateDTO.getPermissionCodes());
        return success ? Result.success(true) : Result.error(500, "分配失败，目标管理员不存在或是超级管理员");
    }

    /**
     * 清除子管理员的权限配置，恢复默认（等同全部权限，旧接口兼容）。
     *
     * <p>注意：清除后该管理员会回到"未配置＝全部权限"，属于**扩大**权限的操作，
     * 因此这里严格要求超管（含引导管理员），非超管即使有「管理员权限」菜单也不允许。</p>
     */
    @DeleteMapping("/permissions/{adminId}")
    @Operation(summary = "清除子管理员的权限配置")
    public Result<Boolean> resetPermissions(@PathVariable @NotNull Integer adminId) {
        requireSuperAdmin("清除权限配置");
        boolean success = adminPermissionService.resetPermissions(adminId);
        return success ? Result.success(true) : Result.error(500, "清除失败，目标管理员不存在或是超级管理员");
    }

    /**
     * 分配权限的调用方校验：管理员身份 + 「管理员权限」菜单 + 非超管不得越权分配。
     *
     * @param targetCodes 本次要授予的权限码；为空表示"清除/置空"，只允许超管
     */
    private void requireAssignPermission(String operation, java.util.Collection<String> targetCodes) {
        Long operatorId = SecurityUserUtil.currentUserIdOrNull();
        if (operatorId == null) {
            throw new com.example.ht.exception.BusinessException(401, "用户未登录");
        }
        adminPermissionUtil.checkAdminPermission(operation, PermissionService.PERM_ADMIN_ACCOUNTS);
        if (adminPermissionService.isSuperAdmin(operatorId.intValue())) {
            return;
        }
        if (targetCodes == null || targetCodes.isEmpty()) {
            throw new com.example.ht.exception.BusinessException(403, "权限不足，仅超级管理员可" + operation);
        }
        AdminPermissionInfoVO self = adminPermissionService.getAdminPermission(operatorId.intValue());
        java.util.Set<String> mine = new java.util.HashSet<>(
                self == null || self.getPermissionCodes() == null
                        ? java.util.Collections.emptyList()
                        : self.getPermissionCodes());
        for (String code : targetCodes) {
            if (!mine.contains(code)) {
                throw new com.example.ht.exception.BusinessException(403,
                        "权限不足，不能分配自己未拥有的权限: " + code);
            }
        }
    }

    private void requireSuperAdmin(String operation) {
        Long operatorId = SecurityUserUtil.currentUserIdOrNull();
        if (operatorId == null) {
            throw new com.example.ht.exception.BusinessException(401, "用户未登录");
        }
        adminPermissionUtil.checkAdminPermission(operation);
        if (!adminPermissionService.isSuperAdmin(operatorId.intValue())) {
            throw new com.example.ht.exception.BusinessException(403, "权限不足，仅超级管理员可" + operation);
        }
    }

    /**
     * 目标账号是否为超级管理员（保护超管账号，避免被子管理员删除/禁用）
     */
    private boolean isSuperAdminTarget(Integer id) {
        if (id == null) {
            return false;
        }
        return adminPermissionService.isSuperAdmin(id);
    }
}
