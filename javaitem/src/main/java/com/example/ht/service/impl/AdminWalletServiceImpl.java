package com.example.ht.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.dto.AdminWalletDTO.*;
import com.example.ht.dto.AdminWithdrawTransferDTO;
import com.example.ht.dto.AdminWithdrawBatchTransferDTO;
import com.example.ht.dto.TransactionRecordQueryDTO;
import com.example.ht.entity.*;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.*;
import com.example.ht.service.AdminWalletService;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.util.MoneyUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 管理后台钱包财务管理服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Service
@Slf4j
public class AdminWalletServiceImpl implements AdminWalletService {

    @Autowired
    private WalletAccountMapper walletAccountMapper;
    
    @Autowired
    private TransactionRecordMapper transactionRecordMapper;
    
    @Autowired
    private WithdrawRecordMapper withdrawRecordMapper;
    
    @Autowired
    private BankCardMapper bankCardMapper;
    
    @Autowired
    private UserMapper userMapper;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public Map<String, Object> getWalletOverview() {
        log.info("管理后台查询钱包财务概览统计");
        
        Map<String, Object> result = new HashMap<>();
        
        // 总账户数
        long totalAccounts = walletAccountMapper.selectCount(null);
        
        // 活跃账户数（有余额的账户）
        long activeAccounts = walletAccountMapper.selectCount(
            new LambdaQueryWrapper<WalletAccount>().gt(WalletAccount::getBalanceCent, 0));
        
        // 资金总览
        BigDecimal totalBalance = BigDecimal.ZERO;
        BigDecimal totalFrozen = BigDecimal.ZERO;
        List<WalletAccount> accounts = walletAccountMapper.selectList(null);
        for (WalletAccount account : accounts) {
            totalBalance = totalBalance.add(MoneyUtils.centToYuan(account.getBalanceCent()));
            totalFrozen = totalFrozen.add(MoneyUtils.centToYuan(account.getFrozenAmountCent()));
        }
        
        // 今日交易统计
        LocalDateTime startOfDay = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        long todayTransactionCount = transactionRecordMapper.selectCount(
            new LambdaQueryWrapper<TransactionRecord>().ge(TransactionRecord::getCreateTime, startOfDay));
        
        // 待审核提现
        long pendingWithdraws = withdrawRecordMapper.selectCount(
            new LambdaQueryWrapper<WithdrawRecord>()
                .eq(WithdrawRecord::getAccountType, 1)
                .eq(WithdrawRecord::getStatus, 1)); // 1-申请中

        // 计算总提现金额（已完成的提现）
        List<WithdrawRecord> completedWithdraws = withdrawRecordMapper.selectList(
            new LambdaQueryWrapper<WithdrawRecord>()
                .eq(WithdrawRecord::getAccountType, 1)
                .eq(WithdrawRecord::getStatus, 5)); // 5-已完成
        long totalWithdrawAmount = completedWithdraws.stream()
                .mapToLong(record -> record.getAmountCent() != null ? record.getAmountCent() : 0L)
                .sum();

        // 计算已结算金额（审核通过+打款中+已完成的提现）
        List<WithdrawRecord> settledWithdraws = withdrawRecordMapper.selectList(
            new LambdaQueryWrapper<WithdrawRecord>()
                .eq(WithdrawRecord::getAccountType, 1)
                .in(WithdrawRecord::getStatus, Arrays.asList(2, 4, 5))); // 2-审核通过, 4-打款中, 5-已完成
        long totalSettledAmount = settledWithdraws.stream()
                .mapToLong(record -> record.getActualAmountCent() != null ? record.getActualAmountCent() : 0L)
                .sum();
        
        Map<String, Object> fundOverview = new HashMap<>();
        fundOverview.put("totalBalance", totalBalance);
        fundOverview.put("totalFrozen", totalFrozen);
        
        result.put("totalAccounts", totalAccounts);
        result.put("activeAccounts", activeAccounts);
        result.put("fundOverview", fundOverview);
        result.put("todayTransactionCount", todayTransactionCount);
        result.put("pendingWithdraws", pendingWithdraws);
        result.put("totalWithdrawAmount", totalWithdrawAmount / 100); // 转换为元
        result.put("totalSettledAmount", totalSettledAmount / 100); // 转换为元

        return result;
    }

