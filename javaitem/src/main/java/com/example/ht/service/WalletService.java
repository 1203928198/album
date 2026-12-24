package com.example.ht.service;

import com.example.ht.dto.RechargeRequestDTO;
import com.example.ht.dto.TransactionRecordDTO;
import com.example.ht.dto.TransactionRecordQueryDTO;
import com.example.ht.dto.TransactionStatisticsDTO;
import com.example.ht.dto.PagedTransactionRecordsDTO;
import com.example.ht.dto.WalletOverviewDTO;
import com.example.ht.dto.WithdrawRequestDTO;
import com.example.ht.dto.WithdrawRecordDTO;
import com.example.ht.dto.WithdrawAuditDTO;
import com.example.ht.dto.BankCardAddDTO;
import com.example.ht.dto.BankCardDTO;
import com.example.ht.entity.BankCard;
import com.example.ht.entity.WithdrawRecord;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.entity.RefundOrder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 钱包服务接口
 */
public interface WalletService {
    
    /**
     * 获取钱包概览信息
     */
    WalletOverviewDTO getWalletOverview(Long userId);

    void syncHuifuAccountBalance(Long userId);
    
    /**
     * 获取交易记录列表
     */
    List<TransactionRecordDTO> getTransactionRecords(Long userId, Integer accountType, Integer transactionType, Integer page, Integer size);
    
    /**
     * 分页查询交易记录（高级查询）
     */
    PagedTransactionRecordsDTO getTransactionRecordsAdvanced(TransactionRecordQueryDTO queryDTO);
    
    /**
     * 获取用户交易统计信息
     */
    TransactionStatisticsDTO getTransactionStatistics(Long userId, Integer accountType, String startTime, String endTime);
    
    /**
     * 导出交易记录
     */
    byte[] exportTransactionRecords(TransactionRecordQueryDTO queryDTO);
    
    /**
     * 获取交易记录详情
     */
    TransactionRecordDTO getTransactionRecordDetail(Long recordId, Long userId);
    
    /**
     * 创建测试交易记录
     */
    void createTestTransactionRecords(Long userId);
    
    /**
     * 申请提现
     */
    String applyWithdraw(WithdrawRequestDTO request);
    
    /**
     * 申请充值
     */
    String applyRecharge(RechargeRequestDTO request);
    
    /**
     * 获取银行卡列表
     */
    List<BankCard> getBankCards(Long userId);
    
    /**
     * 获取银行卡列表（DTO格式）
     */
    List<BankCardDTO> getBankCardDTOs(Long userId);
    
    /**
     * 添加银行卡（带验证）
     */
    Long addBankCardWithValidation(BankCardAddDTO addDTO);
    
    /**
     * 添加银行卡
     */
    void addBankCard(BankCard bankCard);
    
    /**
     * 更新银行卡信息
     */
    boolean updateBankCard(Long userId, Long cardId, BankCardAddDTO updateDTO);
    
    /**
     * 设置默认银行卡
     */
    void setDefaultBankCard(Long userId, Long cardId);
    
    /**
     * 删除银行卡
     */
    void deleteBankCard(Long userId, Long cardId);
    
    /**
     * 验证银行卡是否可用
     */
    boolean validateBankCard(Long userId, Long cardId);
    
    /**
     * 获取银行卡详情
     */
    BankCardDTO getBankCardDetail(Long userId, Long cardId);
    
    /**
     * 处理订单收入（商品销售、佣金等）
     */
    void processOrderIncome(Long userId, Integer accountType, String orderNo, String description, String amount);
    
    /**
     * 处理订单退款
     */
    void processOrderRefund(Long userId, Integer accountType, String orderNo, String description, String amount);
    
    // ================== 提现状态机相关方法 ==================
    
    /**
     * 获取用户提现记录列表
     * 
     * @param userId 用户ID
     * @param status 状态筛选（可选）
     * @param page 页码
     * @param size 每页大小
     * @return 提现记录列表
     */
    List<WithdrawRecordDTO> getWithdrawRecords(Long userId, Integer status, Integer page, Integer size);
    
    /**
     * 根据提现单号获取提现记录详情
     *
     * @param withdrawNo 提现单号
     * @return 提现记录详情
     */
    WithdrawRecord getWithdrawByNo(String withdrawNo);

    /**
     * 根据ID获取提现记录详情（DTO格式）
     *
     * @param id 提现记录ID
     * @param userId 用户ID（用于权限校验）
     * @return 提现记录DTO
     */
    WithdrawRecordDTO getWithdrawDetailById(Long id, Long userId);
    
    /**
     * 取消提现申请
     * 
     * @param userId 用户ID
     * @param withdrawNo 提现单号
     * @return 是否成功
     */
    boolean cancelWithdraw(Long userId, String withdrawNo);
    
    /**
     * 管理员审核提现申请
     * 
     * @param auditDTO 审核信息
     * @return 是否成功
     */
    boolean auditWithdraw(WithdrawAuditDTO auditDTO);
    
    /**
     * 管理员确认打款
     * 
     * @param withdrawId 提现记录ID
     * @param transferRemark 打款备注
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    boolean confirmTransfer(Long withdrawId, String transferRemark, Long operatorId);
    
    /**
     * 检查用户今日提现限额
     * 
     * @param userId 用户ID
     * @param amount 本次提现金额
     * @return 是否超限
     */
    boolean checkDailyWithdrawLimit(Long userId, BigDecimal amount);
    
