package com.example.ht.membership.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.TransactionRecordMapper;
import com.example.ht.mapper.WithdrawRecordMapper;
import com.example.ht.membership.dto.WithdrawalConfigDTO;
import com.example.ht.membership.dto.WithdrawalRecordVO;
import com.example.ht.membership.service.WithdrawalService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理端提现审核控制器
 * 提供提现审核配置管理、提现列表查询、审核操作等API
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@RestController
@RequestMapping("/admin/withdrawal")
@RequiredArgsConstructor
@Tag(name = "AdminWithdrawal", description = "管理端提现审核管理")
@Validated
public class AdminWithdrawalController {

    private final WithdrawalService withdrawalService;
    private final WithdrawRecordMapper withdrawRecordMapper;
    private final TransactionRecordMapper transactionRecordMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final UserService userService;

    @GetMapping("/income-orders")
    @Operation(summary = "自营订单收入明细", description = "分页查询已支付商品订单的订单金额与支付金额")
    public Result<PageResult<Map<String, Object>>> getIncomeOrders(
            @RequestParam(required = false) Long sellerId,
            @RequestParam(required = false) String orderNo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        int offset = (int) Math.min((long) (safePage - 1) * safeSize, Integer.MAX_VALUE);
        String exactOrderNo = orderNo == null ? null : orderNo.trim();
        List<Map<String, Object>> items = orderInfoMapper.selectSelfIncomePage(
                sellerId, exactOrderNo, offset, safeSize);
        long total = orderInfoMapper.countSelfIncome(sellerId, exactOrderNo);
        return Result.success(new PageResult<>(items, total, safePage, safeSize));
    }

    // ==================== 提现审核配置 ====================