    @Override
    public Map<String, Object> getWalletAccountStatistics() {
        log.info("管理后台查询钱包账户统计");
        
        Map<String, Object> result = new HashMap<>();
        
        // 按账户类型统计
        Map<Integer, Long> typeCount = new HashMap<>();
        typeCount.put(1, walletAccountMapper.selectCount(
            new LambdaQueryWrapper<WalletAccount>().eq(WalletAccount::getAccountType, 1)));
        typeCount.put(2, walletAccountMapper.selectCount(
            new LambdaQueryWrapper<WalletAccount>().eq(WalletAccount::getAccountType, 2)));
        
        result.put("typeStatistics", typeCount);
        
        return result;
    }

    // 其他方法的空实现，后续补充
    @Override
    public PageResult<AdminWalletAccountDTO> getWalletAccountList(AdminWalletAccountQueryDTO queryDTO) {
        // TODO: 实现分页查询钱包账户列表
        return new PageResult<>(Collections.emptyList(), 0L, queryDTO.getPage(), queryDTO.getSize());
    }

    @Override
    public AdminWalletAccountDTO getWalletAccountDetail(Long accountId) {
        // TODO: 实现查询钱包账户详情
        return new AdminWalletAccountDTO();
    }

    @Override
    public PageResult<TransactionRecordQueryDTO> getTransactionRecordList(AdminTransactionRecordQueryDTO queryDTO) {
        // TODO: 实现分页查询交易记录
        log.info("管理后台查询交易列表: {}", queryDTO);

        // 构建查询条件
        LambdaQueryWrapper<TransactionRecord> wrapper = new LambdaQueryWrapper<>();

        // 关键词搜索
        if (StringUtils.hasText(queryDTO.getKeyword())) {
            wrapper.and(w -> w.like(TransactionRecord::getOrderNo, queryDTO.getKeyword()));
//                    .or().like(TransactionRecord::getDescription, queryDTO.getKeyword())
//                    .or().like(TransactionRecord::getBarcode, queryDTO.getKeyword())
//                    .or().like(TransactionRecord::getProductCode, queryDTO.getKeyword()));
        }

        // 状态筛选
        if (queryDTO.getTransactionType() != null) {
            wrapper.eq(TransactionRecord::getStatus, queryDTO.getTransactionType());
        }

        // 创建者筛选
        if (queryDTO.getUserId() != null) {
            wrapper.eq(TransactionRecord::getUserId, queryDTO.getUserId());
        }

        // 时间范围
        if (StringUtils.hasText(queryDTO.getStartTime())) {
            wrapper.ge(TransactionRecord::getCreateTime, LocalDateTime.parse(queryDTO.getStartTime() + " 00:00:00", FORMATTER));
        }
        if (StringUtils.hasText(queryDTO.getEndTime())) {
            wrapper.le(TransactionRecord::getCreateTime, LocalDateTime.parse(queryDTO.getEndTime() + " 23:59:59", FORMATTER));
        }

        // 排序
        /*String sortField = queryDTO.getSortField();
        String sortDirection = queryDTO.getSortDirection();
        if ("create_time".equals(sortField)) {
            if ("asc".equals(sortDirection)) {
                wrapper.orderByAsc(TransactionRecord::getCreateTime);
            } else {
                wrapper.orderByDesc(TransactionRecord::getCreateTime);
            }
        } else if ("amount".equals(sortField)) {
            if ("asc".equals(sortDirection)) {
                wrapper.orderByAsc(TransactionRecord::getAmountCent);
            } else {
                wrapper.orderByDesc(TransactionRecord::getAmountCent);
            }
        } else {
            // 默认按创建时间倒序
            wrapper.orderByDesc(TransactionRecord::getCreateTime);
        }*/

        // 分页查询
        Page<TransactionRecord> page = new Page<>(queryDTO.getPage(), queryDTO.getSize());
        IPage<TransactionRecord> result = transactionRecordMapper.selectPage(page, wrapper);

        // 转换为DTO
        List<TransactionRecordQueryDTO> dtoList = new ArrayList<>();
        for (TransactionRecord transactionRecord : result.getRecords()) {
            TransactionRecordQueryDTO dto = convertToDTO(transactionRecord);
            dtoList.add(dto);
        }

        return new PageResult<>(dtoList, result.getTotal(), queryDTO.getPage(), queryDTO.getSize());
    }
    /**
     * 转换MerchantOnboard实体为AdminMerchantDTO
     */
    private TransactionRecordQueryDTO convertToDTO(TransactionRecord transactionRecord) {
        TransactionRecordQueryDTO dto = new TransactionRecordQueryDTO();
        BeanUtils.copyProperties(transactionRecord, dto);
        // 格式化时间
        /*if (transactionRecord.getCreateTime() != null) {
            dto.setCreateTime(FORMATTER.format(transactionRecord.getCreateTime()));
        }
        if (transactionRecord.getUpdateTime() != null) {
            dto.setUpdateTime(FORMATTER.format(transactionRecord.getUpdateTime()));
        }*/

        return dto;
    }

