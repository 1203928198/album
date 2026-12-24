package com.example.ht.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.AdminWalletDTO.*;
import com.example.ht.dto.AdminWithdrawBatchTransferDTO;
import com.example.ht.dto.AdminWithdrawTransferDTO;
import com.example.ht.dto.TransactionRecordQueryDTO;
import com.example.ht.security.PermissionService;
import com.example.ht.service.AdminWalletService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 管理后台钱包财务管理Controller
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/wallet")
@Tag(name = "管理后台-钱包财务管理", description = "管理后台钱包财务管理相关接口")
@Slf4j
public class AdminWalletController {

    @Autowired
    private AdminWalletService adminWalletService;

    @Autowired
    private AdminPermissionUtil adminPermissionUtil;

    // ==================== 财务概览与统计 ====================

    @GetMapping("/overview")
    @Operation(summary = "获取钱包财务概览", description = "获取钱包财务概览统计数据")
    public Result<Map<String, Object>> getWalletOverview() {
        adminPermissionUtil.checkAdminPermission("钱包财务概览查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询钱包财务概览");
        
        Map<String, Object> result = adminWalletService.getWalletOverview();
        
        return Result.success(result);
    }

    @GetMapping("/account/statistics")
    @Operation(summary = "获取钱包账户统计", description = "获取钱包账户统计数据")
    public Result<Map<String, Object>> getWalletAccountStatistics() {
        adminPermissionUtil.checkAdminPermission("钱包账户统计查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询钱包账户统计");
        
        Map<String, Object> result = adminWalletService.getWalletAccountStatistics();
        
        return Result.success(result);
    }

    // ==================== 钱包账户管理 ====================

    @GetMapping("/account/list")
    @Operation(summary = "分页查询钱包账户列表", description = "管理员查询钱包账户列表，支持多条件筛选")
    public Result<PageResult<AdminWalletAccountDTO>> getWalletAccountList(AdminWalletAccountQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("钱包账户列表查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询钱包账户列表: {}", queryDTO);
        
        PageResult<AdminWalletAccountDTO> result = adminWalletService.getWalletAccountList(queryDTO);
        
        return Result.success(result);
    }

    @GetMapping("/account/{accountId}")
    @Operation(summary = "查询钱包账户详情", description = "根据账户ID查询钱包账户详细信息")
    public Result<AdminWalletAccountDTO> getWalletAccountDetail(
            @Parameter(description = "账户ID") @PathVariable Long accountId) {
        adminPermissionUtil.checkAdminPermission("钱包账户详情查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询钱包账户详情: accountId={}", accountId);
        
        AdminWalletAccountDTO result = adminWalletService.getWalletAccountDetail(accountId);
        
        return Result.success(result);
    }

