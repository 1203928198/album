package com.example.ht.membership.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.membership.dto.AdminAgentUserVO;
import com.example.ht.membership.dto.AdminUpdateAgentPackageDTO;
import com.example.ht.membership.dto.AgentCardTransferVO;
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
 * 管理端-代理商管理：代理商用户
 * 名下卡密列表复用既有 GET /admin/cards?agentId={userId}（按 current_owner_id 过滤）；
 * 用户全量基础信息复用既有 /admin/user/{userId}。
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Slf4j
@RestController
@RequestMapping("/admin/agent-user")
@RequiredArgsConstructor
@Tag(name = "AdminAgentUser", description = "管理端-代理商用户管理")
@Validated
public class AdminAgentUserController {

    private final AdminUserPackageService adminUserPackageService;
    private final AdminPermissionUtil adminPermissionUtil;

    @GetMapping("/list")
    @Operation(summary = "代理商用户分页列表", description = "支持关键词（ID/昵称/手机号）、等级、状态筛选")
    public Result<PageResult<AdminAgentUserVO>> list(
            @Parameter(description = "关键词：用户ID/昵称/手机号") @RequestParam(required = false) String keyword,
            @Parameter(description = "代理商等级：1-一级 2-二级") @RequestParam(required = false) Integer level,
            @Parameter(description = "代理商状态：1-有效 0-失效") @RequestParam(required = false) Integer status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        adminPermissionUtil.checkAdminPermission("代理商列表查询", PermissionService.PERM_AGENT_MANAGE);
        return Result.success(adminUserPackageService.listAgentUsers(keyword, level, status, page, pageSize));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "代理商用户详情", description = "基础信息 + 套餐 + 卡密统计")
    public Result<AdminAgentUserVO> detail(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        adminPermissionUtil.checkAdminPermission("代理商详情查询", PermissionService.PERM_AGENT_MANAGE);
        return Result.success(adminUserPackageService.getAgentUser(userId));
    }

    @PutMapping("/{userId}/package")
    @Operation(summary = "修改代理商套餐", description = "更新 user_agent 套餐/等级/到期时间，并同步 sys_user")
    public Result<Void> updatePackage(
            @Parameter(description = "用户ID") @PathVariable Long userId,
            @Valid @RequestBody AdminUpdateAgentPackageDTO dto) {
        adminPermissionUtil.checkAdminPermission("代理商套餐修改", PermissionService.PERM_AGENT_MANAGE);
        log.info("[管理端] 修改代理商套餐 userId={}, dto={}", userId, dto);
        adminUserPackageService.updateAgentPackage(userId, dto);
        return Result.success(null);
    }

    @GetMapping("/{userId}/transfers")
    @Operation(summary = "赠送/划转卡密记录", description = "agent_card_transfer 按代理商分页")
    public Result<PageResult<AgentCardTransferVO>> transfers(
            @Parameter(description = "代理商用户ID") @PathVariable Long userId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        adminPermissionUtil.checkAdminPermission("代理商赠送记录查询", PermissionService.PERM_AGENT_MANAGE);
        return Result.success(adminUserPackageService.listAgentTransfers(userId, page, pageSize));
    }
}