    @Override
    public AdminTransactionRecordDTO getTransactionRecordDetail(Long recordId) {
        // TODO: 实现查询交易记录详情
        return new AdminTransactionRecordDTO();
    }

    @Override
    public Map<String, Object> getTransactionStatistics(int days) {
        // TODO: 实现交易统计
        return new HashMap<>();
    }

    @Override
    public PageResult<AdminWithdrawRecordDTO> getWithdrawRecordList(AdminWithdrawRecordQueryDTO queryDTO) {
        // TODO: 实现分页查询提现记录
        return new PageResult<>(Collections.emptyList(), 0L, queryDTO.getPage(), queryDTO.getSize());
    }

    @Override
    public AdminWithdrawRecordDTO getWithdrawRecordDetail(Long withdrawId) {
        // TODO: 实现查询提现记录详情
        return new AdminWithdrawRecordDTO();
    }

    @Override
    public boolean reviewWithdrawRequest(Long withdrawId, AdminWithdrawReviewDTO reviewDTO) {
        // TODO: 实现审核提现申请
        return false;
    }

    @Override
    public Map<String, Object> batchReviewWithdrawRequests(AdminWithdrawBatchReviewDTO batchReviewDTO) {
        // TODO: 实现批量审核提现申请
        return new HashMap<>();
    }

    @Override
    public Map<String, Object> getWithdrawStatistics() {
        // TODO: 实现提现统计
        return new HashMap<>();
    }

    @Override
    public PageResult<AdminBankCardDTO> getBankCardList(AdminBankCardQueryDTO queryDTO) {
        // TODO: 实现分页查询银行卡列表
        return new PageResult<>(Collections.emptyList(), 0L, queryDTO.getPage(), queryDTO.getSize());
    }

    @Override
    public AdminBankCardDTO getBankCardDetail(Long cardId) {
        // TODO: 实现查询银行卡详情
        return new AdminBankCardDTO();
    }

    @Override
    public boolean updateBankCardStatus(Long cardId, AdminBankCardUpdateDTO updateDTO) {
        // TODO: 实现更新银行卡状态
        return false;
    }

    @Override
    public AdminFinancialReportDTO getFinancialReport(AdminFinancialReportQueryDTO reportDTO) {
        // TODO: 实现获取资金流水报表
        return new AdminFinancialReportDTO();
    }

    @Override
    public Map<String, Object> getWalletBalanceTrend(int days) {
        // TODO: 实现获取钱包余额变化趋势
        return new HashMap<>();
    }

    @Override
    public boolean adjustWalletBalance(AdminWalletAdjustDTO adjustDTO) {
        // TODO: 实现手动调整钱包余额
        return false;
    }

    @Override
    public boolean freezeWalletAccount(Long accountId, AdminWalletFreezeDTO freezeDTO) {
        // TODO: 实现冻结/解冻钱包账户
        return false;
    }

    @Override
    public Map<String, Object> getRiskMonitoringData() {
        // TODO: 实现获取风险监控数据
        return new HashMap<>();
    }

