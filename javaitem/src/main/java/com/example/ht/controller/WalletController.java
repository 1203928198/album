package com.example.ht.controller;

import com.example.ht.common.ErrorCode;
import com.example.ht.common.Result;
import com.example.ht.dto.*;
import com.example.ht.entity.BankCard;
import com.example.ht.entity.WithdrawRecord;
import com.example.ht.exception.BusinessException;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.WalletService;
import com.example.ht.service.WithdrawalInstructionsService;
import com.example.ht.service.WechatWithdrawService;
import com.example.ht.service.DouhongPaymentService;
import com.example.ht.commission.service.CommissionService;
import com.example.ht.commission.dto.CommissionSummaryDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * 钱包控制器
 */
@RestController
@RequestMapping({"/wallet", "/api/wallet"})
@Tag(name = "Wallet", description = "钱包管理")
@RequiredArgsConstructor
@Validated
@Slf4j
public class WalletController {

    private final WithdrawalInstructionsService withdrawalInstructionsService;

    @GetMapping("/withdraw/instructions")
    public Result<String> getWithdrawalInstructions(@RequestParam @Min(1) @Max(2) Integer accountType) {
        if (SecurityUserUtil.currentUserIdOrNull() == null) {
            return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
        }
        return Result.success(withdrawalInstructionsService.getInstructions(accountType));
    }