    @PostMapping("/account/{accountId}/adjust")
    @Operation(summary = "手动调整钱包余额", description = "管理员手动调整钱包账户余额")
    public Result<Boolean> adjustWalletBalance(
            @Parameter(description = "账户ID") @PathVariable Long accountId,
            @Validated @RequestBody AdminWalletAdjustDTO adjustDTO) {
        adminPermissionUtil.checkAdminPermission("钱包余额调整", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台调整钱包余额: accountId={}, adjustDTO={}", accountId, adjustDTO);
        
        adjustDTO.setAccountId(accountId);
        boolean success = adminWalletService.adjustWalletBalance(adjustDTO);
        
        return Result.success(success);
    }

    @PostMapping("/account/{accountId}/freeze")
    @Operation(summary = "冻结/解冻钱包账户", description = "管理员冻结或解冻钱包账户")
    public Result<Boolean> freezeWalletAccount(
            @Parameter(description = "账户ID") @PathVariable Long accountId,
            @Validated @RequestBody AdminWalletFreezeDTO freezeDTO) {
        adminPermissionUtil.checkAdminPermission("钱包账户冻结管理", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台冻结/解冻钱包账户: accountId={}, freezeDTO={}", accountId, freezeDTO);
        
        boolean success = adminWalletService.freezeWalletAccount(accountId, freezeDTO);
        
        return Result.success(success);
    }

    // ==================== 交易记录管理 ====================

    @GetMapping("/transaction/list")
    @Operation(summary = "分页查询交易记录列表", description = "管理员查询交易记录列表，支持多条件筛选")
    public Result<PageResult<TransactionRecordQueryDTO>> getTransactionRecordList(AdminTransactionRecordQueryDTO queryDTO) {
//        adminPermissionUtil.checkAdminPermission("交易记录列表查询");
        log.info("管理后台查询交易记录列表: {}", queryDTO);
        
        PageResult<TransactionRecordQueryDTO> result = adminWalletService.getTransactionRecordList(queryDTO);
        
        return Result.success(result);
    }

    @GetMapping("/transaction/{recordId}")
    @Operation(summary = "查询交易记录详情", description = "根据记录ID查询交易记录详细信息")
    public Result<AdminTransactionRecordDTO> getTransactionRecordDetail(
            @Parameter(description = "交易记录ID") @PathVariable Long recordId) {
        adminPermissionUtil.checkAdminPermission("交易记录详情查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询交易记录详情: recordId={}", recordId);
        
        AdminTransactionRecordDTO result = adminWalletService.getTransactionRecordDetail(recordId);
        
        return Result.success(result);
    }

    @GetMapping("/transaction/statistics")
    @Operation(summary = "获取交易统计数据", description = "获取指定天数内的交易统计数据")
    public Result<Map<String, Object>> getTransactionStatistics(
            @Parameter(description = "统计天数，默认30天") @RequestParam(defaultValue = "30") int days) {
        adminPermissionUtil.checkAdminPermission("交易统计查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询交易统计数据: days={}", days);
        
        Map<String, Object> result = adminWalletService.getTransactionStatistics(days);
        
        return Result.success(result);
    }

    // ==================== 提现管理 ====================

    @GetMapping("/withdraw/list")
    @Operation(summary = "分页查询提现记录列表", description = "管理员查询提现记录列表，支持多条件筛选")
    public Result<PageResult<AdminWithdrawRecordDTO>> getWithdrawRecordList(AdminWithdrawRecordQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("提现记录列表查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询提现记录列表: {}", queryDTO);
        
        PageResult<AdminWithdrawRecordDTO> result = adminWalletService.getWithdrawRecordList(queryDTO);
        
        return Result.success(result);
    }

    @GetMapping("/withdraw/{withdrawId}")
    @Operation(summary = "查询提现记录详情", description = "根据提现ID查询提现记录详细信息")
    public Result<AdminWithdrawRecordDTO> getWithdrawRecordDetail(
            @Parameter(description = "提现记录ID") @PathVariable Long withdrawId) {
        adminPermissionUtil.checkAdminPermission("提现记录详情查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询提现记录详情: withdrawId={}", withdrawId);
        
        AdminWithdrawRecordDTO result = adminWalletService.getWithdrawRecordDetail(withdrawId);
        
        return Result.success(result);
    }

    @PostMapping("/withdraw/{withdrawId}/review")
    @Operation(summary = "审核提现申请", description = "管理员审核提现申请（通过/拒绝）")
    public Result<Boolean> reviewWithdrawRequest(
            @Parameter(description = "提现记录ID") @PathVariable Long withdrawId,
            @Validated @RequestBody AdminWithdrawReviewDTO reviewDTO) {
        adminPermissionUtil.checkAdminPermission("提现审核管理", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台审核提现申请: withdrawId={}, reviewDTO={}", withdrawId, reviewDTO);
        
        boolean success = adminWalletService.reviewWithdrawRequest(withdrawId, reviewDTO);
        
        return Result.success(success);
    }

    @PostMapping("/withdraw/batch-review")
    @Operation(summary = "批量审核提现申请", description = "管理员批量审核提现申请")
    public Result<Map<String, Object>> batchReviewWithdrawRequests(
            @Validated @RequestBody AdminWithdrawBatchReviewDTO batchReviewDTO) {
        adminPermissionUtil.checkAdminPermission("提现批量审核管理", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台批量审核提现申请: {}", batchReviewDTO);
        
        Map<String, Object> result = adminWalletService.batchReviewWithdrawRequests(batchReviewDTO);
        
        return Result.success(result);
    }

    @PostMapping("/withdraw/{withdrawId}/transfer")
    @Operation(summary = "确认银行转账", description = "管理员确认银行转账完成")
    public Result<Boolean> confirmWithdrawTransfer(
            @Parameter(description = "提现记录ID") @PathVariable Long withdrawId,
            @Validated @RequestBody AdminWithdrawTransferDTO transferDTO) {
        adminPermissionUtil.checkAdminPermission("提现转账管理", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台确认银行转账: withdrawId={}, transferDTO={}", withdrawId, transferDTO);
        
        boolean success = adminWalletService.confirmWithdrawTransfer(withdrawId, transferDTO);
        
        return Result.success(success);
    }

    @PostMapping("/withdraw/batch-transfer")
    @Operation(summary = "批量确认银行转账", description = "管理员批量确认银行转账")
    public Result<Map<String, Object>> batchConfirmWithdrawTransfer(
            @Validated @RequestBody AdminWithdrawBatchTransferDTO batchTransferDTO) {
        adminPermissionUtil.checkAdminPermission("提现批量转账管理", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台批量确认银行转账: {}", batchTransferDTO);
        
        Map<String, Object> result = adminWalletService.batchConfirmWithdrawTransfer(batchTransferDTO);
        
        return Result.success(result);
    }

    @GetMapping("/withdraw/statistics")
    @Operation(summary = "获取提现统计数据", description = "获取提现统计数据")
    public Result<Map<String, Object>> getWithdrawStatistics() {
        adminPermissionUtil.checkAdminPermission("提现统计查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询提现统计数据");
        
        Map<String, Object> result = adminWalletService.getWithdrawStatistics();
        
        return Result.success(result);
    }

    // ==================== 银行卡管理 ====================

    @GetMapping("/bankcard/list")
    @Operation(summary = "分页查询银行卡列表", description = "管理员查询银行卡列表，支持多条件筛选")
    public Result<PageResult<AdminBankCardDTO>> getBankCardList(AdminBankCardQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("银行卡列表查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询银行卡列表: {}", queryDTO);
        
        PageResult<AdminBankCardDTO> result = adminWalletService.getBankCardList(queryDTO);
        
        return Result.success(result);
    }

    @GetMapping("/bankcard/{cardId}")
    @Operation(summary = "查询银行卡详情", description = "根据银行卡ID查询详细信息")
    public Result<AdminBankCardDTO> getBankCardDetail(
            @Parameter(description = "银行卡ID") @PathVariable Long cardId) {
        adminPermissionUtil.checkAdminPermission("银行卡详情查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询银行卡详情: cardId={}", cardId);
        
        AdminBankCardDTO result = adminWalletService.getBankCardDetail(cardId);
        
        return Result.success(result);
    }

    @PutMapping("/bankcard/{cardId}/status")
    @Operation(summary = "更新银行卡状态", description = "管理员更新银行卡状态（正常/冻结）")
    public Result<Boolean> updateBankCardStatus(
            @Parameter(description = "银行卡ID") @PathVariable Long cardId,
            @Validated @RequestBody AdminBankCardUpdateDTO updateDTO) {
        adminPermissionUtil.checkAdminPermission("银行卡状态管理", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台更新银行卡状态: cardId={}, updateDTO={}", cardId, updateDTO);
        
        boolean success = adminWalletService.updateBankCardStatus(cardId, updateDTO);
        
        return Result.success(success);
    }

    // ==================== 报表与分析 ====================

    @GetMapping("/report/financial")
    @Operation(summary = "获取资金流水报表", description = "获取资金流水报表")
    public Result<AdminFinancialReportDTO> getFinancialReport(AdminFinancialReportQueryDTO reportDTO) {
        adminPermissionUtil.checkAdminPermission("财务报表查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询资金流水报表: {}", reportDTO);
        
        AdminFinancialReportDTO result = adminWalletService.getFinancialReport(reportDTO);
        
        return Result.success(result);
    }

    @GetMapping("/trend/balance")
    @Operation(summary = "获取钱包余额变化趋势", description = "获取指定天数内的钱包余额变化趋势")
    public Result<Map<String, Object>> getWalletBalanceTrend(
            @Parameter(description = "统计天数，默认7天") @RequestParam(defaultValue = "7") int days) {
        adminPermissionUtil.checkAdminPermission("余额趋势查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询钱包余额变化趋势: days={}", days);
        
        Map<String, Object> result = adminWalletService.getWalletBalanceTrend(days);
        
        return Result.success(result);
    }

    // ==================== 风险监控 ====================

    @GetMapping("/risk/monitoring")
    @Operation(summary = "获取风险监控数据", description = "获取钱包风险监控数据")
    public Result<Map<String, Object>> getRiskMonitoringData() {
        adminPermissionUtil.checkAdminPermission("风险监控查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询风险监控数据");
        
        Map<String, Object> result = adminWalletService.getRiskMonitoringData();
        
        return Result.success(result);
    }

    @GetMapping("/risk/abnormal-transactions")
    @Operation(summary = "获取异常交易列表", description = "分页查询异常交易列表")
    public Result<PageResult<AdminAbnormalTransactionDTO>> getAbnormalTransactionList(AdminAbnormalTransactionQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("异常交易查询", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台查询异常交易列表: {}", queryDTO);
        
        PageResult<AdminAbnormalTransactionDTO> result = adminWalletService.getAbnormalTransactionList(queryDTO);
        
        return Result.success(result);
    }

    @PostMapping("/risk/abnormal-transactions/{transactionId}/handle")
    @Operation(summary = "处理异常交易", description = "管理员处理异常交易")
    public Result<Boolean> handleAbnormalTransaction(
            @Parameter(description = "交易ID") @PathVariable Long transactionId,
            @Validated @RequestBody AdminAbnormalTransactionHandleDTO handleDTO) {
        adminPermissionUtil.checkAdminPermission("异常交易处理", PermissionService.PERM_FINANCE_TRANSACTIONS);
        log.info("管理后台处理异常交易: transactionId={}, handleDTO={}", transactionId, handleDTO);
        
        boolean success = adminWalletService.handleAbnormalTransaction(transactionId, handleDTO);
        
        return Result.success(success);
    }

    // ==================== 数据导出 ====================

    @PostMapping("/export")
    @Operation(summary = "导出财务数据", description = "导出财务数据到Excel或CSV文件")
    public Result<String> exportFinancialData(@Validated @RequestBody AdminFinancialExportDTO exportDTO) {
        adminPermissionUtil.checkAdminPermission("财务数据导出", PermissionService.PERM_DATA_EXPORT);
        log.info("管理后台导出财务数据: {}", exportDTO);
        
        String filePath = adminWalletService.exportFinancialData(exportDTO);
        
        return Result.success(filePath);
    }
}