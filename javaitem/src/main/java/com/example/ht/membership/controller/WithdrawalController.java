package com.example.ht.membership.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.membership.dto.WithdrawalApplyDTO;
import com.example.ht.membership.dto.WithdrawalConfigDTO;
import com.example.ht.membership.dto.WithdrawalRecordVO;
import com.example.ht.membership.dto.WithdrawalResultVO;
import com.example.ht.membership.service.WithdrawalService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

/**
 * 小程序端提现控制器
 * 提供提现配置查询、提现申请、提现记录查询等功能
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@RestController
@RequestMapping("/withdrawal")
@Tag(name = "Withdrawal", description = "小程序端提现管理")
@RequiredArgsConstructor
@Validated
public class WithdrawalController {

    private final WithdrawalService withdrawalService;

    // ==================== 提现配置 ====================

    /**
     * 获取提现配置
     * 返回提现审核开关状态和审核阈值
     *
     * @return 提现配置信息
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取提现配置", description = "获取提现审核开关状态和审核阈值")
    @GetMapping("/config")
    public Result<WithdrawalConfigDTO> getWithdrawalConfig() {
        log.info("获取提现配置");
        
        try {
            WithdrawalConfigDTO config = withdrawalService.getWithdrawalConfig();
            return Result.success(config);
        } catch (Exception e) {
            log.error("获取提现配置失败", e);
            return Result.error(500, "获取提现配置失败: " + e.getMessage());
        }
    }

    // ==================== 提现申请 ====================

    /**
     * 申请提现
     * 根据配置决定自动处理或待审核
     * - 审核开关关闭：自动处理，直接调用微信商家转账API
     * - 审核开关开启且金额≤阈值：自动处理
     * - 审核开关开启且金额>阈值：待审核状态
     *
     * @param applyDTO 提现申请信息
     * @param authentication 认证信息
     * @return 提现结果（包含提现单号和状态）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "申请提现", description = "申请提现，根据配置决定自动处理或待审核")
    @PostMapping("/apply")
    public Result<WithdrawalResultVO> applyWithdrawal(
            @Valid @RequestBody WithdrawalApplyDTO applyDTO,
            Authentication authentication) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("用户申请提现: userId={}, amount={}, accountType={}", 
                userId, applyDTO.getAmount(), applyDTO.getAccountType());

        try {
            String withdrawNo = withdrawalService.applyWithdrawal(userId, applyDTO);
            
            // 构建返回结果
            WithdrawalResultVO result = new WithdrawalResultVO();
            result.setWithdrawNo(withdrawNo);
            result.setAmount(applyDTO.getAmount());
            result.setMessage("提现申请已提交");
            
            // 判断是否需要审核
            boolean reviewEnabled = withdrawalService.isWithdrawalReviewEnabled();
            if (reviewEnabled && applyDTO.getAmount().compareTo(withdrawalService.getWithdrawalReviewThreshold()) > 0) {
                result.setStatus(0); // 待审核
                result.setMessage("提现申请已提交，等待审核");
            } else {
                result.setStatus(1); // 处理中/已完成
                result.setMessage("提现申请已提交，正在处理中");
            }
            
            log.info("提现申请成功: userId={}, withdrawNo={}", userId, withdrawNo);
            return Result.success(result);
        } catch (Exception e) {
            log.error("提现申请失败: userId={}, amount={}", userId, applyDTO.getAmount(), e);
            return Result.error(400, e.getMessage());
        }
    }

    // ==================== 提现记录 ====================

    /**
     * 获取提现记录
     * 分页获取当前用户的提现记录列表
     *
     * @param page 页码（从1开始）
     * @param pageSize 每页数量
     * @param authentication 认证信息
     * @return 提现记录列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取提现记录", description = "分页获取当前用户的提现记录列表")
    @GetMapping("/records")
    public Result<PageResult<WithdrawalRecordVO>> getWithdrawalRecords(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") @Min(1) @Max(50) Integer pageSize,
            Authentication authentication) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("获取用户提现记录: userId={}, page={}, pageSize={}", userId, page, pageSize);

        try {
            PageResult<WithdrawalRecordVO> result = withdrawalService.getUserWithdrawalRecords(userId, page, pageSize);
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取提现记录失败: userId={}", userId, e);
            return Result.error(500, "获取提现记录失败: " + e.getMessage());
        }
    }
}
