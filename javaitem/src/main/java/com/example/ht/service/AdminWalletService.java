package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.AdminWalletDTO;
import com.example.ht.dto.TransactionRecordQueryDTO;

import java.util.Map;
import java.util.List;

/**
 * 管理后台钱包财务管理服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface AdminWalletService {

    /**
     * 获取钱包财务概览统计
     * 
     * @return 财务概览数据
     */
    Map<String, Object> getWalletOverview();

    /**
     * 获取钱包账户统计
     * 
     * @return 账户统计数据
     */
    Map<String, Object> getWalletAccountStatistics();

    /**
     * 分页查询钱包账户列表
     * 
     * @param queryDTO 查询条件
     * @return 钱包账户列表
     */
    PageResult<AdminWalletDTO.AdminWalletAccountDTO> getWalletAccountList(AdminWalletDTO.AdminWalletAccountQueryDTO queryDTO);

    /**
     * 查询钱包账户详情
     * 
     * @param accountId 账户ID
     * @return 钱包账户详情
     */
    AdminWalletDTO.AdminWalletAccountDTO getWalletAccountDetail(Long accountId);

    /**
     * 分页查询交易记录
     * 
     * @param queryDTO 查询条件
     * @return 交易记录列表
     */
    PageResult<TransactionRecordQueryDTO> getTransactionRecordList(AdminWalletDTO.AdminTransactionRecordQueryDTO queryDTO);

    /**
     * 查询交易记录详情
     * 
     * @param recordId 记录ID
     * @return 交易记录详情
     */
    AdminWalletDTO.AdminTransactionRecordDTO getTransactionRecordDetail(Long recordId);

    /**
     * 获取交易统计数据
     * 
     * @param days 统计天数
     * @return 交易统计数据
     */
    Map<String, Object> getTransactionStatistics(int days);

    /**
     * 分页查询提现记录
     * 
     * @param queryDTO 查询条件
     * @return 提现记录列表
     */
    PageResult<AdminWalletDTO.AdminWithdrawRecordDTO> getWithdrawRecordList(AdminWalletDTO.AdminWithdrawRecordQueryDTO queryDTO);

    /**
     * 查询提现记录详情
     * 
     * @param withdrawId 提现记录ID
     * @return 提现记录详情
     */
    AdminWalletDTO.AdminWithdrawRecordDTO getWithdrawRecordDetail(Long withdrawId);

    /**
     * 审核提现申请
     * 
     * @param withdrawId 提现记录ID
     * @param reviewDTO 审核信息
     * @return 是否成功
     */
    boolean reviewWithdrawRequest(Long withdrawId, AdminWalletDTO.AdminWithdrawReviewDTO reviewDTO);

    /**
     * 批量审核提现申请
     * 
     * @param batchReviewDTO 批量审核信息
     * @return 审核结果
     */
    Map<String, Object> batchReviewWithdrawRequests(AdminWalletDTO.AdminWithdrawBatchReviewDTO batchReviewDTO);

    /**
     * 获取提现统计数据
     * 
     * @return 提现统计数据
     */
    Map<String, Object> getWithdrawStatistics();

    /**
     * 分页查询银行卡列表
     * 
     * @param queryDTO 查询条件
     * @return 银行卡列表
     */
    PageResult<AdminWalletDTO.AdminBankCardDTO> getBankCardList(AdminWalletDTO.AdminBankCardQueryDTO queryDTO);

    /**
     * 查询银行卡详情
     * 
     * @param cardId 银行卡ID
     * @return 银行卡详情
     */
    AdminWalletDTO.AdminBankCardDTO getBankCardDetail(Long cardId);

    /**
     * 更新银行卡状态
     * 
     * @param cardId 银行卡ID
     * @param updateDTO 更新信息
     * @return 是否成功
     */
    boolean updateBankCardStatus(Long cardId, AdminWalletDTO.AdminBankCardUpdateDTO updateDTO);

    /**
     * 获取资金流水报表
     * 
     * @param reportDTO 报表查询条件
     * @return 资金流水报表
     */
    AdminWalletDTO.AdminFinancialReportDTO getFinancialReport(AdminWalletDTO.AdminFinancialReportQueryDTO reportDTO);

    /**
     * 获取钱包余额变化趋势
     * 
     * @param days 统计天数
     * @return 余额趋势数据
     */
    Map<String, Object> getWalletBalanceTrend(int days);

    /**
     * 手动调整钱包余额
     * 
     * @param adjustDTO 调整信息
     * @return 是否成功
     */
    boolean adjustWalletBalance(AdminWalletDTO.AdminWalletAdjustDTO adjustDTO);

    /**
     * 冻结/解冻钱包账户
     * 
     * @param accountId 账户ID
     * @param freezeDTO 冻结信息
     * @return 是否成功
     */
    boolean freezeWalletAccount(Long accountId, AdminWalletDTO.AdminWalletFreezeDTO freezeDTO);

    /**
     * 获取风险监控数据
     * 
     * @return 风险监控数据
     */
    Map<String, Object> getRiskMonitoringData();

    /**
     * 获取异常交易列表
     * 
     * @param queryDTO 查询条件
     * @return 异常交易列表
     */
    PageResult<AdminWalletDTO.AdminAbnormalTransactionDTO> getAbnormalTransactionList(AdminWalletDTO.AdminAbnormalTransactionQueryDTO queryDTO);

    /**
     * 处理异常交易
     * 
     * @param transactionId 交易ID
     * @param handleDTO 处理信息
     * @return 是否成功
     */
    boolean handleAbnormalTransaction(Long transactionId, AdminWalletDTO.AdminAbnormalTransactionHandleDTO handleDTO);

    /**
     * 导出财务数据
     * 
     * @param exportDTO 导出条件
     * @return 导出文件路径
     */
    String exportFinancialData(AdminWalletDTO.AdminFinancialExportDTO exportDTO);

    /**
     * 确认银行转账
     * 
     * @param withdrawId 提现记录ID
     * @param transferDTO 转账信息
     * @return 是否成功
     */
    boolean confirmWithdrawTransfer(Long withdrawId, com.example.ht.dto.AdminWithdrawTransferDTO transferDTO);

    /**
     * 批量确认银行转账
     * 
     * @param batchTransferDTO 批量转账信息
     * @return 处理结果
     */
    Map<String, Object> batchConfirmWithdrawTransfer(com.example.ht.dto.AdminWithdrawBatchTransferDTO batchTransferDTO);
}