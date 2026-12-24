package com.example.ht.membership.controller;

import com.example.ht.common.Result;
import com.example.ht.membership.dto.MembershipSystemConfigDTO;
import com.example.ht.membership.dto.MembershipSystemConfigVO;
import com.example.ht.newdata.service.SystemConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端会员系统配置控制器
 * 提供会员系统全局配置的查询和更新API
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@RestController
@RequestMapping("/admin/config")
@RequiredArgsConstructor
@Tag(name = "AdminConfig", description = "管理端系统配置")
@Validated
public class AdminConfigController {

    private final SystemConfigService systemConfigService;

    /**
     * 获取会员系统配置
     * 包含：代理商功能开关、返佣功能开关、提现审核开关、提现审核阈值
     *
     * @return 会员系统配置
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/membership")
    @Operation(summary = "获取会员系统配置", description = "获取会员系统全局配置，包含代理商、返佣、提现审核等开关和阈值")
    public Result<MembershipSystemConfigVO> getMembershipConfig() {
        log.info("获取会员系统配置");
        MembershipSystemConfigVO config = systemConfigService.getMembershipSystemConfig();
        return Result.success(config);
    }

    /**
     * 更新会员系统配置
     * 支持配置项：agent_enabled, commission_enabled, withdrawal_review_enabled, withdrawal_review_threshold
     *
     * @param configDTO 会员系统配置DTO
     * @return 更新结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @PutMapping("/membership")
    @Operation(summary = "更新会员系统配置", description = "更新会员系统全局配置，支持部分更新")
    public Result<Void> updateMembershipConfig(@RequestBody MembershipSystemConfigDTO configDTO) {
        log.info("更新会员系统配置: {}", configDTO);
        
        boolean success = systemConfigService.updateMembershipSystemConfig(configDTO);
        
        if (success) {
            log.info("会员系统配置更新成功");
            return Result.success();
        } else {
            log.error("会员系统配置更新失败");
            return Result.error("配置更新失败");
        }
    }
}
