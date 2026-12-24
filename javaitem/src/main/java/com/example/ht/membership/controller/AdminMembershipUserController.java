package com.example.ht.membership.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.membership.dto.AdminUpdateUserPackageDTO;
import com.example.ht.membership.dto.AdminUserMembershipVO;
import com.example.ht.membership.service.AdminUserPackageService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 管理端-会员云空间：用户套餐管理
 * 查看用户基础信息 + 当前会员套餐，支持管理端强改套餐。
 * 用户全量基础信息复用既有 /admin/user/{userId}。
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Slf4j
@RestController
@RequestMapping("/admin/membership-user")
@RequiredArgsConstructor
@Tag(name = "AdminMembershipUser", description = "管理端-用户会员套餐管理")
@Validated
public class AdminMembershipUserController {

    private final AdminUserPackageService adminUserPackageService;
    private final AdminPermissionUtil adminPermissionUtil;

    @GetMapping("/list")
    @Operation(summary = "用户会员分页列表", description = "支持关键词（ID/昵称/手机号）与仅看VIP筛选")
    public Result<PageResult<AdminUserMembershipVO>> list(
            @Parameter(description = "关键词：用户ID/昵称/手机号") @RequestParam(required = false) String keyword,
            @Parameter(description = "仅看VIP") @RequestParam(required = false) Boolean onlyVip,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        adminPermissionUtil.checkAdminPermission("会员用户列表查询", PermissionService.PERM_USER_LIST);
        return Result.success(adminUserPackageService.listUserMemberships(keyword, onlyVip, page, pageSize));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "用户会员信息", description = "单个用户基础信息 + 当前会员套餐（基础信息详情复用 /admin/user/{userId}）")
    public Result<AdminUserMembershipVO> detail(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        adminPermissionUtil.checkAdminPermission("会员用户详情查询", PermissionService.PERM_USER_LIST);
        return Result.success(adminUserPackageService.getUserMembership(userId));
    }

    @PutMapping("/{userId}/package")
    @Operation(summary = "修改用户会员套餐", description = "packageId=0 表示取消会员；expireTime 不传按套餐自动处理")
    public Result<Void> updatePackage(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Valid @RequestBody AdminUpdateUserPackageDTO dto) {
        adminPermissionUtil.checkAdminPermission("会员用户套餐修改", PermissionService.PERM_USER_MANAGE);
        log.info("[管理端] 修改用户会员套餐 userId={}, dto={}", userId, dto);
        adminUserPackageService.updateUserPackage(userId, dto);
        return Result.success(null);
    }
}
