package com.example.ht.membership.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.entity.BankCard;
import com.example.ht.entity.TransactionRecord;
import com.example.ht.entity.WalletAccount;
import com.example.ht.entity.WithdrawRecord;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.BankCardMapper;
import com.example.ht.mapper.TransactionRecordMapper;
import com.example.ht.mapper.WalletAccountMapper;
import com.example.ht.mapper.WithdrawRecordMapper;
import com.example.ht.membership.dto.WithdrawalApplyDTO;
import com.example.ht.membership.dto.WithdrawalConfigDTO;
import com.example.ht.membership.dto.WithdrawalRecordVO;
import com.example.ht.membership.service.WithdrawalService;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import com.example.ht.util.MoneyUtils;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
import com.github.binarywang.wxpay.bean.entpay.EntPayRequest;
import com.github.binarywang.wxpay.bean.entpay.EntPayResult;
import com.github.binarywang.wxpay.exception.WxPayException;
import com.github.binarywang.wxpay.service.WxPayService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 提现审核服务实现类
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WithdrawalServiceImpl implements WithdrawalService {

    /** 提现审核开关配置键 */
    private static final String CONFIG_KEY_WITHDRAWAL_REVIEW_ENABLED = "withdrawal_review_enabled";
    /** 提现审核阈值配置键 */
    private static final String CONFIG_KEY_WITHDRAWAL_REVIEW_THRESHOLD = "withdrawal_review_threshold";
    /** 配置分组：会员系统 */
    private static final int CONFIG_GROUP_MEMBERSHIP = 1;

    private final SystemConfigService systemConfigService;
    private final WithdrawRecordMapper withdrawRecordMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final BankCardMapper bankCardMapper;
    private final TransactionRecordMapper transactionRecordMapper;
    private final UserService userService;
    private final WxPayService wxPayService;
    private final SysDocService sysDocService;

    // ==================== 提现配置相关 ====================

    @Override
    public WithdrawalConfigDTO getWithdrawalConfig() {
        log.info("获取提现审核配置");
        WithdrawalConfigDTO config = new WithdrawalConfigDTO();
        config.setReviewEnabled(isWithdrawalReviewEnabled());
        config.setReviewThreshold(getWithdrawalReviewThreshold());
        return config;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateWithdrawalConfig(WithdrawalConfigDTO config) {
        log.info("更新提现审核配置: reviewEnabled={}, reviewThreshold={}", 
                config.getReviewEnabled(), config.getReviewThreshold());
        
        // 更新审核开关
        updateOrCreateConfig(CONFIG_KEY_WITHDRAWAL_REVIEW_ENABLED, 
                config.getReviewEnabled() != null && config.getReviewEnabled() ? "1" : "0",
                "提现审核开关", "控制提现是否需要审核");
        
        // 更新审核阈值
        if (config.getReviewThreshold() != null) {
            updateOrCreateConfig(CONFIG_KEY_WITHDRAWAL_REVIEW_THRESHOLD,
                    config.getReviewThreshold().toPlainString(),
                    "提现审核阈值", "超过此金额的提现需要审核（元）");
        }
        
        log.info("提现审核配置更新成功");
        return true;
    }

    @Override
    public boolean isWithdrawalReviewEnabled() {
        String value = systemConfigService.getConfigValueByKey(CONFIG_KEY_WITHDRAWAL_REVIEW_ENABLED);
        return "1".equals(value) || "true".equalsIgnoreCase(value);
    }

    @Override
    public BigDecimal getWithdrawalReviewThreshold() {
        String value = systemConfigService.getConfigValueByKey(CONFIG_KEY_WITHDRAWAL_REVIEW_THRESHOLD);
        if (value == null || value.isEmpty()) {
            return new BigDecimal("1000.00"); // 默认阈值1000元
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            log.warn("提现审核阈值配置格式错误: {}", value);
            return new BigDecimal("1000.00");
        }
    }

    // ==================== 提现申请相关 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String applyWithdrawal(Long userId, WithdrawalApplyDTO applyDTO) {
        log.info("申请提现: userId={}, amount={}, accountType={}", 
                userId, applyDTO.getAmount(), applyDTO.getAccountType());
        
        // 1. 参数校验
        if (applyDTO.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "提现金额必须大于0");
        }
        
        // 2. 检查账户余额
        WalletAccount account = walletAccountMapper.findByUserIdAndType(userId, applyDTO.getAccountType());
        if (account == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账户不存在");
        }
        if (account.getBalance().compareTo(applyDTO.getAmount()) < 0) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_BALANCE, "账户余额不足");
        }
        
        // 3. 检查银行卡（如果提现到银行卡）
        BankCard bankCard = null;
        if (applyDTO.getWithdrawType() != null && applyDTO.getWithdrawType() == 1) {
            if (applyDTO.getBankCardId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择银行卡");
            }
            bankCard = bankCardMapper.selectById(applyDTO.getBankCardId());
            if (bankCard == null || !bankCard.getUserId().equals(userId)) {
                throw new BusinessException(ErrorCode.BANK_CARD_NOT_FOUND, "银行卡不存在");
            }
            if (bankCard.getStatus() != 1) {
                throw new BusinessException(ErrorCode.BANK_CARD_DISABLED, "银行卡已禁用");
            }
        }
        
        // 4. 计算手续费
        BigDecimal fee = calculateWithdrawFee(applyDTO.getAmount());
        BigDecimal actualAmount = applyDTO.getAmount().subtract(fee);
        
        // 5. 判断是否需要审核
        boolean needReview = checkNeedReview(applyDTO.getAmount());
        int initialStatus = needReview ? WithdrawRecord.STATUS_PENDING : WithdrawRecord.STATUS_APPROVED;
        
        // 6. 冻结余额
        boolean freezeResult = freezeBalance(userId, applyDTO.getAmount(), applyDTO.getAccountType());
        if (!freezeResult) {
            throw new BusinessException(ErrorCode.FREEZE_FAILED, "冻结余额失败");
        }
        
        // 7. 创建提现记录
        WithdrawRecord record = new WithdrawRecord();
        String withdrawNo = generateWithdrawNo();
        record.setWithdrawNo(withdrawNo);
        record.setUserId(userId);
        record.setAccountType(applyDTO.getAccountType());
        record.setWithdrawType(applyDTO.getWithdrawType() != null ? applyDTO.getWithdrawType() : 2);
        record.setAmountCent(MoneyUtils.yuanToCent(applyDTO.getAmount()));
        record.setFeeCent(MoneyUtils.yuanToCent(fee));
        record.setActualAmountCent(MoneyUtils.yuanToCent(actualAmount));
        record.setBankCardId(applyDTO.getBankCardId());
        record.setStatus(initialStatus);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        
        int insertResult = withdrawRecordMapper.insert(record);
        if (insertResult <= 0) {
            throw new BusinessException(ErrorCode.WITHDRAW_APPLY_FAILED, "提现申请失败");
        }

        // 8. 同步创建交易流水记录（状态与withdraw_record保持一致）
        createWithdrawalTransactionRecord(
                userId, applyDTO.getAccountType(), applyDTO.getAmount(), withdrawNo, 1 // status=1 申请中
        );

        log.info("提现申请成功: withdrawNo={}, needReview={}, status={}",
                withdrawNo, needReview, initialStatus);

        // 9. 如果不需要审核，自动执行转账
        if (!needReview) {
            log.info("提现金额未超过阈值，自动审核通过，执行转账: withdrawNo={}", withdrawNo);
            executeWechatTransfer(record.getId());
        }
        
        return withdrawNo;
    }

    @Override
    public PageResult<WithdrawalRecordVO> getUserWithdrawalRecords(Long userId, Integer page, Integer pageSize) {
        log.info("获取用户提现记录: userId={}, page={}, pageSize={}", userId, page, pageSize);
        
        Page<WithdrawRecord> pageParam = new Page<>(page, pageSize);
        LambdaQueryWrapper<WithdrawRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WithdrawRecord::getUserId, userId)
               .orderByDesc(WithdrawRecord::getCreateTime);
        
        Page<WithdrawRecord> resultPage = withdrawRecordMapper.selectPage(pageParam, wrapper);
        
        List<WithdrawalRecordVO> voList = resultPage.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
        
        return new PageResult<>(voList, resultPage.getTotal(), page, pageSize);
    }

    // ==================== 提现审核相关 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean approveWithdrawal(Long withdrawId, Long operatorId, String remark) {
        log.info("审核通过提现申请: withdrawId={}, operatorId={}", withdrawId, operatorId);
        
        WithdrawRecord record = withdrawRecordMapper.selectById(withdrawId);
        if (record == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }
        
        if (!record.canAudit()) {
            throw new BusinessException(ErrorCode.WITHDRAW_CANNOT_AUDIT, "当前状态不允许审核");
        }
        
        // 更新为审核通过状态
        record.setStatus(WithdrawRecord.STATUS_APPROVED);
        record.setAuditorId(operatorId);
        record.setAuditTime(LocalDateTime.now());
        record.setAuditRemark(remark);
        record.setUpdateTime(LocalDateTime.now());
        
        int updateResult = withdrawRecordMapper.updateById(record);
        if (updateResult <= 0) {
            throw new BusinessException(ErrorCode.WITHDRAW_UPDATE_FAILED, "更新提现记录失败");
        }
        
        log.info("提现审核通过，开始执行转账: withdrawId={}", withdrawId);
        
        // 执行微信转账
        return executeWechatTransfer(withdrawId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean rejectWithdrawal(Long withdrawId, Long operatorId, String reason) {
        log.info("审核拒绝提现申请: withdrawId={}, operatorId={}, reason={}", withdrawId, operatorId, reason);
        
        WithdrawRecord record = withdrawRecordMapper.selectById(withdrawId);
        if (record == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }
        
        if (!record.canAudit()) {
            throw new BusinessException(ErrorCode.WITHDRAW_CANNOT_AUDIT, "当前状态不允许审核");
        }
        
        // 更新为审核拒绝状态
        record.setStatus(WithdrawRecord.STATUS_REJECTED);
        record.setAuditorId(operatorId);
        record.setAuditTime(LocalDateTime.now());
        record.setAuditRemark(reason);
        record.setFailReason(reason);
        record.setUpdateTime(LocalDateTime.now());
        
        int updateResult = withdrawRecordMapper.updateById(record);
        if (updateResult <= 0) {
            throw new BusinessException(ErrorCode.WITHDRAW_UPDATE_FAILED, "更新提现记录失败");
        }
        
        // 解冻金额，退回用户可提现余额
        BigDecimal amount = MoneyUtils.centToYuan(record.getAmountCent());
        boolean unfreezeResult = unfreezeBalance(record.getUserId(), amount, record.getAccountType());
        if (!unfreezeResult) {
            log.error("解冻余额失败: userId={}, amount={}", record.getUserId(), amount);
            throw new BusinessException(ErrorCode.UNFREEZE_FAILED, "解冻余额失败");
        }

        // 同步更新交易流水记录状态为审核拒绝
        updateTransactionRecordStatus(record.getWithdrawNo(), 3, "审核拒绝: " + reason);

        log.info("提现审核拒绝，金额已退回: withdrawId={}, amount={}", withdrawId, amount);
        return true;
    }

    @Override
    public PageResult<WithdrawalRecordVO> getWithdrawalList(Integer page, Integer pageSize, 
            Integer status, Long userId, String startTime, String endTime) {
        log.info("获取提现列表: page={}, pageSize={}, status={}, userId={}", page, pageSize, status, userId);
        
        Page<WithdrawRecord> pageParam = new Page<>(page, pageSize);
        LambdaQueryWrapper<WithdrawRecord> wrapper = new LambdaQueryWrapper<>();
        
        // 状态筛选
        if (status != null) {
            wrapper.eq(WithdrawRecord::getStatus, status);
        }
        
        // 用户筛选
        if (userId != null) {
            wrapper.eq(WithdrawRecord::getUserId, userId);
        }
        
        // 时间筛选
        if (startTime != null && !startTime.isEmpty()) {
            wrapper.ge(WithdrawRecord::getCreateTime, LocalDateTime.parse(startTime, 
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        }
        if (endTime != null && !endTime.isEmpty()) {
            wrapper.le(WithdrawRecord::getCreateTime, LocalDateTime.parse(endTime, 
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        }
        
        wrapper.orderByDesc(WithdrawRecord::getCreateTime);
        
        Page<WithdrawRecord> resultPage = withdrawRecordMapper.selectPage(pageParam, wrapper);
        
        List<WithdrawalRecordVO> voList = resultPage.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
        
        return new PageResult<>(voList, resultPage.getTotal(), page, pageSize);
    }

    @Override
    public WithdrawalRecordVO getWithdrawalDetail(Long withdrawId) {
        log.info("获取提现详情: withdrawId={}", withdrawId);
        
        WithdrawRecord record = withdrawRecordMapper.selectById(withdrawId);
        if (record == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }
        
        return convertToVO(record);
    }

    // ==================== 微信商家转账相关 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean executeWechatTransfer(Long withdrawId) {
        log.info("执行微信商家转账: withdrawId={}", withdrawId);
        
        WithdrawRecord record = withdrawRecordMapper.selectById(withdrawId);
        if (record == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }
        
        // 检查状态是否允许转账
        if (record.getStatus() != WithdrawRecord.STATUS_APPROVED) {
            log.warn("提现状态不允许转账: withdrawId={}, status={}", withdrawId, record.getStatus());
            throw new BusinessException(ErrorCode.WITHDRAW_CANNOT_TRANSFER, "当前状态不允许打款");
        }
        
        // 更新为打款中状态
        record.setStatus(WithdrawRecord.STATUS_TRANSFERRING);
        record.setTransferTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        withdrawRecordMapper.updateById(record);
        
        try {
            // 调用微信商家转账API
            String thirdPartyOrderNo = callWechatMerchantTransfer(record);

            // 更新为已完成状态
            record.setStatus(WithdrawRecord.STATUS_COMPLETED);
            record.setThirdPartyOrderNo(thirdPartyOrderNo);
            record.setCompleteTime(LocalDateTime.now());
            record.setTransferRemark("微信转账成功");
            record.setUpdateTime(LocalDateTime.now());
            withdrawRecordMapper.updateById(record);

            // 扣减冻结金额（转账成功后从冻结金额中扣除）
            BigDecimal amount = MoneyUtils.centToYuan(record.getAmountCent());
            deductFrozenBalance(record.getUserId(), amount, record.getAccountType());

            // 同步更新交易流水记录状态为已完成
            updateTransactionRecordStatus(record.getWithdrawNo(), 5, "提现成功");

            log.info("微信商家转账成功: withdrawId={}, thirdPartyOrderNo={}", withdrawId, thirdPartyOrderNo);
            return true;

        } catch (Exception e) {
            log.error("微信商家转账失败: withdrawId={}", withdrawId, e);

            // 更新为审核通过状态（可重试）
            record.setStatus(WithdrawRecord.STATUS_APPROVED);
            record.setTransferTime(null);
            record.setTransferRemark("转账失败: " + e.getMessage());
            record.setFailReason(e.getMessage());
            record.setUpdateTime(LocalDateTime.now());
            withdrawRecordMapper.updateById(record);

            // 交易记录保持处理中状态（可重试），不改为失败

            throw new BusinessException(ErrorCode.WITHDRAW_TRANSFER_FAILED, "微信转账失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleWechatTransferCallback(String withdrawNo, boolean success, 
            String thirdPartyOrderNo, String failReason) {
        log.info("处理微信转账回调: withdrawNo={}, success={}, thirdPartyOrderNo={}", 
                withdrawNo, success, thirdPartyOrderNo);
        
        WithdrawRecord record = withdrawRecordMapper.selectOne(
                new LambdaQueryWrapper<WithdrawRecord>()
                        .eq(WithdrawRecord::getWithdrawNo, withdrawNo)
        );
        
        if (record == null) {
            log.error("提现记录不存在: withdrawNo={}", withdrawNo);
            return;
        }
        
        if (success) {
            // 转账成功
            record.setStatus(WithdrawRecord.STATUS_COMPLETED);
            record.setThirdPartyOrderNo(thirdPartyOrderNo);
            record.setCompleteTime(LocalDateTime.now());
            record.setTransferRemark("微信转账成功");
            record.setUpdateTime(LocalDateTime.now());
            withdrawRecordMapper.updateById(record);

            // 扣减冻结金额
            BigDecimal amount = MoneyUtils.centToYuan(record.getAmountCent());
            deductFrozenBalance(record.getUserId(), amount, record.getAccountType());

            // 同步更新交易流水记录状态为已完成
            updateTransactionRecordStatus(withdrawNo, 5, "提现成功");

            log.info("微信转账回调处理成功: withdrawNo={}", withdrawNo);
        } else {
            // 转账失败，退回金额
            record.setStatus(WithdrawRecord.STATUS_APPROVED);
            record.setFailReason(failReason);
            record.setTransferRemark("转账失败: " + failReason);
            record.setUpdateTime(LocalDateTime.now());
            withdrawRecordMapper.updateById(record);

            // 同步更新交易流水记录状态为审核拒绝（转账失败）
            updateTransactionRecordStatus(withdrawNo, 3, "转账失败: " + failReason);

            log.warn("微信转账回调处理失败: withdrawNo={}, reason={}", withdrawNo, failReason);
        }
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 检查是否需要审核
     * 根据配置决定：审核开关关闭时不需要审核，开关开启时金额超过阈值需要审核
     *
     * @param amount 提现金额
     * @return 是否需要审核
     * @author BlackJack
     * @date 2026-01-12
     */
    private boolean checkNeedReview(BigDecimal amount) {
        // 检查审核开关
        if (!isWithdrawalReviewEnabled()) {
            log.info("提现审核开关关闭，自动处理");
            return false;
        }
        
        // 检查金额是否超过阈值
        BigDecimal threshold = getWithdrawalReviewThreshold();
        boolean needReview = amount.compareTo(threshold) > 0;
        log.info("提现金额: {}, 审核阈值: {}, 需要审核: {}", amount, threshold, needReview);
        return needReview;
    }

    /**
     * 冻结用户余额
     *
     * @param userId 用户ID
     * @param amount 冻结金额（元）
     * @param accountType 账户类型
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-12
     */
    private boolean freezeBalance(Long userId, BigDecimal amount, Integer accountType) {
        log.info("冻结余额: userId={}, amount={}, accountType={}", userId, amount, accountType);
        int result = walletAccountMapper.freezeAmount(userId, accountType, amount);
        return result > 0;
    }

    /**
     * 解冻用户余额（退回可提现余额）
     *
     * @param userId 用户ID
     * @param amount 解冻金额（元）
     * @param accountType 账户类型
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-12
     */
    private boolean unfreezeBalance(Long userId, BigDecimal amount, Integer accountType) {
        log.info("解冻余额: userId={}, amount={}, accountType={}", userId, amount, accountType);
        // 解冻金额：从冻结金额中扣除，加回可用余额
        int unfreezeResult = walletAccountMapper.unfreezeAmount(userId, accountType, amount);
        if (unfreezeResult <= 0) {
            return false;
        }
        // 加回可用余额
        int balanceResult = walletAccountMapper.updateBalance(userId, accountType, amount);
        return balanceResult > 0;
    }

    /**
     * 扣减冻结金额（转账成功后）
     *
     * @param userId 用户ID
     * @param amount 扣减金额（元）
     * @param accountType 账户类型
     * @author BlackJack
     * @date 2026-01-12
     */
    private void deductFrozenBalance(Long userId, BigDecimal amount, Integer accountType) {
        log.info("扣减冻结金额: userId={}, amount={}, accountType={}", userId, amount, accountType);
        int result = walletAccountMapper.unfreezeAmount(userId, accountType, amount);
        if (result <= 0) {
            log.warn("扣减冻结金额失败: userId={}, amount={}", userId, amount);
        }
    }

    /**
     * 计算提现手续费
     *
     * @param amount 提现金额
     * @return 手续费
     * @author BlackJack
     * @date 2026-01-12
     */
    private BigDecimal calculateWithdrawFee(BigDecimal amount) {
        // 当前手续费为0，可根据业务需求调整
        return BigDecimal.ZERO;
    }

    /**
     * 生成提现单号
     *
     * @return 提现单号
     * @author BlackJack
     * @date 2026-01-12
     */
    private String generateWithdrawNo() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = RandomUtil.randomNumbers(6);
        return "WD" + timestamp + random;
    }

    /**
     * 生成交易流水号
     *
     * @return 交易流水号
     */
    private String generateTransactionNo() {
        return "TXN" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 6);
    }

    /**
     * 创建提现交易流水记录
     * 用于同步 withdraw_record 和 transaction_record 数据
     *
     * @param userId 用户ID
     * @param accountType 账户类型
     * @param amount 金额（元）
     * @param withdrawNo 提现单号（作为orderNo关联）
     * @param status 状态（与withdraw_record保持一致）：1=申请中, 2=审核通过, 3=审核拒绝, 4=打款中, 5=已完成, 6=已取消
     */
    private void createWithdrawalTransactionRecord(Long userId, Integer accountType,
                                                    BigDecimal amount, String withdrawNo, Integer status) {
        try {
            // 获取交易前余额
            WalletAccount account = walletAccountMapper.findByUserIdAndType(userId, accountType);
            BigDecimal beforeBalance = account != null ? account.getBalance() : BigDecimal.ZERO;
            BigDecimal afterBalance = beforeBalance.subtract(amount);

            TransactionRecord record = new TransactionRecord();
            record.setTransactionNo(generateTransactionNo());
            record.setUserId(userId);
            record.setAccountType(accountType);
            record.setTransactionType(2);  // 2=支出
            record.setBusinessType(4);     // 4=提现
            record.setAmount(amount);
            record.setAmountCent(MoneyUtils.yuanToCent(amount));
            record.setBalance(afterBalance);
            record.setBeforeBalanceCent(MoneyUtils.yuanToCent(beforeBalance));
            record.setAfterBalanceCent(MoneyUtils.yuanToCent(afterBalance));
            record.setRemark(withdrawNo);  // 使用remark存储提现单号，用于后续状态同步
            record.setStatus(status);
            record.setCreateTime(LocalDateTime.now());
            record.setUpdateTime(LocalDateTime.now());

            transactionRecordMapper.insert(record);
            log.info("创建提现交易流水记录成功: userId={}, withdrawNo={}, status={}", userId, withdrawNo, status);
        } catch (Exception e) {
            log.error("创建提现交易流水记录失败: userId={}, withdrawNo={}", userId, withdrawNo, e);
        }
    }

    /**
     * 更新提现交易流水记录状态
     * 根据提现单号（存储在remark字段）查找并更新状态
     *
     * @param withdrawNo 提现单号
     * @param status 状态（与withdraw_record保持一致）：1=申请中, 2=审核通过, 3=审核拒绝, 4=打款中, 5=已完成, 6=已取消
     * @param remarkSuffix 备注后缀（追加到原备注）
     */
    private void updateTransactionRecordStatus(String withdrawNo, Integer status, String remarkSuffix) {
        try {
            // 通过remark字段查找对应的交易记录
            TransactionRecord record = transactionRecordMapper.selectOne(
                    new LambdaQueryWrapper<TransactionRecord>()
                            .eq(TransactionRecord::getRemark, withdrawNo)
                            .eq(TransactionRecord::getBusinessType, 4)  // 4=提现
            );

            if (record != null) {
                record.setStatus(status);
                record.setRemark(withdrawNo + " - " + remarkSuffix);
                record.setUpdateTime(LocalDateTime.now());
                transactionRecordMapper.updateById(record);
                log.info("更新提现交易流水记录状态成功: withdrawNo={}, status={}", withdrawNo, status);
            } else {
                log.warn("未找到对应的提现交易流水记录: withdrawNo={}", withdrawNo);
            }
        } catch (Exception e) {
            log.error("更新提现交易流水记录状态失败: withdrawNo={}", withdrawNo, e);
        }
    }

    /**
     * 调用微信商家转账API（企业付款到零钱）
     *
     * @param record 提现记录
     * @return 第三方订单号（微信付款单号）
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-01-12 实现真实微信企业付款API调用
     */
    private String callWechatMerchantTransfer(WithdrawRecord record) {
        log.info("调用微信商家转账API: withdrawNo={}, amount={}分", 
                record.getWithdrawNo(), record.getActualAmountCent());
        
        // 1. 获取用户openid
        User user = userService.getById(record.getUserId());
        if (user == null || user.getOpenid() == null || user.getOpenid().isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "用户未绑定微信，无法转账");
        }
        String openid = user.getOpenid();
        
        // 2. 构建企业付款请求
        EntPayRequest request = new EntPayRequest();
        request.setPartnerTradeNo(record.getWithdrawNo());  // 商户订单号
        request.setOpenid(openid);                          // 用户openid
        request.setCheckName("NO_CHECK");                   // 不校验真实姓名
        request.setAmount(record.getActualAmountCent().intValue());  // 金额（分）
        request.setDescription("提现到微信零钱");            // 付款描述
        request.setSpbillCreateIp("127.0.0.1");             // 调用接口的机器IP
        
        try {
            // 3. 调用微信企业付款API
            EntPayResult result = wxPayService.getEntPayService().entPay(request);
            
            // 4. 检查返回结果
            if ("SUCCESS".equals(result.getResultCode())) {
                String paymentNo = result.getPaymentNo();  // 微信付款单号
                log.info("微信商家转账成功: withdrawNo={}, paymentNo={}, openid={}", 
                        record.getWithdrawNo(), paymentNo, openid);
                return paymentNo;
            } else {
                String errMsg = result.getErrCodeDes() != null ? result.getErrCodeDes() : result.getReturnMsg();
                log.error("微信商家转账失败: withdrawNo={}, errCode={}, errMsg={}", 
                        record.getWithdrawNo(), result.getErrCode(), errMsg);
                throw new BusinessException(ErrorCode.WITHDRAW_TRANSFER_FAILED, "微信转账失败: " + errMsg);
            }
        } catch (WxPayException e) {
            log.error("微信商家转账异常: withdrawNo={}, error={}", record.getWithdrawNo(), e.getMessage(), e);
            throw new BusinessException(ErrorCode.WITHDRAW_TRANSFER_FAILED, "微信转账异常: " + e.getErrCodeDes());
        }
    }

    /**
     * 更新或创建系统配置
     *
     * @param key 配置键
     * @param value 配置值
     * @param name 配置名称
     * @param description 配置描述
     * @author BlackJack
     * @date 2026-01-12
     */
    private void updateOrCreateConfig(String key, String value, String name, String description) {
        // 先查询是否存在
        String existingValue = systemConfigService.getConfigValueByKey(key);
        if (existingValue == null) {
            // 创建新配置
            SystemConfig config = new SystemConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            config.setName(name);
            config.setConfigDesc(description);
            config.setGroupData(CONFIG_GROUP_MEMBERSHIP);
            config.setCreateTime(LocalDateTime.now());
            config.setUpdateTime(LocalDateTime.now());
            systemConfigService.addSystemConfig(config);
        } else {
            // 更新配置 - 通过查询获取完整对象
            LambdaQueryWrapper<SystemConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(SystemConfig::getConfigKey, key);
            SystemConfig config = systemConfigService.getOne(wrapper);
            if (config != null) {
                config.setConfigValue(value);
                config.setUpdateTime(LocalDateTime.now());
                systemConfigService.updateSystemConfig(config);
            }
        }
    }

    /**
     * 将提现记录转换为VO
     *
     * @param record 提现记录
     * @return 提现记录VO
     * @author BlackJack
     * @date 2026-01-12
     */
    private WithdrawalRecordVO convertToVO(WithdrawRecord record) {
        WithdrawalRecordVO vo = new WithdrawalRecordVO();
        vo.setId(record.getId());
        vo.setWithdrawNo(record.getWithdrawNo());
        vo.setUserId(record.getUserId());
        vo.setAccountType(record.getAccountType());
        vo.setWithdrawType(record.getWithdrawType());
        vo.setAmount(MoneyUtils.centToYuan(record.getAmountCent()));
        vo.setFee(MoneyUtils.centToYuan(record.getFeeCent()));
        vo.setActualAmount(MoneyUtils.centToYuan(record.getActualAmountCent()));
        vo.setBankCardId(record.getBankCardId());
        vo.setStatus(record.getStatus());
        vo.setAuditorId(record.getAuditorId());
        vo.setAuditTime(record.getAuditTime());
        vo.setAuditRemark(record.getAuditRemark());
        vo.setTransferTime(record.getTransferTime());
        vo.setTransferRemark(record.getTransferRemark());
        vo.setThirdPartyOrderNo(record.getThirdPartyOrderNo());
        vo.setCompleteTime(record.getCompleteTime());
        vo.setFailReason(record.getFailReason());
        vo.setRemark(record.getRemark());
        vo.setCreateTime(record.getCreateTime());
        vo.setUpdateTime(record.getUpdateTime());
        
        // 填充用户信息
        try {
            User user = userService.getById(record.getUserId());
            if (user != null) {
                vo.setUsername(user.getUsername());
                vo.setNickname(user.getNickname());
                if (user.getAvatarDocId() != null) {
                    vo.setAvatar(sysDocService.resolveAccessUrl(sysDocService.getById(user.getAvatarDocId())));
                } else {
                    vo.setAvatar(user.getAvatarUrl());
                }
            }
        } catch (Exception e) {
            log.warn("获取用户信息失败: userId={}", record.getUserId());
        }
        
        // 填充银行卡信息
        if (record.getBankCardId() != null) {
            try {
                BankCard bankCard = bankCardMapper.selectById(record.getBankCardId());
                if (bankCard != null) {
                    vo.setBankName(bankCard.getBankName());
                    vo.setBankCardNo(maskBankCardNo(bankCard.getCardNumber()));
                    vo.setHolderName(bankCard.getCardHolder());
                }
            } catch (Exception e) {
                log.warn("获取银行卡信息失败: bankCardId={}", record.getBankCardId());
            }
        }
        
        // 填充审核人信息
        if (record.getAuditorId() != null) {
            try {
                User auditor = userService.getById(record.getAuditorId());
                if (auditor != null) {
                    vo.setAuditorName(auditor.getNickname());
                }
            } catch (Exception e) {
                log.warn("获取审核人信息失败: auditorId={}", record.getAuditorId());
            }
        }
        
        return vo;
    }

    /**
     * 银行卡号脱敏
     *
     * @param cardNo 银行卡号
     * @return 脱敏后的银行卡号
     * @author BlackJack
     * @date 2026-01-12
     */
    private String maskBankCardNo(String cardNo) {
        if (cardNo == null || cardNo.length() < 8) {
            return cardNo;
        }
        return cardNo.substring(0, 4) + "****" + cardNo.substring(cardNo.length() - 4);
    }
}
