package com.example.ht.commission.controller;

import com.example.ht.commission.dto.*;
import com.example.ht.commission.service.CommissionService;
import com.example.ht.commission.service.ConcurrentCommissionService;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.membership.dto.CommissionConfigVO;
import com.example.ht.membership.dto.PackageCommissionDTO;
import com.example.ht.membership.service.CommissionConfigService;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 推荐返佣管理接口（管理员）
 *
 * @author Sky
 * @since 2025-01-20
 * @update BlackJack 2026-01-12 增加返佣配置管理接口
 */
@Slf4j
@RestController
@RequestMapping("/admin/commission")
@RequiredArgsConstructor
@Tag(name = "AdminCommission", description = "推荐返佣管理接口（管理员）")
public class AdminCommissionController {

    private final CommissionService commissionService;
    private final ConcurrentCommissionService concurrentCommissionService;
    private final CommissionConfigService commissionConfigService;
    private final SystemConfigService systemConfigService;

    // ==================== 返佣配置管理接口 ====================

    /**
     * 获取返佣配置
     *
     * @return 返佣配置信息（包含功能开关状态和各套餐返佣比例）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取返佣配置", description = "获取返佣功能开关状态和各套餐的返佣比例配置")
    @GetMapping("/config")
    public Result<CommissionConfigVO> getCommissionConfig() {
        log.info("管理员获取返佣配置");
        CommissionConfigVO config = commissionConfigService.getCommissionConfig();
        return Result.success(config);
    }

    /**
     * 切换返佣功能开关
     *
     * @param enabled 是否启用
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "切换返佣功能开关", description = "启用或禁用返佣功能")
    @PutMapping("/status")
    public Result<Void> toggleCommissionStatus(
            @Parameter(description = "是否启用") @RequestParam boolean enabled) {
        log.info("管理员切换返佣功能开关: {}", enabled);
        commissionConfigService.toggleCommissionEnabled(enabled);
        return Result.success();
    }

    /**
     * 更新返佣配置
     *
     * @param configs 返佣配置列表
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "更新返佣配置", description = "批量更新各套餐的返佣比例配置")
    @PutMapping("/config")
    public Result<Void> updateCommissionConfig(
            @Valid @RequestBody List<PackageCommissionDTO> configs) {
        log.info("管理员更新返佣配置，配置数量: {}", configs.size());
        commissionConfigService.batchUpdateConfig(configs);
        return Result.success();
    }

    @Operation(summary = "获取代理商返佣配置", description = "获取代理商套餐的返佣比例配置")
    @GetMapping("/config/agent")
    public Result<CommissionConfigVO> getAgentCommissionConfig() {
        log.info("管理员获取代理商返佣配置");
        CommissionConfigVO config = commissionConfigService.getAgentCommissionConfig();
        return Result.success(config);
    }

    @Operation(summary = "更新代理商返佣配置", description = "批量更新代理商套餐的返佣比例配置")
    @PutMapping("/config/agent")
    public Result<Void> updateAgentCommissionConfig(
            @Valid @RequestBody List<PackageCommissionDTO> configs) {
        log.info("管理员更新代理商返佣配置，配置数量: {}", configs.size());
        commissionConfigService.batchUpdateAgentConfig(configs);
        return Result.success();
    }

    // ==================== 提现审核接口 ====================

    @Operation(summary = "获取待审核提现列表", description = "管理员查询所有待审核的提现申请")
    @GetMapping("/withdraw/pending")
    public Result<PageResult<CommissionWithdrawRecordDTO>> getPendingWithdraws(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer size) {

        log.info("管理员查询待审核提现列表，页码: {}", page);

        PageResult<CommissionWithdrawRecordDTO> result = commissionService.getPendingWithdraws(page, size);
        return Result.success(result);
    }

    @Operation(summary = "审核提现申请", description = "管理员审核单条提现申请（通过/拒绝）")
    @PostMapping("/withdraw/{withdrawId}/audit")
    public Result<Boolean> auditWithdraw(
            @Parameter(description = "提现记录ID") @PathVariable Long withdrawId,
            @Valid @RequestBody WithdrawAuditDTO auditDTO,
            Authentication authentication) {

        // 设置审核人ID
        Long adminUserId = Long.valueOf(authentication.getName());
        auditDTO.setAuditUserId(adminUserId);

        log.info("管理员 {} 审核提现申请: withdrawId={}, result={}",
            adminUserId, withdrawId, auditDTO.getAuditResult());

        boolean success = commissionService.auditCommissionWithdraw(withdrawId, auditDTO);
        return Result.success(success);
    }

    @Operation(summary = "批量审核提现申请", description = "管理员批量审核多条提现申请")
    @PostMapping("/withdraw/batch-audit")
    public Result<Integer> batchAuditWithdraw(
            @Valid @RequestBody BatchAuditDTO batchAuditDTO,
            Authentication authentication) {

        // 设置审核人ID
        Long adminUserId = Long.valueOf(authentication.getName());
        batchAuditDTO.getAuditDTO().setAuditUserId(adminUserId);

        log.info("管理员 {} 批量审核提现申请: count={}",
            adminUserId, batchAuditDTO.getWithdrawIds().size());

        int successCount = commissionService.batchAuditCommissionWithdraw(
            batchAuditDTO.getWithdrawIds(),
            batchAuditDTO.getAuditDTO()
        );

        return Result.success(successCount);
    }

    @Operation(summary = "手动结算佣金", description = "管理员手动触发佣金结算（全量或指定用户）")
    @PostMapping("/settle")
    public Result<Void> settlePendingCommissions(
            @Parameter(description = "用户ID（可选）") @RequestParam(required = false) Long userId,
            @Parameter(description = "批次大小（可选）") @RequestParam(required = false) Integer batchSize) {

        log.info("管理员手动结算佣金，用户: {}, 批次大小: {}", userId, batchSize);

        commissionService.batchSettlePendingCommissions(userId, batchSize);
        return Result.success();
    }

    @Operation(summary = "并发批量结算佣金", description = "管理员使用并发方式批量结算佣金")
    @PostMapping("/settle/concurrent")
    public Result<Map<String, Object>> concurrentSettlePendingCommissions(
            @Parameter(description = "用户ID（可选）") @RequestParam(required = false) Long userId,
            @Parameter(description = "批次大小（可选）") @RequestParam(required = false) Integer batchSize,
            @Parameter(description = "最大并发数（可选）") @RequestParam(required = false) Integer maxConcurrency) {

        log.info("管理员并发批量结算佣金，用户: {}, 批次大小: {}, 最大并发: {}", userId, batchSize, maxConcurrency);

        try {
            CompletableFuture<Map<String, Object>> future = concurrentCommissionService
                .concurrentBatchSettle(userId, batchSize, maxConcurrency);

            Map<String, Object> result = future.get();
            return Result.success(result);
        } catch (Exception e) {
            log.error("并发批量结算失败", e);
            return Result.error("并发批量结算失败: " + e.getMessage());
        }
    }

    // ==================== 用户上下级管理接口 ====================

    @Operation(summary = "推荐关系分页列表", description = "关系列表独立页：多行展示全部推荐关系，关键词匹配下级或推荐人")
    @GetMapping("/referral/list")
    public Result<PageResult<ReferralRelationVO>> getReferralRelationList(ReferralRelationQueryDTO queryDTO) {
        log.info("管理员查询推荐关系列表: keyword={}, page={}", queryDTO.getKeyword(), queryDTO.getPage());
        PageResult<ReferralRelationVO> result = commissionService.getReferralRelationList(queryDTO);
        return Result.success(result);
    }

    @Operation(summary = "获取用户推荐关系详情", description = "管理员查询指定用户的推荐关系详情")
    @GetMapping("/user/{userId}/referral")
    public Result<UserReferralDetailDTO> getUserReferralDetail(
            @Parameter(description = "用户ID") @PathVariable Long userId) {
        log.info("管理员查询用户推荐关系详情: userId={}", userId);
        UserReferralDetailDTO detail = commissionService.getUserReferralDetail(userId);
        return Result.success(detail);
    }

    @Operation(summary = "调整用户推荐人", description = "管理员调整用户的推荐人关系")
    @PostMapping("/user/referrer")
    public Result<Void> adjustUserReferrer(@Valid @RequestBody AdjustReferrerDTO dto) {
        log.info("管理员调整用户推荐人: userId={}, newReferrerId={}", dto.getUserId(), dto.getNewReferrerId());
        commissionService.adjustUserReferrer(dto.getUserId(), dto.getNewReferrerId());
        return Result.success();
    }

    // ==================== 佣金收入记录接口 ====================

    /**
     * 获取佣金收入全局汇总（佣金总余额 + 待结算佣金总金额）
     */
    @Operation(summary = "获取佣金收入全局汇总", description = "查询全平台佣金总余额和待结算佣金总金额")
    @GetMapping("/record/summary")
    public Result<Map<String, Object>> getCommissionRecordSummary() {
        log.info("管理员查询佣金收入全局汇总");
        Map<String, Object> summary = commissionService.getGlobalCommissionSummary();
        return Result.success(summary);
    }