    @GetMapping("/withdraw/instructions/popup")
    public Result<WithdrawalInstructionsPopupDTO> getWithdrawalPopup(@RequestParam @Min(1) @Max(2) Integer accountType) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
        return Result.success(withdrawalInstructionsService.getPopup(userId, accountType));
    }

    @PostMapping("/withdraw/instructions/shown")
    public Result<Void> markWithdrawalPopupShown(@Valid @RequestBody WithdrawalInstructionsShownDTO request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
        withdrawalInstructionsService.markShown(userId, request.getAccountType());
        return Result.success(null);
    }

    private final WalletService walletService;
    private final WechatWithdrawService wechatWithdrawService;
    private final DouhongPaymentService douhongPaymentService;
    private final CommissionService commissionService;
    private final com.example.ht.sms.service.SmsService smsService;
    
    @PostMapping("/balance/sync")
    @Operation(summary = "同步当前用户汇付余额")
    public Result<Boolean> syncBalance() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
        }
        walletService.syncHuifuAccountBalance(userId);
        return Result.success(true);
    }

    /**
     * 获取钱包概览信息
     */
    @GetMapping("/overview")
    @Operation(summary = "获取钱包概览信息")
    public Result<WalletOverviewDTO> getWalletOverview() {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }

            WalletOverviewDTO overview = walletService.getWalletOverview(userId);

            // 添加佣金余额信息（从佣金系统获取）
            try {
                CommissionSummaryDTO commissionSummary = commissionService.getCommissionSummary(userId);
                if (commissionSummary.getAvailableBalance() != null) {
                    overview.setCommissionBalance(commissionSummary.getAvailableBalance());
                }
                if (commissionSummary.getPendingCommission() != null) {
                    overview.setPendingCommission(commissionSummary.getPendingCommission());
                }
            } catch (Exception e) {
                log.warn("获取佣金余额失败，用户ID: {}", userId, e);
                // 不影响主流程，继续返回其他数据
            }

            return Result.success(overview);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("获取钱包概览失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取钱包概览失败");
        }
    }
    
    /**
     * 获取交易记录列表（简单查询）
     */
    @GetMapping("/transactions")
    @Operation(summary = "获取交易记录列表")
    public Result<List<TransactionRecordDTO>> getTransactionRecords(
            @Parameter(description = "账户类型：1-自营账户，2-佣金账户") @RequestParam(defaultValue = "0") @Min(0) @Max(2) Integer accountType,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(100) Integer size) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            List<TransactionRecordDTO> records = walletService.getTransactionRecords(userId, accountType, null, page, size);
            return Result.success(records);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("获取交易记录失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取交易记录失败");
        }
    }
    
    /**
     * 高级交易记录查询（分页 + 筛选）
     */
    @PostMapping("/transactions/search")
    @Operation(summary = "高级交易记录查询")
    public Result<PagedTransactionRecordsDTO> searchTransactionRecords(@Valid @RequestBody TransactionRecordQueryDTO queryDTO) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            // 确保查询的是当前用户的数据
            queryDTO.setUserId(userId);
            
            PagedTransactionRecordsDTO result = walletService.getTransactionRecordsAdvanced(queryDTO);
            return Result.success(result);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("高级交易记录查询失败", e);
            return Result.error(ErrorCode.ERROR.code(), "交易记录查询失败");
        }
    }
    
    /**
     * 获取交易统计信息
     */
    @GetMapping("/transactions/statistics")
    @Operation(summary = "获取交易统计信息")
    public Result<TransactionStatisticsDTO> getTransactionStatistics(
            @Parameter(description = "账户类型") @RequestParam(required = false) Integer accountType,
            @Parameter(description = "开始时间") @RequestParam(required = false) String startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endTime) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            TransactionStatisticsDTO statistics = walletService.getTransactionStatistics(userId, accountType, startTime, endTime);
            return Result.success(statistics);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("获取交易统计失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取交易统计失败");
        }
    }
    
    /**
     * 导出交易记录
     */
    @PostMapping("/transactions/export")
    public ResponseEntity<byte[]> exportTransactionRecords(@Valid @RequestBody TransactionRecordQueryDTO queryDTO) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        // 用户端不得指定其他用户的数据范围。
        queryDTO.setUserId(userId);
        byte[] excelData = walletService.exportTransactionRecords(queryDTO);
        
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=transaction_records.csv")
                .header(HttpHeaders.CONTENT_TYPE, "application/octet-stream")
                .body(excelData);
    }
    
    /**
     * 获取交易记录详情
     */
    @GetMapping("/transactions/detail/{userId}/{recordId}")
    public TransactionRecordDTO getTransactionRecordDetail(@PathVariable("userId") Long ignoredUserId,
                                                            @PathVariable Long recordId) {
        Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
        if (currentUserId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        // 保留 userId 路径参数以兼容现有客户端，但实际查询始终使用登录用户。
        return walletService.getTransactionRecordDetail(currentUserId, recordId);
    }

    @GetMapping("/transactions/detail/{recordId}")
    public Result<TransactionRecordDTO> getCurrentUserTransactionDetail(@PathVariable Long recordId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
        try {
            return Result.success(walletService.getTransactionRecordDetail(userId, recordId));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @GetMapping("/transactions/fee/detail/{paymentOrderId}")
    public Result<TransactionRecordDTO> getCurrentUserFeeDetail(@PathVariable Long paymentOrderId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
        try {
            return Result.success(walletService.getSelfIncomeFeeDetail(userId, paymentOrderId));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }
    
    
    /**
     * 申请提现
     */
    @PostMapping("/withdraw")
    @Operation(summary = "申请提现")
    public Result<String> applyWithdraw(@Valid @RequestBody WithdrawRequestDTO request) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            // 确保提现申请的是当前用户
            request.setUserId(userId);
            
            String withdrawNo = walletService.applyWithdraw(request);
            return Result.success(withdrawNo);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("申请提现失败", e);
            return Result.error(ErrorCode.ERROR.code(), "申请提现失败");
        }
    }
    
    /**
     * 申请充值
     */
    @PostMapping("/recharge")
    @Operation(summary = "申请充值")
    public Result<String> applyRecharge(@Valid @RequestBody RechargeRequestDTO request) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            // 确保充值申请的是当前用户
            request.setUserId(userId);
            
            String rechargeNo = walletService.applyRecharge(request);
            return Result.success(rechargeNo);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("申请充值失败", e);
            return Result.error(ErrorCode.ERROR.code(), "申请充值失败");
        }
    }
    
    /**
     * 获取银行卡列表
     */
    @GetMapping("/bankcards")
    @Operation(summary = "获取银行卡列表")
    public Result<List<BankCardDTO>> getBankCards() {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            List<BankCardDTO> bankCards = walletService.getBankCardDTOs(userId);
            return Result.success(bankCards);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("获取银行卡列表失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取银行卡列表失败");
        }
    }
    
    /**
     * 添加银行卡
     */
    @PostMapping("/bankcard")
    @Operation(summary = "添加银行卡")
    public Result<Long> addBankCard(@Valid @RequestBody BankCardAddDTO addDTO) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            addDTO.setUserId(userId);
            Long cardId = walletService.addBankCardWithValidation(addDTO);
            return Result.success(cardId);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("添加银行卡失败", e);
            return Result.error(ErrorCode.ERROR.code(), "添加银行卡失败");
        }
    }
    
    /**
     * 设置默认银行卡
     */
    @PutMapping("/bankcard/{cardId}/default")
    @Operation(summary = "设置默认银行卡")
    public Result<Void> setDefaultBankCard(@Parameter(description = "银行卡ID") @PathVariable @NotNull Long cardId) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            walletService.setDefaultBankCard(userId, cardId);
            return Result.success();
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("设置默认银行卡失败", e);
            return Result.error(ErrorCode.ERROR.code(), "设置默认银行卡失败");
        }
    }
    
    /**
     * 删除银行卡
     */
    @DeleteMapping("/bankcard/{cardId}")
    @Operation(summary = "删除银行卡")
    public Result<Void> deleteBankCard(@Parameter(description = "银行卡ID") @PathVariable @NotNull Long cardId) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }

            walletService.deleteBankCard(userId, cardId);
            return Result.success();
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("删除银行卡失败", e);
            return Result.error(ErrorCode.ERROR.code(), "删除银行卡失败");
        }
    }

    /**
     * 发送银行卡绑定短信验证码
     */
    @PostMapping("/bankcard/sendSms")
    @Operation(summary = "发送银行卡绑定短信验证码")
    public Result<Void> sendBankCardSms(@Valid @RequestBody SendSmsRequestDTO request) {
        try {
            log.info("[银行卡短信] 发送验证码到手机号: {}", request.getPhone());

            // 验证手机号格式
            if (!request.getPhone().matches("^1[3-9]\\d{9}$")) {
                return Result.error(ErrorCode.BAD_REQUEST.code(), "手机号格式不正确");
            }

            // 发送验证码 (使用 BIND_BANKCARD 类型，由短信服务统一处理限流)
            boolean success = smsService.sendVerifyCode(request.getPhone(), "BIND_BANKCARD");

            if (success) {
                log.info("[银行卡短信] 验证码发送成功，手机号: {}", request.getPhone());
                return Result.success();
            } else {
                log.warn("[银行卡短信] 验证码发送失败，手机号: {}", request.getPhone());
                return Result.error(ErrorCode.ERROR.code(), "验证码发送失败，请稍后重试");
            }
        } catch (BusinessException e) {
            log.error("[银行卡短信] 业务异常，手机号: {}, 错误: {}", request.getPhone(), e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("[银行卡短信] 发送验证码异常", e);
            return Result.error(ErrorCode.ERROR.code(), "验证码发送失败");
        }
    }

    // ================== 提现状态机相关接口 ==================
    
    /**
     * 获取用户提现记录列表
     */
    @GetMapping("/withdraw/records")
    @Operation(summary = "获取提现记录列表")
    public Result<List<WithdrawRecordDTO>> getWithdrawRecords(
            @Parameter(description = "状态筛选") @RequestParam(required = false) Integer status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") @Min(1) @Max(100) Integer size) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            List<WithdrawRecordDTO> records = walletService.getWithdrawRecords(userId, status, page, size);
            return Result.success(records);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("获取提现记录失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取提现记录失败");
        }
    }
    
    /**
     * 根据提现单号获取提现记录详情
     */
    @GetMapping("/withdraw/detail/{withdrawNo}")
    @Operation(summary = "获取提现记录详情")
    public Result<WithdrawRecord> getWithdrawByNo(@Parameter(description = "提现单号") @PathVariable @NotBlank String withdrawNo) {
        try {
            WithdrawRecord record = walletService.getWithdrawByNo(withdrawNo);
            if (record == null) {
                return Result.error(ErrorCode.WITHDRAW_NOT_FOUND.code(), ErrorCode.WITHDRAW_NOT_FOUND.msg());
            }
            
            // 权限检查：只能查看自己的提现记录
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            if (!record.getUserId().equals(userId)) {
                return Result.error(ErrorCode.WITHDRAW_ACCESS_DENIED.code(), ErrorCode.WITHDRAW_ACCESS_DENIED.msg());
            }
            
            return Result.success(record);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("获取提现记录详情失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取提现记录详情失败");
        }
    }

    /**
     * 根据ID获取提现记录详情
     */
    @GetMapping("/withdraw/detail/id/{id}")
    @Operation(summary = "根据ID获取提现记录详情")
    public Result<WithdrawRecordDTO> getWithdrawById(@Parameter(description = "提现记录ID") @PathVariable Long id) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }

            WithdrawRecordDTO record = walletService.getWithdrawDetailById(id, userId);
            if (record == null) {
                return Result.error(ErrorCode.WITHDRAW_NOT_FOUND.code(), ErrorCode.WITHDRAW_NOT_FOUND.msg());
            }

            return Result.success(record);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("获取提现记录详情失败", e);
            return Result.error(ErrorCode.ERROR.code(), "获取提现记录详情失败");
        }
    }

    /**
     * 取消提现申请
     */
    @PutMapping("/withdraw/{withdrawNo}/cancel")
    @Operation(summary = "取消提现申请")
    public Result<Boolean> cancelWithdraw(@Parameter(description = "提现单号") @PathVariable @NotBlank String withdrawNo) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            boolean success = walletService.cancelWithdraw(userId, withdrawNo);
            return Result.success(success);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("取消提现失败", e);
            return Result.error(ErrorCode.ERROR.code(), "取消提现失败");
        }
    }
    
    /**
     * 检查用户今日提现限额
     */
    @GetMapping("/withdraw/limit-check")
    @Operation(summary = "检查提现限额")
    public Result<Boolean> checkDailyWithdrawLimit(@Parameter(description = "提现金额") @RequestParam @DecimalMin("0.01") BigDecimal amount) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }
            
            boolean canWithdraw = walletService.checkDailyWithdrawLimit(userId, amount);
            return Result.success(canWithdraw);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("检查提现限额失败", e);
            return Result.error(ErrorCode.ERROR.code(), "检查提现限额失败");
        }
    }
    
    /**
     * 计算提现手续费
     */
    @GetMapping("/withdraw/fee-calculation")
    @Operation(summary = "计算提现手续费")
    public Result<BigDecimal> calculateWithdrawFee(@Parameter(description = "提现金额") @RequestParam @DecimalMin("0.01") BigDecimal amount) {
        try {
            BigDecimal fee = walletService.calculateWithdrawFee(amount);
            return Result.success(fee);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("计算提现手续费失败", e);
            return Result.error(ErrorCode.ERROR.code(), "计算提现手续费失败");
        }
    }

    // ================== 微信零钱提现相关接口 ==================

    /**
     * 微信零钱提现
     */
    @PostMapping("/wechat/withdraw")
    @Operation(summary = "微信零钱提现")
    public Result<WechatWithdrawResponseDTO> wechatWithdraw(@Valid @RequestBody WechatWithdrawRequestDTO requestDTO) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }

            log.info("用户 {} 申请微信零钱提现，金额: {}", userId, requestDTO.getAmount());

            WechatWithdrawResponseDTO response = wechatWithdrawService.applyWechatWithdraw(userId, requestDTO);
            return Result.success(response);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("微信零钱提现失败", e);
            return Result.error(ErrorCode.ERROR.code(), "微信零钱提现失败: " + e.getMessage());
        }
    }

    /**
     * 查询微信提现状态
     */
    @GetMapping("/wechat/withdraw/status")
    @Operation(summary = "查询微信提现状态")
    public Result<WechatWithdrawResponseDTO> queryWithdrawStatus(
            @Parameter(description = "提现单号") @RequestParam @NotBlank String withdrawNo) {
        try {
            WechatWithdrawResponseDTO response = wechatWithdrawService.queryWithdrawStatus(withdrawNo);
            return Result.success(response);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("查询微信提现状态失败", e);
            return Result.error(ErrorCode.ERROR.code(), "查询提现状态失败");
        }
    }

    /**
     * 微信提现回调（无需鉴权）
     */
    @PostMapping("/wechat/withdraw/callback")
    @Operation(summary = "微信提现回调")
    public String wechatWithdrawCallback(@RequestBody String callbackData) {
        log.info("收到微信提现回调");
        try {
            boolean success = wechatWithdrawService.handleWechatWithdrawCallback(callbackData);
            return success ? "SUCCESS" : "FAIL";
        } catch (Exception e) {
            log.error("处理微信提现回调失败", e);
            return "FAIL";
        }
    }

    // ================== 斗洪支付充值相关接口 ==================

    /**
     * 斗洪支付充值
     */
    @PostMapping("/douhong/recharge")
    @Operation(summary = "斗洪支付充值")
    public Result<DouhongRechargeResponseDTO> douhongRecharge(@Valid @RequestBody DouhongRechargeRequestDTO requestDTO) {
        try {
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.msg());
            }

            log.info("用户 {} 申请斗洪支付充值，金额: {}", userId, requestDTO.getAmount());

            DouhongRechargeResponseDTO response = douhongPaymentService.createRechargeOrder(userId, requestDTO);
            return Result.success(response);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("斗洪支付充值失败", e);
            return Result.error(ErrorCode.ERROR.code(), "创建充值订单失败: " + e.getMessage());
        }
    }

    /**
     * 查询充值状态
     */
    @GetMapping("/douhong/recharge/status")
    @Operation(summary = "查询充值状态")
    public Result<DouhongRechargeResponseDTO> queryRechargeStatus(
            @Parameter(description = "充值单号") @RequestParam @NotBlank String rechargeNo) {
        try {
            DouhongRechargeResponseDTO response = douhongPaymentService.queryOrderStatus(rechargeNo);
            return Result.success(response);
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("查询充值状态失败", e);
            return Result.error(ErrorCode.ERROR.code(), "查询充值状态失败");
        }
    }

    /**
     * 斗洪支付回调（无需鉴权）
     */
    @PostMapping("/douhong/callback")
    @Operation(summary = "斗洪支付回调")
    public String douhongCallback(@RequestBody String callbackData) {
        log.info("收到斗洪支付回调");
        try {
            boolean success = douhongPaymentService.handleDouhongCallback(callbackData);
            return success ? "SUCCESS" : "FAIL";
        } catch (Exception e) {
            log.error("处理斗洪支付回调失败", e);
            return "FAIL";
        }
    }
}