    @Override
    public PageResult<AdminAbnormalTransactionDTO> getAbnormalTransactionList(AdminAbnormalTransactionQueryDTO queryDTO) {
        // TODO: 实现获取异常交易列表
        return new PageResult<>(Collections.emptyList(), 0L, queryDTO.getPage(), queryDTO.getSize());
    }

    @Override
    public boolean handleAbnormalTransaction(Long transactionId, AdminAbnormalTransactionHandleDTO handleDTO) {
        // TODO: 实现处理异常交易
        return false;
    }

    @Override
    public String exportFinancialData(AdminFinancialExportDTO exportDTO) {
        // TODO: 实现导出财务数据
        return "";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmWithdrawTransfer(Long withdrawId, AdminWithdrawTransferDTO transferDTO) {
        log.info("确认银行转账: withdrawId={}, transferDTO={}", withdrawId, transferDTO);

        // 1. 查询提现记录
        WithdrawRecord record = withdrawRecordMapper.selectById(withdrawId);
        if (record == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }

        // 2. 检查状态
        if (record.getStatus() != WithdrawRecord.STATUS_APPROVED) {
            throw new BusinessException(ErrorCode.WITHDRAW_STATUS_ERROR, "提现记录状态不允许转账");
        }

        // 3. 更新提现记录状态为打款中
        record.setStatus(WithdrawRecord.STATUS_TRANSFERRING);
        record.setTransferTime(LocalDateTime.now());
        record.setTransferRemark(transferDTO.getTransferRemark());
        record.setUpdateTime(LocalDateTime.now());

        int updateResult = withdrawRecordMapper.updateById(record);
        if (updateResult <= 0) {
            throw new BusinessException(ErrorCode.WITHDRAW_UPDATE_FAILED, "更新提现记录失败");
        }

        // 4. 调用银行转账API（这里模拟）
        try {
            boolean transferSuccess = callBankTransferAPI(record, transferDTO);

            if (transferSuccess) {
                // 转账成功，更新状态为已完成
                record.setStatus(WithdrawRecord.STATUS_COMPLETED);
                record.setUpdateTime(LocalDateTime.now());
                withdrawRecordMapper.updateById(record);

                // 实际扣除冻结资金
                int deductResult = walletAccountMapper.updateBalance(record.getUserId(),
                        record.getAccountType(), record.getAmountYuan().negate());
                if (deductResult <= 0) {
                    log.error("提现扣除资金失败: withdrawNo={}, userId={}, amount={}",
                            record.getWithdrawNo(), record.getUserId(), record.getAmountYuan());
                    throw new BusinessException(ErrorCode.BALANCE_UPDATE_FAILED, "扣除资金失败");
                }

                // 记录提现成功的交易流水
                // business_type=4(提现)：与实体注释（1-商品销售，2-佣金收入，3-充值，4-提现，5-退款，6-其他）
                // 及项目其它 6 处提现写入方（WechatWithdrawServiceImpl:123、WithdrawalServiceImpl:606、
                // CommissionServiceImpl:465/493/889/925）保持一致；原先误写成 2(佣金收入)。
                // 金额取正：其它提现写入方均写正的 amount_cent，方向由 transaction_type=2(支出) 表达；
                // 统计口径 sum(business_type=4) 也按正值计算，写负数会让“提现金额/资金减”出现负值。
                createTransactionRecord(
                        record.getUserId(),
                        record.getAccountType(),
                        2, // 支出
                        4, // 提现
                        record.getAmountYuan(),
                        record.getWithdrawNo(),
                        "提现成功",
                        generateTransactionNo()
                );

                log.info("银行转账成功: withdrawNo={}, userId={}, amount={}",
                        record.getWithdrawNo(), record.getUserId(), record.getAmountYuan());
                return true;
            } else {
                // 转账失败，回滚状态
                record.setStatus(WithdrawRecord.STATUS_APPROVED);
                record.setTransferRemark("银行转账失败: " + transferDTO.getTransferRemark());
                record.setUpdateTime(LocalDateTime.now());
                withdrawRecordMapper.updateById(record);

                log.error("银行转账失败: withdrawNo={}", record.getWithdrawNo());
                return false;
            }
        } catch (Exception e) {
            log.error("银行转账异常: withdrawNo={}", record.getWithdrawNo(), e);
            // 转账异常，回滚状态
            record.setStatus(WithdrawRecord.STATUS_APPROVED);
            record.setTransferRemark("银行转账异常: " + e.getMessage());
            record.setUpdateTime(LocalDateTime.now());
            withdrawRecordMapper.updateById(record);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchConfirmWithdrawTransfer(AdminWithdrawBatchTransferDTO batchTransferDTO) {
        log.info("批量确认银行转账: {}", batchTransferDTO);

        Map<String, Object> result = new HashMap<>();
        List<Long> successIds = new ArrayList<>();
        List<Long> failedIds = new ArrayList<>();

        for (Long withdrawId : batchTransferDTO.getWithdrawIds()) {
            try {
                // 创建单个转账DTO
                AdminWithdrawTransferDTO transferDTO = new AdminWithdrawTransferDTO();
                transferDTO.setOperatorId(batchTransferDTO.getOperatorId());
                transferDTO.setTransferRemark(batchTransferDTO.getBatchTransferRemark());

                boolean success = confirmWithdrawTransfer(withdrawId, transferDTO);
                if (success) {
                    successIds.add(withdrawId);
                } else {
                    failedIds.add(withdrawId);
                }
            } catch (Exception e) {
                log.error("批量转账处理失败: withdrawId={}", withdrawId, e);
                failedIds.add(withdrawId);
            }
        }

        result.put("successCount", successIds.size());
        result.put("failedCount", failedIds.size());
        result.put("successIds", successIds);
        result.put("failedIds", failedIds);

        log.info("批量转账完成: 成功={}, 失败={}", successIds.size(), failedIds.size());
        return result;
    }

    /**
     * 调用银行转账API
     */
    private boolean callBankTransferAPI(WithdrawRecord record, AdminWithdrawTransferDTO transferDTO) {
        try {
            // TODO: 这里应该调用真实的银行转账API
            // 1. 获取银行卡信息
            BankCard bankCard = bankCardMapper.selectById(record.getBankCardId());
            if (bankCard == null) {
                log.error("银行卡不存在: bankCardId={}", record.getBankCardId());
                return false;
            }

            // 2. 构建转账请求
            Map<String, Object> transferRequest = new HashMap<>();
            transferRequest.put("accountName", bankCard.getCardHolder());
            transferRequest.put("accountNo", bankCard.getCardNumber());
            transferRequest.put("bankName", bankCard.getBankName());
            transferRequest.put("amount", record.getAmountYuan());
            transferRequest.put("remark", transferDTO.getTransferRemark());
            transferRequest.put("withdrawNo", record.getWithdrawNo());

            // 3. 模拟银行转账API调用
            log.info("调用银行转账API: {}", transferRequest);

            // 模拟网络延迟
            Thread.sleep(2000);

            // 模拟转账成功（实际应该根据银行API返回结果判断）
            boolean transferSuccess = true; // 这里应该根据银行API返回结果判断

            if (transferSuccess) {
                log.info("银行转账API调用成功: withdrawNo={}", record.getWithdrawNo());
                return true;
            } else {
                log.error("银行转账API调用失败: withdrawNo={}", record.getWithdrawNo());
                return false;
            }
        } catch (Exception e) {
            log.error("银行转账API调用异常: withdrawNo={}", record.getWithdrawNo(), e);
            return false;
        }
    }

    /**
     * 创建交易记录
     */
    private void createTransactionRecord(Long userId, Integer accountType, Integer transactionType,
                                       Integer businessType, BigDecimal amount, String orderNo,
                                       String description, String transactionNo) {
        TransactionRecord record = new TransactionRecord();
        record.setUserId(userId);
        record.setAccountType(accountType);
        record.setTransactionType(transactionType);
        record.setBusinessType(businessType);
        record.setAmountYuan(amount);
        record.setOrderNo(orderNo);
        record.setDescription(description);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());

        transactionRecordMapper.insert(record);

        log.info("交易记录创建: userId={}, type={}, amount={}, orderNo={}",
                userId, transactionType, amount, orderNo);
    }

    /**
     * 生成交易流水号
     */
    private String generateTransactionNo() {
        return "TXN" + System.currentTimeMillis() + RandomUtil.randomNumbers(4);
    }
}