    /**
     * 获取佣金收入记录列表（查询 commission_record 表，管理端查看所有用户的佣金收入）
     */
    @Operation(summary = "获取佣金收入记录列表", description = "管理员查询所有用户的佣金收入记录，支持状态、类型、用户筛选")
    @GetMapping("/record/list")
    public Result<PageResult<CommissionDetailVO>> getCommissionRecordList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(100) Integer pageSize,
            @Parameter(description = "状态：0-待结算 1-已结算 2-已扣除") @RequestParam(required = false) Integer status,
            @Parameter(description = "结算类型：1-会员返现 2-交易佣金") @RequestParam(required = false) Integer settleType,
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId,
            @Parameter(description = "用户昵称（模糊搜索）") @RequestParam(required = false) String userNickname,
            @Parameter(description = "开始时间") @RequestParam(required = false) String startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endTime) {

        log.info("管理员查询佣金收入记录，状态: {}, 类型: {}, 用户: {}, 昵称: {}", status, settleType, userId, userNickname);

        PageResult<CommissionDetailVO> result = commissionService.getAdminCommissionRecordList(
                page, pageSize, status, settleType, userId, userNickname, startTime, endTime);
        return Result.success(result);
    }

    // ==================== 佣金提现配置接口 ====================

    /**
     * 获取佣金提现列表（查询 commission_withdraw 表，支持全状态筛选）
     * 与自营提现列表接口（GET /admin/withdrawal/list 查 withdraw_record 表）完全独立
     */
    @Operation(summary = "获取佣金提现列表", description = "管理员查询佣金提现列表，支持全状态筛选，关联用户信息")
    @GetMapping("/withdraw/list")
    public Result<PageResult<CommissionWithdrawRecordDTO>> getCommissionWithdrawList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(100) Integer pageSize,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId,
            @Parameter(description = "用户昵称（模糊搜索）") @RequestParam(required = false) String userNickname,
            @Parameter(description = "开始时间") @RequestParam(required = false) String startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endTime) {

        log.info("管理员查询佣金提现列表，状态: {}, 用户: {}, 昵称: {}", status, userId, userNickname);

        LocalDateTime start = null;
        LocalDateTime end = null;
        if (startTime != null && !startTime.trim().isEmpty()) {
            start = LocalDateTime.parse(startTime, java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        if (endTime != null && !endTime.trim().isEmpty()) {
            end = LocalDateTime.parse(endTime, java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }

        PageResult<CommissionWithdrawRecordDTO> result = commissionService.getCommissionWithdrawList(
                page, pageSize, status, userId, userNickname, start, end);
        return Result.success(result);
    }

    /**
     * 获取佣金提现配置（独立于自营提现配置）
     */
    @Operation(summary = "获取佣金提现配置", description = "获取佣金提现的API自动打款开关和审核阈值配置")
    @GetMapping("/withdraw/config")
    public Result<Map<String, Object>> getCommissionWithdrawConfig() {
        Map<String, Object> config = new HashMap<>();
        // ★ 使用 getConfigValueByKey，返回null时手动给默认值
        String autoPayValue = systemConfigService.getConfigValueByKey("commission_withdraw_auto_pay");
        config.put("autoPayEnabled", "true".equalsIgnoreCase(autoPayValue != null ? autoPayValue : "true"));
        String thresholdValue = systemConfigService.getConfigValueByKey("commission_withdraw_threshold");
        config.put("reviewThreshold", new BigDecimal(thresholdValue != null ? thresholdValue : "500"));
        return Result.success(config);
    }

    /**
     * 更新佣金提现配置
     */
    @Operation(summary = "更新佣金提现配置", description = "更新佣金提现的API自动打款开关和审核阈值")
    @PutMapping("/withdraw/config")
    public Result<Void> updateCommissionWithdrawConfig(@RequestBody Map<String, Object> params) {
        Boolean autoPayEnabled = (Boolean) params.get("autoPayEnabled");
        Object thresholdObj = params.get("reviewThreshold");

        // ★ SystemConfigService没有setConfigValue方法，需按key查记录再更新
        if (autoPayEnabled != null) {
            updateConfigByKey("commission_withdraw_auto_pay", autoPayEnabled.toString());
        }
        if (thresholdObj != null) {
            updateConfigByKey("commission_withdraw_threshold", thresholdObj.toString());
        }
        return Result.success();
    }

    /**
     * 按config_key查询并更新配置值（私有辅助方法）
     */
    private void updateConfigByKey(String configKey, String configValue) {
        LambdaQueryWrapper<SystemConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemConfig::getConfigKey, configKey);
        SystemConfig config = systemConfigService.getOne(wrapper);
        if (config != null) {
            config.setConfigValue(configValue);
            config.setUpdateTime(LocalDateTime.now());
            systemConfigService.updateById(config);
        } else {
            // 配置不存在则创建
            SystemConfig newConfig = new SystemConfig();
            newConfig.setConfigKey(configKey);
            newConfig.setConfigValue(configValue);
            newConfig.setCreateTime(LocalDateTime.now());
            newConfig.setUpdateTime(LocalDateTime.now());
            systemConfigService.save(newConfig);
        }
    }
}

/**
 * 批量审核DTO
 */
@Data
class BatchAuditDTO {

    @NotNull(message = "提现记录ID列表不能为空")
    private List<Long> withdrawIds;

    @NotNull(message = "审核信息不能为空")
    @Valid
    private WithdrawAuditDTO auditDTO;
}