    /**
     * 计算提现手续费
     * 
     * @param amount 提现金额
     * @return 手续费
     */
    BigDecimal calculateWithdrawFee(BigDecimal amount);
    
    // ================== 支付模块集成新增方法 ==================
    
    /**
     * 检查用户余额是否足够支付
     * 
     * @param userId 用户ID
     * @param amount 支付金额
     * @param accountType 账户类型：1-自营账户，2-佣金账户
     * @return 是否足够
     */
    boolean hasEnoughBalance(Long userId, BigDecimal amount, Integer accountType);
    
    /**
     * 余额支付扣款
     * 
     * @param userId 用户ID
     * @param amount 扣款金额
     * @param accountType 账户类型
     * @param orderNo 订单号
     * @param description 描述
     * @return 交易流水号
     */
    String deductBalance(Long userId, BigDecimal amount, Integer accountType, String orderNo, String description);
    
    /**
     * 记录支付交易流水
     * 
     * @param paymentOrder 支付订单
     * @param description 交易描述
     */
    void recordPaymentTransaction(PaymentOrder paymentOrder, String description);
    
    /**
     * 记录退款交易流水
     * 
     * @param refundOrder 退款订单
     * @param description 交易描述
     */
    void recordRefundTransaction(RefundOrder refundOrder, String description);
    
    /**
     * 处理商家收款（支付成功后）
     * 
     * @param merchantId 商家用户ID
     * @param amount 收款金额
     * @param orderNo 订单号
     * @param description 描述
     */
    void processMerchantIncome(Long merchantId, BigDecimal amount, String orderNo, String description);

    /** 查询支付渠道手续费展示详情，不改动自营账户余额。 */
    TransactionRecordDTO getSelfIncomeFeeDetail(Long userId, Long paymentOrderId);
    
    /**
     * 处理平台分佣
     * 
     * @param amount 订单金额
     * @param orderNo 订单号
     * @param merchantId 商家ID
     * @return 平台分佣金额
     */
    BigDecimal processPlatformCommission(BigDecimal amount, String orderNo, Long merchantId);
    
    /**
     * 冻结用户资金（预授权）
     * 
     * @param userId 用户ID
     * @param amount 冻结金额
     * @param accountType 账户类型
     * @param orderNo 订单号
     * @param description 描述
     * @return 是否成功
     */
    boolean freezeBalance(Long userId, BigDecimal amount, Integer accountType, String orderNo, String description);
    
    /**
     * 解冻用户资金
     * 
     * @param userId 用户ID
     * @param amount 解冻金额
     * @param accountType 账户类型
     * @param orderNo 订单号
     * @param description 描述
     * @return 是否成功
     */
    boolean unfreezeBalance(Long userId, BigDecimal amount, Integer accountType, String orderNo, String description);
    
    /**
     * 获取用户账户余额
     * 
     * @param userId 用户ID
     * @param accountType 账户类型
     * @return 余额
     */
    BigDecimal getAccountBalance(Long userId, Integer accountType);
    
    /**
     * 批量转账（分账使用）
     * 
     * @param fromUserId 转出用户ID
     * @param transfers 转账明细
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean batchTransfer(Long fromUserId, List<TransferDetail> transfers, String orderNo);
    
    /**
     * 转账明细内部类
     */
    class TransferDetail {
        private Long toUserId;
        private BigDecimal amount;
        private Integer toAccountType;
        private String description;
        
        // getters and setters
        public Long getToUserId() { return toUserId; }
        public void setToUserId(Long toUserId) { this.toUserId = toUserId; }
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
        public Integer getToAccountType() { return toAccountType; }
        public void setToAccountType(Integer toAccountType) { this.toAccountType = toAccountType; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }
    
    // ================== 支付回调处理相关方法 ==================
    
    /**
     * 处理充值成功回调
     * 
     * @param rechargeNo 充值单号
     * @param thirdPayNo 第三方支付单号
     * @param amount 充值金额
     */
    void handleRechargeCallback(String rechargeNo, String thirdPayNo, BigDecimal amount);
    
    /**
     * 处理提现回调（第三方支付服务商回调）
     * 
     * @param withdrawNo 提现单号
     * @param status 状态：SUCCESS-成功，FAILED-失败
     * @param thirdTransferNo 第三方转账单号
     * @param failReason 失败原因（失败时提供）
     */
    void handleWithdrawCallback(String withdrawNo, String status, String thirdTransferNo, String failReason);
    
    /**
     * 处理分账回调
     * 
     * @param orderNo 订单号
     * @param merchantId 商家ID
     * @param amount 分账金额
     * @param status 分账状态：SUCCESS-成功，FAILED-失败
     */
    void handleSplitAccountCallback(String orderNo, String merchantId, BigDecimal amount, String status);
    
    /**
     * 创建日终汇总任务
     * 
     * @param settlementDate 汇总日期
     */
    void createDailySettlementTask(LocalDateTime settlementDate);
    
    /**
     * 执行日终汇总
     * 
     * @param settlementDate 汇总日期
     */
    void executeDailySettlement(LocalDate settlementDate);
}