    /**
     * 获取提现审核配置
     *
     * @return 提现审核配置
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/config")
    @Operation(summary = "获取提现审核配置", description = "获取提现审核开关状态和审核阈值")
    public Result<WithdrawalConfigDTO> getWithdrawalConfig() {
        log.info("管理员获取提现审核配置");
        WithdrawalConfigDTO config = withdrawalService.getWithdrawalConfig();
        return Result.success(config);
    }


    /**
     * 更新提现审核配置
     *
     * @param config 提现审核配置
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @PutMapping("/config")
    @Operation(summary = "更新提现审核配置", description = "更新提现审核开关状态和审核阈值")
    public Result<Void> updateWithdrawalConfig(@Valid @RequestBody WithdrawalConfigDTO config) {
        log.info("管理员更新提现审核配置: reviewEnabled={}, reviewThreshold={}", 
                config.getReviewEnabled(), config.getReviewThreshold());
        boolean success = withdrawalService.updateWithdrawalConfig(config);
        if (success) {
            return Result.success();
        }
        return Result.error("更新提现审核配置失败");
    }

    // ==================== 提现列表查询 ====================

    /**
     * 获取提现列表
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态筛选
     * @param userId 用户ID筛选
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 提现列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/list")
    @Operation(summary = "获取提现列表", description = "分页获取提现记录列表，支持按状态、用户、时间筛选")
    public Result<PageResult<WithdrawalRecordVO>> getWithdrawalList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") Integer pageSize,
            @Parameter(description = "状态筛选：1-申请中，2-审核通过，3-审核拒绝，4-打款中，5-已完成，6-已取消") 
            @RequestParam(required = false) Integer status,
            @Parameter(description = "用户ID筛选") @RequestParam(required = false) Long userId,
            @Parameter(description = "开始时间（格式：yyyy-MM-dd HH:mm:ss）") @RequestParam(required = false) String startTime,
            @Parameter(description = "结束时间（格式：yyyy-MM-dd HH:mm:ss）") @RequestParam(required = false) String endTime) {
        
        log.info("管理员获取提现列表: page={}, pageSize={}, status={}, userId={}, startTime={}, endTime={}", 
                page, pageSize, status, userId, startTime, endTime);
        
        PageResult<WithdrawalRecordVO> result = withdrawalService.getWithdrawalList(
                page, pageSize, status, userId, startTime, endTime);
        return Result.success(result);
    }

    /**
     * 获取提现详情
     *
     * @param id 提现记录ID
     * @return 提现详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取提现详情", description = "根据ID获取提现记录详情")
    public Result<WithdrawalRecordVO> getWithdrawalDetail(
            @Parameter(description = "提现记录ID") @PathVariable Long id) {
        log.info("管理员获取提现详情: id={}", id);
        WithdrawalRecordVO detail = withdrawalService.getWithdrawalDetail(id);
        return Result.success(detail);
    }

    // ==================== 提现审核操作 ====================

    /**
     * 审核通过提现申请
     *
     * @param id 提现记录ID
     * @param request 审核请求
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @PostMapping("/{id}/approve")
    @Operation(summary = "审核通过", description = "审核通过提现申请，系统将调用微信商家转账API完成打款")
    public Result<Void> approveWithdrawal(
            @Parameter(description = "提现记录ID") @PathVariable Long id,
            @RequestBody(required = false) ApproveRequest request) {
        
        Long operatorId = SecurityUserUtil.currentUserIdOrNull();
        if (operatorId == null) {
            return Result.error(401, "未登录");
        }
        
        String remark = request != null ? request.getRemark() : null;
        log.info("管理员审核通过提现申请: id={}, operatorId={}, remark={}", id, operatorId, remark);
        
        try {
            boolean success = withdrawalService.approveWithdrawal(id, operatorId, remark);
            if (success) {
                return Result.success();
            }
            return Result.error("审核通过失败");
        } catch (Exception e) {
            log.error("审核通过提现申请失败: id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 审核拒绝提现申请
     *
     * @param id 提现记录ID
     * @param request 拒绝请求
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @PostMapping("/{id}/reject")
    @Operation(summary = "审核拒绝", description = "审核拒绝提现申请，提现金额将退回用户可提现余额")
    public Result<Void> rejectWithdrawal(
            @Parameter(description = "提现记录ID") @PathVariable Long id,
            @Valid @RequestBody RejectRequest request) {
        
        Long operatorId = SecurityUserUtil.currentUserIdOrNull();
        if (operatorId == null) {
            return Result.error(401, "未登录");
        }
        
        log.info("管理员审核拒绝提现申请: id={}, operatorId={}, reason={}", id, operatorId, request.getReason());
        
        try {
            boolean success = withdrawalService.rejectWithdrawal(id, operatorId, request.getReason());
            if (success) {
                return Result.success();
            }
            return Result.error("审核拒绝失败");
        } catch (Exception e) {
            log.error("审核拒绝提现申请失败: id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    // ==================== 内部DTO类 ====================

    // ==================== 自营收入汇总 ====================

    @GetMapping("/summary")
    @Operation(summary = "自营收入汇总", description = "按时间范围汇总自营订单、充值、提现、利润等统计")
    public Result<Map<String, Object>> getSummary(
            @Parameter(description = "开始日期 yyyy-MM-dd") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期 yyyy-MM-dd") @RequestParam(required = false) String endDate) {

        LocalDateTime start = null;
        LocalDateTime end = null;
        try {
            if (startDate != null && !startDate.trim().isEmpty()) {
                start = LocalDate.parse(startDate.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd")).atStartOfDay();
            }
            if (endDate != null && !endDate.trim().isEmpty()) {
                end = LocalDate.parse(endDate.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                        .atTime(LocalTime.MAX);
            }
        } catch (DateTimeParseException e) {
            return Result.error("日期格式错误，请使用 yyyy-MM-dd");
        }

        Map<String, Object> withdrawSum = withdrawRecordMapper.sumByStatusCent(start, end);
        long completedWithdrawCent = toLong(withdrawSum.get("completedCent"));
        long pendingWithdrawCent = toLong(withdrawSum.get("pendingCent"));

        long profitCent = 0;
        long rechargeCent = 0;
        List<Map<String, Object>> bizStats = transactionRecordMapper.sumByBusinessTypeCent(start, end);
        for (Map<String, Object> row : bizStats) {
            Object businessType = row.get("business_type");
            int bt = businessType instanceof Number
                    ? ((Number) businessType).intValue() : Integer.parseInt((String) businessType);
            long cent = toLong(row.get("totalCent"));
            if (bt == 1) profitCent += cent;
            else if (bt == 3) rechargeCent += cent;
        }

        Map<String, Object> orderSum = orderInfoMapper.summaryAmountAndCount(start, end);
        BigDecimal orderCompletedAmount = toBigDecimal(orderSum.get("completedAmount"));
        long orderCount = toLong(orderSum.get("orderCount"));
        BigDecimal pendingSettlement = toBigDecimal(orderSum.get("pendingSettlement"));
        long totalUserCount = userService.count();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalProfitAmount", centToYuan(profitCent));
        data.put("totalOrderAmount", orderCompletedAmount.setScale(2, RoundingMode.HALF_UP));
        data.put("totalRechargeAmount", centToYuan(rechargeCent));
        data.put("totalWithdrawAmount", centToYuan(completedWithdrawCent));
        data.put("pendingWithdrawAmount", centToYuan(pendingWithdrawCent));
        data.put("pendingSettlementAmount", pendingSettlement.setScale(2, RoundingMode.HALF_UP));
        data.put("orderCount", orderCount);
        data.put("totalUserCount", totalUserCount);
        return Result.success(data);
    }

    private static long toLong(Object o) {
        if (o == null) return 0L;
        if (o instanceof Number) return ((Number) o).longValue();
        try { return Long.parseLong(o.toString()); } catch (Exception e) { return 0L; }
    }

    private static BigDecimal toBigDecimal(Object o) {
        if (o == null) return BigDecimal.ZERO;
        if (o instanceof BigDecimal) return (BigDecimal) o;
        if (o instanceof Number) return new BigDecimal(o.toString());
        try { return new BigDecimal(o.toString()); } catch (Exception e) { return BigDecimal.ZERO; }
    }

    private static BigDecimal centToYuan(long cent) {
        return BigDecimal.valueOf(cent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /**
     * 审核通过请求DTO
     */
    @Data
    public static class ApproveRequest {
        /**
         * 审核备注（可选）
         */
        private String remark;
    }

    /**
     * 审核拒绝请求DTO
     */
    @Data
    public static class RejectRequest {
        /**
         * 拒绝原因（必填）
         */
        @NotBlank(message = "拒绝原因不能为空")
        private String reason;
    }
}
