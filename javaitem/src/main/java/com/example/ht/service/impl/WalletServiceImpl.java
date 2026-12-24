package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.ht.common.ErrorCode;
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
import com.example.ht.entity.TransactionRecord;
import com.example.ht.entity.WalletAccount;
import com.example.ht.entity.WithdrawRecord;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.BankCardMapper;
import com.example.ht.mapper.TransactionRecordMapper;
import com.example.ht.mapper.WalletAccountMapper;
import com.example.ht.mapper.WithdrawRecordMapper;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.mapper.MerchantOnboardMapper;
import com.example.ht.payment.service.PaymentChannelConfigService;
import com.example.ht.service.WalletService;
import com.example.ht.service.BankCardValidationService;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.user.util.UserAvatarResolver;
import com.example.ht.entity.OrderInfo;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.entity.User;
import com.example.ht.entity.RefundOrder;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.example.ht.common.Result;
import com.example.ht.util.MerUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.nio.charset.StandardCharsets;

/**
 * 钱包服务实现类
 */
@Slf4j
@Service
public class WalletServiceImpl implements WalletService {

    @Autowired
    private WalletAccountMapper walletAccountMapper;

    @Autowired
    private BankCardMapper bankCardMapper;

    @Autowired
    private TransactionRecordMapper transactionRecordMapper;
    @Autowired
    private MerchantOnboardMapper merchantOnboardMapper;
    @Autowired
    private WithdrawRecordMapper withdrawRecordMapper;
    @Autowired
    private BankCardValidationService bankCardValidationService;
    @Autowired
    private PaymentChannelConfigService paymentChannelConfigService;
    @Autowired
    private SystemConfigService systemConfigService;
    @Autowired
    private PaymentOrderMapper paymentOrderMapper;
    @Autowired
    private OrderInfoMapper orderInfoMapper;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private RefundOrderMapper refundOrderMapper;
    @Autowired
    private UserAvatarResolver userAvatarResolver;

    @Autowired
    private com.example.ht.push.service.PushNotificationService pushNotificationService;


    @Override
    public WalletOverviewDTO getWalletOverview(Long userId) {
        WalletOverviewDTO overview = new WalletOverviewDTO();

        // 获取自营账户信息
        WalletAccount selfAccount = walletAccountMapper.findByUserIdAndType(userId, 1);
        if (selfAccount != null) {
            overview.setSelfBalance(selfAccount.getBalance());
            overview.setSelfPending(selfAccount.getPendingAmount());
            overview.setFrozenAmount(selfAccount.getFrozenAmount());  // 冻结金额
        } else {
            overview.setSelfBalance(BigDecimal.ZERO);
            overview.setSelfPending(BigDecimal.ZERO);
            overview.setFrozenAmount(BigDecimal.ZERO);
        }

        // 获取佣金账户信息
        WalletAccount commissionAccount = walletAccountMapper.findByUserIdAndType(userId, 2);
        if (commissionAccount != null) {
            overview.setCommissionBalance(commissionAccount.getBalance());
            overview.setPendingCommission(commissionAccount.getPendingAmount());
        } else {
            overview.setCommissionBalance(BigDecimal.ZERO);
            overview.setPendingCommission(BigDecimal.ZERO);
        }

        // 获取默认银行卡信息
        BankCard defaultCard = bankCardMapper.findDefaultByUserId(userId);
        if (defaultCard != null) {
            String bankInfo = defaultCard.getBankName() + "(尾号" +
                    defaultCard.getCardNumber().substring(defaultCard.getCardNumber().length() - 4) + ")";
            overview.setDefaultBankCard(bankInfo);
        }

        // 提现仅展示交易流水，避免重复拼入同一笔提现申请记录
        List<TransactionRecord> recentTransactions = transactionRecordMapper.pageTransactionRecords(
                userId, 1, null, null, null, null, 0, 5);
        List<TransactionRecordDTO> recordDTOs = new java.util.ArrayList<>(recentTransactions.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList()));
        fillSelfIncomeAvatars(userId, recordDTOs);
        overview.setRecentRecords(recordDTOs);

        overview.setLoadTime(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        return overview;
    }

    @Override
    public List<TransactionRecordDTO> getTransactionRecords(Long userId, Integer accountType, Integer transactionType, Integer page, Integer size) {
        log.info("查询交易记录: userId={}, accountType={}, transactionType={}, page={}, size={}", userId, accountType, transactionType, page, size);

        // 计算偏移量
        int offset = (page - 1) * size;

        // 使用新的分页查询方法
        List<TransactionRecord> records = transactionRecordMapper.pageTransactionRecords(
                userId, accountType, transactionType, null, null, null, offset, size
        );

        List<TransactionRecordDTO> result = records.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
        if (Integer.valueOf(1).equals(accountType)) {
            fillSelfIncomeAvatars(userId, result);
        }
        return result;
    }

    @Override
    public PagedTransactionRecordsDTO getTransactionRecordsAdvanced(TransactionRecordQueryDTO queryDTO) {
        log.info("高级查询交易记录: {}", queryDTO);

        // 参数校验
        if (queryDTO.getUserId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "用户ID不能为空");
        }

        // 转换时间参数
        LocalDateTime startTime = parseDateTime(queryDTO.getStartTime());
        LocalDateTime endTime = parseDateTime(queryDTO.getEndTime());

        // 计算偏移量
        int offset = (queryDTO.getPage() - 1) * queryDTO.getSize();

        // 查询数据
        boolean selfIncome = Integer.valueOf(1).equals(queryDTO.getAccountType());
        List<TransactionRecord> records = selfIncome
                ? transactionRecordMapper.pageSelfIncomeDisplay(queryDTO.getUserId(), null,
                    queryDTO.getTransactionType(), queryDTO.getBusinessType(), startTime, endTime,
                    offset, queryDTO.getSize())
                : transactionRecordMapper.pageTransactionRecords(queryDTO.getUserId(),
                    queryDTO.getAccountType(), queryDTO.getTransactionType(), queryDTO.getBusinessType(),
                    startTime, endTime, offset, queryDTO.getSize());

        // 统计总数
        long total = selfIncome
                ? transactionRecordMapper.countSelfIncomeDisplay(queryDTO.getUserId(), null,
                    queryDTO.getTransactionType(), queryDTO.getBusinessType(), startTime, endTime)
                : transactionRecordMapper.countTransactionRecords(queryDTO.getUserId(),
                    queryDTO.getAccountType(), queryDTO.getTransactionType(), queryDTO.getBusinessType(),
                    startTime, endTime);

        // 转换为DTO
        List<TransactionRecordDTO> recordDTOs = records.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

        if (selfIncome) {
            fillSelfIncomeAvatars(queryDTO.getUserId(), recordDTOs);
        }

        // 构建结果
        PagedTransactionRecordsDTO result = new PagedTransactionRecordsDTO(recordDTOs, total, queryDTO.getPage(), queryDTO.getSize());

        // 如果需要统计信息，添加统计数据
        if (total > 0 && queryDTO.getPage() == 1) { // 只在第一页返回统计信息
            TransactionStatisticsDTO statistics = getTransactionStatistics(
                    queryDTO.getUserId(), queryDTO.getAccountType(),
                    queryDTO.getStartTime(), queryDTO.getEndTime());
            result.setStatistics(statistics);
        }

        log.info("高级查询交易记录完成: userId={}, total={}, page={}",
                queryDTO.getUserId(), total, queryDTO.getPage());

        return result;
    }

    @Override
    public TransactionStatisticsDTO getTransactionStatistics(Long userId, Integer accountType, String startTime, String endTime) {
        log.info("获取交易统计: userId={}, accountType={}, startTime={}, endTime={}",
                userId, accountType, startTime, endTime);

        TransactionStatisticsDTO statistics = new TransactionStatisticsDTO();

        // 转换时间参数
        LocalDateTime startDateTime = parseDateTime(startTime);
        LocalDateTime endDateTime = parseDateTime(endTime);

        // 统计总收入和总支出
        BigDecimal totalIncome = transactionRecordMapper.sumIncomeAmount(userId, accountType, startDateTime, endDateTime);
        BigDecimal totalExpense = transactionRecordMapper.sumExpenseAmount(userId, accountType, startDateTime, endDateTime);

        statistics.setTotalIncome(totalIncome != null ? totalIncome : BigDecimal.ZERO);
        statistics.setTotalExpense(totalExpense != null ? totalExpense : BigDecimal.ZERO);
        statistics.setNetIncome(statistics.getTotalIncome().subtract(statistics.getTotalExpense()));

        // 统计交易笔数
        long transactionCount = transactionRecordMapper.countTransactionRecords(
                userId, accountType, null, null, startDateTime, endDateTime);
        statistics.setTransactionCount(transactionCount);

        // 统计今日数据
        LocalDateTime todayStart = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime todayEnd = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59);

        BigDecimal todayIncome = transactionRecordMapper.sumIncomeAmount(userId, accountType, todayStart, todayEnd);
        BigDecimal todayExpense = transactionRecordMapper.sumExpenseAmount(userId, accountType, todayStart, todayEnd);

        statistics.setTodayIncome(todayIncome != null ? todayIncome : BigDecimal.ZERO);
        statistics.setTodayExpense(todayExpense != null ? todayExpense : BigDecimal.ZERO);

        // 统计本月数据
        LocalDateTime monthStart = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime monthEnd = LocalDateTime.now().withDayOfMonth(LocalDateTime.now().toLocalDate().lengthOfMonth())
                .withHour(23).withMinute(59).withSecond(59);

        BigDecimal monthIncome = transactionRecordMapper.sumIncomeAmount(userId, accountType, monthStart, monthEnd);
        BigDecimal monthExpense = transactionRecordMapper.sumExpenseAmount(userId, accountType, monthStart, monthEnd);

        statistics.setMonthIncome(monthIncome != null ? monthIncome : BigDecimal.ZERO);
        statistics.setMonthExpense(monthExpense != null ? monthExpense : BigDecimal.ZERO);

        // 按业务类型统计
        List<Map<String, Object>> businessTypeStats = transactionRecordMapper.statisticsByBusinessType(
                userId, accountType, startDateTime, endDateTime);

        List<TransactionStatisticsDTO.BusinessTypeStatistics> businessStatsList =
                businessTypeStats.stream().map(this::convertToBusinessTypeStats).collect(Collectors.toList());
        statistics.setBusinessTypeStatistics(businessStatsList);

        log.info("交易统计完成: userId={}, totalIncome={}, totalExpense={}, count={}",
                userId, statistics.getTotalIncome(), statistics.getTotalExpense(), statistics.getTransactionCount());

        return statistics;
    }

    @Override
    public byte[] exportTransactionRecords(TransactionRecordQueryDTO queryDTO) {
        log.info("导出交易记录: userId={}", queryDTO.getUserId());

        // 限制导出数量，防止内存溢出
        queryDTO.setSize(Math.min(queryDTO.getSize(), 10000));

        // 查询数据
        PagedTransactionRecordsDTO pagedData = getTransactionRecordsAdvanced(queryDTO);

        // 这里应该使用 Apache POI 或其他工具生成 Excel 文件
        // 为了简单起见，这里返回 CSV 格式的数据
        StringBuilder csv = new StringBuilder();
        csv.append("交易时间,交易类型,业务类型,交易金额,订单号,描述\n");

        for (TransactionRecordDTO record : pagedData.getRecords()) {
            csv.append(String.format("%s,%s,%s,%s,%s,%s\n",
                    record.getTime(),
                    getTransactionTypeName(record.getId()), // 需要从数据库获取原始数据
                    record.getTitle(),
                    record.getAmount(),
                    "", // 订单号需要从原始数据获取
                    record.getTitle()
            ));
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public TransactionRecordDTO getTransactionRecordDetail(Long userId, Long recordId) {
        log.info("获取交易记录详情: userId={}, recordId={}", userId, recordId);

        TransactionRecord record = transactionRecordMapper.selectById(recordId);
        if (record == null || !record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND, "交易记录不存在");
        }

        return convertToDTO(record);
    }

    @Override
    public TransactionRecordDTO getSelfIncomeFeeDetail(Long userId, Long paymentOrderId) {
        PaymentOrder payment = paymentOrderMapper.selectById(paymentOrderId);
        OrderInfo order = payment == null ? null : orderInfoMapper.selectByOrderNo(payment.getBizOrderNo());
        if (order == null || !userId.equals(order.getSellerId())) {
            throw new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND);
        }
        User buyer = order.getUserId() == null ? null : userMapper.selectById(order.getUserId());
        String buyerName = buyer == null ? null :
                (StrUtil.isNotBlank(buyer.getNickname()) ? buyer.getNickname() : buyer.getUsername());
        TransactionRecord fee = SelfIncomeDisplayFormatter.feeRecord(payment, order, buyerName);
        if (fee == null) throw new BusinessException(ErrorCode.TRANSACTION_NOT_FOUND);
        return convertToDTO(fee);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String applyWithdraw(WithdrawRequestDTO request) {
        log.info("申请提现: userId={}, accountType={}, amount={}, bankCardId={}",
                request.getUserId(), request.getAccountType(), request.getAmount(), request.getBankCardId());

        // 1. 参数校验
        if (request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "提现金额必须大于0");
        }

        // 2. 检查提现限额
        if (!checkDailyWithdrawLimit(request.getUserId(), request.getAmount())) {
            throw new BusinessException(ErrorCode.WITHDRAW_LIMIT_EXCEEDED, "超出每日提现限额");
        }

        // 3. 检查账户余额
        WalletAccount account = walletAccountMapper.findByUserIdAndType(request.getUserId(), request.getAccountType());
        if (account == null) {
            throw new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND, "账户不存在");
        }

        if (account.getBalance().compareTo(request.getAmount()) < 0) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_BALANCE, "账户余额不足");
        }

        // 4. 检查银行卡
        BankCard bankCard = bankCardMapper.selectById(request.getBankCardId());
        if (bankCard == null || !bankCard.getUserId().equals(request.getUserId())) {
            throw new BusinessException(ErrorCode.BANK_CARD_NOT_FOUND, "银行卡不存在");
        }
        if (bankCard.getStatus() != 1) {
            throw new BusinessException(ErrorCode.BANK_CARD_DISABLED, "银行卡已禁用");
        }

        // 5. 计算手续费
        BigDecimal fee = calculateWithdrawFee(request.getAmount());
        BigDecimal actualAmount = request.getAmount().subtract(fee);

        // 6. 冻结余额
        boolean freezeResult = freezeBalance(request.getUserId(), request.getAmount(),
                request.getAccountType(), null, "提现冻结");
        if (!freezeResult) {
            throw new BusinessException(ErrorCode.FREEZE_FAILED, "冻结余额失败");
        }

        // 7. 创建提现记录
        WithdrawRecord withdrawRecord = new WithdrawRecord();
        String withdrawNo = "WD" + System.currentTimeMillis() + cn.hutool.core.util.RandomUtil.randomNumbers(4);
        withdrawRecord.setWithdrawNo(withdrawNo);
        withdrawRecord.setUserId(request.getUserId());
        withdrawRecord.setAccountType(request.getAccountType());
        withdrawRecord.setAmount(request.getAmount());
        withdrawRecord.setFee(fee);
        withdrawRecord.setActualAmount(actualAmount);
        withdrawRecord.setAmountCent(request.getAmount().multiply(new BigDecimal(100)).longValue());
        withdrawRecord.setActualAmountCent(actualAmount.multiply(new BigDecimal(100)).longValue());
        withdrawRecord.setBankCardId(request.getBankCardId());
        withdrawRecord.setStatus(WithdrawRecord.STATUS_PENDING);
        withdrawRecord.setCreateTime(LocalDateTime.now());
        withdrawRecord.setUpdateTime(LocalDateTime.now());
        withdrawRecord.setStatus(1);

        int insertResult = withdrawRecordMapper.insert(withdrawRecord);
        if (insertResult <= 0) {
            throw new BusinessException(ErrorCode.WITHDRAW_APPLY_FAILED, "提现申请失败");
        }

        // 8. 记录交易流水
        createTransactionRecord(
                request.getUserId(),
                request.getAccountType(),
                2, // 支出
                4, // 提现
                request.getAmount(),
                withdrawNo,
                "申请提现",
                generateTransactionNo(),
                null,
                withdrawRecord.getId()
        );

        log.info("提现申请成功: withdrawNo={}, userId={}, amount={}", withdrawNo, request.getUserId(), request.getAmount());
        try {
            pushNotificationService.sendWithdrawSubscribeNotification(
                    request.getUserId(), "self", request.getAmount(), withdrawNo, "已提交");
        } catch (Exception e) {
            log.warn("提现订阅通知发送失败: withdrawNo={}", withdrawNo, e);
        }

        // 调用汇付提现接口
        try {

            MerchantOnboard merchantOnboard = merchantOnboardMapper.selectOne(Wrappers.<MerchantOnboard>lambdaQuery()
                    .select(MerchantOnboard::getHuifuId, MerchantOnboard::getTokenNo)
                    .eq(MerchantOnboard::getUserId, request.getUserId()).last("limit 1"));

            if (merchantOnboard == null || merchantOnboard.getHuifuId() == null) {
                log.warn("用户未完成汇付商户入驻，无法调用提现接口: userId={}", request.getUserId());
            } else {
                // 优先从银行卡获取 tokenNo，如果银行卡没有则尝试从商户入驻信息获取
                String tokenNo = bankCard.getTokenNo();
                if (tokenNo == null || tokenNo.isEmpty()) {
                    tokenNo = merchantOnboard.getTokenNo();
                    log.info("银行卡无 tokenNo，使用商户入驻信息中的 tokenNo: userId={}", request.getUserId());
                }

                if (tokenNo == null || tokenNo.isEmpty()) {
                    log.warn("无法获取 tokenNo，跳过汇付提现接口调用: userId={}, bankCardId={}",
                            request.getUserId(), request.getBankCardId());
                } else {
                    // 获取取现回调地址（统一使用 base_domain 派生）
                    String notifyUrl = systemConfigService.getApiBaseUrl() + "/payment/notify/huifu/encashment";

                    Map<String, Object> huifuResponse = MerUtil.encashment(
                            merchantOnboard.getHuifuId(),
                            withdrawNo,
                            request.getAmount().toString(),
                            tokenNo,
                            notifyUrl
                    );

                    // 处理汇付返回结果
                    if (huifuResponse == null) {
                        log.error("汇付取现接口返回null: withdrawNo={}", withdrawNo);
                        // 解冻操作由异步回调处理，这里只记录日志
                    } else {
                        String transStat = (String) huifuResponse.get("trans_stat");
                        String respDesc = (String) huifuResponse.get("resp_desc");
                        String respCode = (String) huifuResponse.get("resp_code");

                        if ("F".equals(transStat)) {
                            // 同步返回失败，记录日志，解冻操作由异步回调处理
                            log.error("汇付取现失败: withdrawNo={}, respCode={}, respDesc={}",
                                    withdrawNo, respCode, respDesc);
                        } else {
                            // S=成功 或 P=处理中，等待异步回调
                            log.info("汇付取现已受理: withdrawNo={}, transStat={}, respDesc={}",
                                    withdrawNo, transStat, respDesc);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("汇付提现接口调用失败: withdrawNo={}, error={}", withdrawNo, e.getMessage());
            // 这里可以根据实际业务需求处理异常，例如记录失败日志、重试机制等
        }

        return withdrawNo;
    }

    /**
     * 处理提现失败：解冻余额、更新提现记录状态
     */
    private void handleWithdrawFailure(String withdrawNo, Long userId, Integer accountType,
                                       BigDecimal amount, String failReason) {
        try {
            // 1. 更新提现记录状态为失败
            WithdrawRecord record = withdrawRecordMapper.selectByWithdrawNo(withdrawNo);
            if (record != null) {
                record.setStatus(WithdrawRecord.STATUS_REJECTED);
                record.setFailReason(failReason);
                record.setUpdateTime(LocalDateTime.now());
                withdrawRecordMapper.updateById(record);
            }

            // 2. 解冻余额
            boolean unfreezeResult = unfreezeBalance(userId, amount, accountType,
                    withdrawNo, "提现失败，解冻资金");
            if (!unfreezeResult) {
                log.error("提现失败解冻资金失败: withdrawNo={}, userId={}, amount={}",
                        withdrawNo, userId, amount);
            }

            log.info("提现失败处理完成: withdrawNo={}, reason={}", withdrawNo, failReason);
        } catch (Exception e) {
            log.error("处理提现失败异常: withdrawNo={}, error={}", withdrawNo, e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public String applyRecharge(RechargeRequestDTO request) {
        return "RC" + System.currentTimeMillis();
    }

    @Override
    public List<BankCard> getBankCards(Long userId) {
        return bankCardMapper.findByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addBankCard(BankCard bankCard) {
        bankCard.setCreateTime(LocalDateTime.now());
        bankCard.setUpdateTime(LocalDateTime.now());
        bankCard.setStatus(1);
        bankCardMapper.insert(bankCard);
    }

    @Override
    public List<BankCardDTO> getBankCardDTOs(Long userId) {
        log.info("获取用户银行卡列表: userId={}", userId);

        List<BankCard> bankCards = bankCardMapper.findByUserId(userId);
        return bankCards.stream().map(this::convertToBankCardDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addBankCardWithValidation(BankCardAddDTO addDTO) {
        log.info("添加银行卡（带验证）: userId={}, bankName={}, holderName={}",
                addDTO.getUserId(), addDTO.getBankName(), addDTO.getHolderName());

        // 1. 数据校验
        if (!bankCardValidationService.validateCardNumber(addDTO.getCardNumber())) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, "银行卡号格式不正确");
        }

        if (!bankCardValidationService.validateIdCardNumber(addDTO.getIdCardNumber())) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, "身份证号格式不正确");
        }

        // 2. 检查银行卡是否已存在
        if (bankCardValidationService.isCardExists(addDTO.getUserId(), addDTO.getCardNumber())) {
            throw new BusinessException(ErrorCode.BANK_CARD_ALREADY_EXISTS, "银行卡已存在");
        }

        // 3. 限制用户最多绑定银行卡数量
        int cardCount = bankCardMapper.countByUserId(addDTO.getUserId());
        if (cardCount >= 5) { // 最多5张卡
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, "最多只能绑定5张银行卡");
        }

        // 4. 验证持卡人信息（调用第三方接口）
        BankCardValidationService.BankCardValidationResult validationResult =
                bankCardValidationService.validateCardHolderInfo(
                        addDTO.getCardNumber(),
                        addDTO.getHolderName(),
                        addDTO.getIdCardNumber(),
                        addDTO.getPhoneNumber()
                );

        if (!validationResult.isSuccess()) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, validationResult.getErrorMessage());
        }

        // 5. 获取银行信息
        BankCardValidationService.BankInfo bankInfo = bankCardValidationService.getBankInfo(addDTO.getCardNumber());

        // 6. 创建银行卡记录
        BankCard bankCard = new BankCard();
        bankCard.setUserId(addDTO.getUserId());
        bankCard.setBankName(bankInfo != null ? bankInfo.getBankName() : addDTO.getBankName());
        bankCard.setCardNumber(addDTO.getCardNumber());
        bankCard.setCardHolder(addDTO.getHolderName());
        bankCard.setIdCardNumber(addDTO.getIdCardNumber());
        bankCard.setPhoneNumber(addDTO.getPhoneNumber());
        bankCard.setStatus(1);
        bankCard.setCreateTime(LocalDateTime.now());
        bankCard.setUpdateTime(LocalDateTime.now());

        // 7. 处理默认卡设置
        if (addDTO.getSetAsDefault() != null && addDTO.getSetAsDefault()) {
            // 清除其他默认卡
            bankCardMapper.clearDefaultByUserId(addDTO.getUserId());
            bankCard.setIsDefault(1);
        } else {
            // 如果是第一张卡，自动设为默认
            bankCard.setIsDefault(cardCount == 0 ? 1 : 0);
        }

        // 8. 插入数据库
        int insertResult = bankCardMapper.insert(bankCard);
        if (insertResult <= 0) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, "添加银行卡失败");
        }

        log.info("添加银行卡成功: userId={}, cardId={}, bankName={}",
                addDTO.getUserId(), bankCard.getId(), bankCard.getBankName());

        return bankCard.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateBankCard(Long userId, Long cardId, BankCardAddDTO updateDTO) {
        log.info("更新银行卡信息: userId={}, cardId={}", userId, cardId);

        // 1. 检查银行卡是否存在及属于用户
        BankCard existingCard = bankCardMapper.selectById(cardId);
        if (existingCard == null || !existingCard.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.BANK_CARD_NOT_FOUND, "银行卡不存在");
        }

        // 2. 数据校验
        if (!bankCardValidationService.validateCardNumber(updateDTO.getCardNumber())) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, "银行卡号格式不正确");
        }

        // 3. 检查卡号是否与其他卡重复
        int duplicateCount = bankCardMapper.countByUserIdAndCardNumberExclude(userId, updateDTO.getCardNumber(), cardId);
        if (duplicateCount > 0) {
            throw new BusinessException(ErrorCode.BANK_CARD_ALREADY_EXISTS, "银行卡已存在");
        }

        // 4. 更新银行卡信息
        existingCard.setBankName(updateDTO.getBankName());
        existingCard.setCardNumber(updateDTO.getCardNumber());
        existingCard.setCardHolder(updateDTO.getHolderName());
        existingCard.setIdCardNumber(updateDTO.getIdCardNumber());
        existingCard.setPhoneNumber(updateDTO.getPhoneNumber());
        existingCard.setUpdateTime(LocalDateTime.now());

        int updateResult = bankCardMapper.updateById(existingCard);
        if (updateResult <= 0) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, "更新银行卡失败");
        }

        log.info("更新银行卡成功: userId={}, cardId={}", userId, cardId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setDefaultBankCard(Long userId, Long cardId) {
        log.info("设置默认银行卡: userId={}, cardId={}", userId, cardId);

        // 1. 检查银行卡是否存在及属于用户
        if (bankCardMapper.checkCardOwnership(cardId, userId) == 0) {
            throw new BusinessException(ErrorCode.BANK_CARD_NOT_FOUND, "银行卡不存在");
        }

        // 2. 清除其他默认卡
        bankCardMapper.clearDefaultByUserId(userId);

        // 3. 设置新的默认卡
        int result = bankCardMapper.setDefault(cardId, userId);
        if (result <= 0) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, "设置默认银行卡失败");
        }

        log.info("设置默认银行卡成功: userId={}, cardId={}", userId, cardId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBankCard(Long userId, Long cardId) {
        log.info("删除银行卡: userId={}, cardId={}", userId, cardId);

        // 1. 检查银行卡是否存在及属于用户
        BankCard bankCard = bankCardMapper.selectById(cardId);
        if (bankCard == null || !bankCard.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.BANK_CARD_NOT_FOUND, "银行卡不存在");
        }

        // 2. 检查是否有未完成的提现申请
        LambdaQueryWrapper<WithdrawRecord> withdrawWrapper = new LambdaQueryWrapper<>();
        withdrawWrapper.eq(WithdrawRecord::getUserId, userId)
                .eq(WithdrawRecord::getBankCardId, cardId)
                .in(WithdrawRecord::getStatus, WithdrawRecord.STATUS_PENDING,
                        WithdrawRecord.STATUS_APPROVED, WithdrawRecord.STATUS_TRANSFERRING);
        long pendingWithdraws = withdrawRecordMapper.selectCount(withdrawWrapper);

        if (pendingWithdraws > 0) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED,
                    "该银行卡有未完成的提现申请，无法删除");
        }

        // 3. 禁用银行卡（软删除）
        int result = bankCardMapper.disableCard(cardId, userId);
        if (result <= 0) {
            throw new BusinessException(ErrorCode.BANK_CARD_VALIDATION_FAILED, "删除银行卡失败");
        }

        // 4. 如果删除的是默认卡，需要重新设置默认卡
        if (bankCard.getIsDefault() == 1) {
            List<BankCard> remainingCards = bankCardMapper.findByUserId(userId);
            if (!remainingCards.isEmpty()) {
                // 设置第一张卡为默认
                bankCardMapper.setDefault(remainingCards.get(0).getId(), userId);
                log.info("重新设置默认银行卡: userId={}, newDefaultCardId={}",
                        userId, remainingCards.get(0).getId());
            }
        }

        log.info("删除银行卡成功: userId={}, cardId={}", userId, cardId);
    }

    @Override
    public boolean validateBankCard(Long userId, Long cardId) {
        log.info("验证银行卡: userId={}, cardId={}", userId, cardId);

        BankCard bankCard = bankCardMapper.selectById(cardId);
        if (bankCard == null || !bankCard.getUserId().equals(userId)) {
            return false;
        }

        return bankCard.getStatus() == 1;
    }

    @Override
    public BankCardDTO getBankCardDetail(Long userId, Long cardId) {
        log.info("获取银行卡详情: userId={}, cardId={}", userId, cardId);

        BankCard bankCard = bankCardMapper.selectById(cardId);
        if (bankCard == null || !bankCard.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.BANK_CARD_NOT_FOUND, "银行卡不存在");
        }

        return convertToBankCardDTO(bankCard);
    }

    @Override
    @Transactional
    public void processOrderIncome(Long userId, Integer accountType, String orderNo, String description, String amount) {
        ensureMerchantOnboardApproved(userId);
        BigDecimal incomeAmount = new BigDecimal(amount);
        walletAccountMapper.updateBalance(userId, accountType, incomeAmount);
    }

    @Override
    @Transactional
    public void processOrderRefund(Long userId, Integer accountType, String orderNo, String description, String amount) {
        ensureMerchantOnboardApproved(userId);
        BigDecimal refundAmount = new BigDecimal(amount);
        walletAccountMapper.updateBalance(userId, accountType, refundAmount.negate());
    }

    /**
     * 校验商家是否完成进件：以 APPROVED 作为“完成进件”的终态
     */
    private void ensureMerchantOnboardApproved(Long userId) {
        MerchantOnboard mo = merchantOnboardMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<MerchantOnboard>()
                        .lambda()
                        .eq(MerchantOnboard::getUserId, userId)
                        .orderByDesc(MerchantOnboard::getId)
                        .last("limit 1")
        );
        if (mo == null || mo.getStatus() == null || !"APPROVED".equalsIgnoreCase(mo.getStatus())) {
            throw new BusinessException(400, "商家未完成进件，禁止收款/退款");
        }
    }

    /** 一页批量补充展示头像，不改变流水、金额、筛选或分页。 */
    private void fillSelfIncomeAvatars(Long ownerId, List<TransactionRecordDTO> records) {
        if (records.isEmpty()) return;
        java.util.Set<String> refundNos = records.stream()
                .filter(record -> Integer.valueOf(5).equals(record.getBusinessType()))
                .filter(record -> StrUtil.isBlank(record.getOrderNo()))
                .map(TransactionRecordDTO::getTransactionNo).filter(StrUtil::isNotBlank)
                .collect(Collectors.toSet());
        Map<String, String> refundOrders = new java.util.HashMap<>();
        if (!refundNos.isEmpty()) {
            // recordRefundTransaction 将真实 refundNo 写入 transactionNo，禁止按备注推测。
            refundOrderMapper.selectList(Wrappers.<RefundOrder>lambdaQuery()
                    .select(RefundOrder::getRefundNo, RefundOrder::getBizOrderNo)
                    .in(RefundOrder::getRefundNo, refundNos)).forEach(refund -> {
                        if (StrUtil.isNotBlank(refund.getBizOrderNo())) {
                            refundOrders.put(refund.getRefundNo(), refund.getBizOrderNo());
                        }
                    });
        }
        java.util.Set<String> orderNos = records.stream()
                .map(record -> StrUtil.isNotBlank(record.getOrderNo()) ? record.getOrderNo()
                        : refundOrders.get(record.getTransactionNo()))
                .filter(StrUtil::isNotBlank).collect(Collectors.toSet());
        Map<String, OrderInfo> orders = new java.util.HashMap<>();
        if (!orderNos.isEmpty()) {
            orderInfoMapper.selectList(Wrappers.<OrderInfo>lambdaQuery()
                    .select(OrderInfo::getOrderNo, OrderInfo::getUserId, OrderInfo::getSellerId)
                    .in(OrderInfo::getOrderNo, orderNos)).forEach(order -> orders.put(order.getOrderNo(), order));
        }
        Map<TransactionRecordDTO, Long> displayUsers = new java.util.IdentityHashMap<>();
        java.util.Set<Long> userIds = new java.util.HashSet<>();
        for (TransactionRecordDTO record : records) {
            String orderNo = StrUtil.isNotBlank(record.getOrderNo()) ? record.getOrderNo()
                    : refundOrders.get(record.getTransactionNo());
            OrderInfo order = orders.get(orderNo);
            boolean orderBusiness = Integer.valueOf(1).equals(record.getBusinessType())
                    || Integer.valueOf(5).equals(record.getBusinessType())
                    || "fee".equals(record.getRecordType()) || order != null;
            Long displayUserId = orderBusiness ? null : ownerId;
            if (order != null && (ownerId.equals(order.getSellerId()) || ownerId.equals(order.getUserId()))) {
                displayUserId = order.getUserId();
            } else if (orderBusiness) {
                log.warn("自营头像缺少可靠订单买家: userId={}, recordType={}, recordId={}",
                        ownerId, record.getRecordType(), record.getId());
            }
            displayUsers.put(record, displayUserId);
            if (displayUserId != null) userIds.add(displayUserId);
        }
        Map<Long, String> avatars = userIds.isEmpty() ? java.util.Collections.emptyMap()
                : userAvatarResolver.resolveByUserId(userMapper.selectBatchIds(userIds));
        for (TransactionRecordDTO record : records) {
            record.setUserAvatar(avatars.get(displayUsers.get(record)));
        }
    }

    private TransactionRecordDTO convertToDTO(TransactionRecord record) {
        TransactionRecordDTO dto = new TransactionRecordDTO();
        dto.setId(record.getId());
        dto.setRecordType("fee".equals(record.getRecordType()) ? "fee" : "transaction");
        dto.setTransactionNo(record.getTransactionNo());
        dto.setTransactionType(record.getTransactionType());
        dto.setBusinessType(record.getBusinessType());
        dto.setRemark(record.getRemark());
        dto.setDescription(record.getDescription());
        dto.setOrderNo(StrUtil.isNotBlank(record.getLinkedOrderNo())
                ? record.getLinkedOrderNo() : record.getOrderNo());
        if (record.getCreateTime() != null) {
            dto.setCreateTime(record.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        }
        dto.setTitle(SelfIncomeDisplayFormatter.title(record));
        dto.setTime(dto.getCreateTime());
        dto.setAmount(formatAmount(record.getTransactionType(),
                record.getAmount() != null ? record.getAmount() : record.getAmountYuan()));
        dto.setAmountColor(Integer.valueOf(4).equals(record.getBusinessType())
                ? "#f56c6c" : getAmountColor(record.getTransactionType()));
        dto.setTypeIcon(getTypeIcon(record.getBusinessType()));
        dto.setTypeColor(getTypeColor(record.getBusinessType()));
        dto.setStatus(record.getStatus());

        // 设置状态文本和颜色（与管理后台保持一致）
        if (record.getBusinessType() != null && record.getBusinessType() == 4) {
            // 提现交易：transaction_record.status 已与 withdraw_record 状态保持一致
            setWithdrawStatusInfo(dto, record.getStatus());
        } else {
            // 其他交易：使用 transaction_record 的状态
            setTransactionStatusInfo(dto, record.getStatus());
        }

        return dto;
    }

    /**
     * 设置提现状态信息（与管理后台 /finance/withdrawal 保持一致）
     * transaction_record.status 已与 withdraw_record 状态定义一致: 1=申请中, 2=审核通过, 3=审核拒绝, 4=打款中, 5=已完成, 6=已取消
     */
    private void setWithdrawStatusInfo(TransactionRecordDTO dto, Integer status) {
        if (status == null) {
            dto.setStatusText("");
            dto.setStatusColor("#999999");
            return;
        }

        switch (status) {
            case 1:
                dto.setStatusText("申请中");
                dto.setStatusColor("#E6A23C");  // warning 黄色
                break;
            case 2:
                dto.setStatusText("审核通过");
                dto.setStatusColor("#67C23A");  // success 绿色
                break;
            case 3:
                dto.setStatusText("审核拒绝");
                dto.setStatusColor("#F56C6C");  // danger 红色
                break;
            case 4:
                dto.setStatusText("打款中");
                dto.setStatusColor("#409EFF");  // primary 蓝色
                break;
            case 5:
                dto.setStatusText("已完成");
                dto.setStatusColor("#67C23A");  // success 绿色
                break;
            case 6:
                dto.setStatusText("已取消");
                dto.setStatusColor("#909399");  // info 灰色
                break;
            default:
                dto.setStatusText("未知");
                dto.setStatusColor("#999999");
        }
    }

    /**
     * 设置普通交易状态信息
     * transaction_record 状态: 0=失败, 1=成功, 2=处理中
     */
    private void setTransactionStatusInfo(TransactionRecordDTO dto, Integer status) {
        if (status == null) {
            dto.setStatusText("");
            dto.setStatusColor("#999999");
            return;
        }

        switch (status) {
            case 0:
                dto.setStatusText("失败");
                dto.setStatusColor("#F56C6C");  // danger 红色
                break;
            case 1:
                dto.setStatusText("成功");
                dto.setStatusColor("#67C23A");  // success 绿色
                break;
            case 2:
                dto.setStatusText("处理中");
                dto.setStatusColor("#E6A23C");  // warning 黄色
                break;
            default:
                dto.setStatusText("");
                dto.setStatusColor("#999999");
        }
    }

    /**
     * 将提现记录转换为交易记录DTO（用于小程序收支明细显示）
     */
    private TransactionRecordDTO convertWithdrawToDTO(WithdrawRecord record) {
        TransactionRecordDTO dto = new TransactionRecordDTO();
        dto.setId(record.getId());
        dto.setRecordType("withdraw");
        dto.setTitle("提现到银行卡");
        // 申请时间
        if (record.getCreateTime() != null) {
            dto.setCreateTime(record.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        }
        // 完成时间（打款时间）
        if (record.getCompleteTime() != null) {
            dto.setTime(record.getCompleteTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        } else {
            dto.setTime(null);
        }
        dto.setAmount("-" + record.getAmountYuan().toString());
        dto.setAmountColor("#f56c6c");  // 支出红色
        dto.setTypeIcon("wallet");
        dto.setTypeColor("#409eff");
        dto.setStatus(record.getStatus());

        // 设置提现状态信息（与管理后台 /finance/withdrawal 保持一致）
        setWithdrawStatusInfo(dto, record.getStatus());

        return dto;
    }

    private String formatAmount(Integer transactionType, BigDecimal amount) {
        if (transactionType == 1) {
            return "+" + amount.toString();
        } else {
            return "-" + amount.toString();
        }
    }

    private String getAmountColor(Integer transactionType) {
        return transactionType == 1 ? "#FF6A00" : "#09BB07";
    }

    private String getTypeIcon(Integer businessType) {
        switch (businessType) {
            case 1:
                return "shopping-cart";
            case 2:
                return "red-packet";
            case 3:
                return "rmb";
            case 4:
                return "rmb";
            case 5:
                return "rmb";
            default:
                return "rmb";
        }
    }

    private String getTypeColor(Integer businessType) {
        switch (businessType) {
            case 1:
                return "#3a7bd5";
            case 2:
                return "#FF6A00";
            case 3:
                return "#09BB07";
            case 4:
                return "#09BB07";
            case 5:
                return "#09BB07";
            default:
                return "#999";
        }
    }

    // ================== 支付模块集成新增方法实现 ==================

    @Override
    public boolean hasEnoughBalance(Long userId, BigDecimal amount, Integer accountType) {
        try {
            WalletAccount account = walletAccountMapper.findByUserIdAndType(userId, accountType);
            if (account == null) {
                return false;
            }
            return account.getBalance().compareTo(amount) >= 0;
        } catch (Exception e) {
            log.error("检查用户余额失败", e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String deductBalance(Long userId, BigDecimal amount, Integer accountType, String orderNo, String description) {
        try {
            // 检查余额
            if (!hasEnoughBalance(userId, amount, accountType)) {
                throw new BusinessException(400, "账户余额不足");
            }

            // 扣款
            int result = walletAccountMapper.updateBalance(userId, accountType, amount.negate());
            if (result <= 0) {
                throw new BusinessException(500, "余额扣款失败");
            }

            // 记录交易流水
            String transactionNo = generateTransactionNo();
            createTransactionRecord(userId, accountType, 2, 7, amount, orderNo, description, transactionNo);

            log.info("余额扣款成功: userId={}, amount={}, orderNo={}", userId, amount, orderNo);
            return transactionNo;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("余额扣款异常", e);
            throw new BusinessException(500, "余额扣款失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordPaymentTransaction(PaymentOrder paymentOrder, String description) {
        try {
            // 根据支付方式判断业务类型
            Integer businessType = getBusinessTypeByPayMethod(paymentOrder.getPayMethod());

            if ("BALANCE".equals(paymentOrder.getPayMethod())) {
                // 余额支付已在deductBalance方法中记录，这里不重复记录
                return;
            }

            // 第三方支付记录支付成功流水
            createTransactionRecord(
                    paymentOrder.getUserId(),
                    1, // 默认自营账户
                    1, // 收入
                    businessType,
                    paymentOrder.getPaymentAmount(),
                    paymentOrder.getBizOrderNo(),
                    description,
                    paymentOrder.getPayOrderNo()
            );

            log.info("记录支付交易流水成功: payOrderNo={}", paymentOrder.getPayOrderNo());

        } catch (Exception e) {
            log.error("记录支付交易流水失败", e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordRefundTransaction(RefundOrder refundOrder, String description) {
        try {
            // 记录退款流水
            createTransactionRecord(
                    refundOrder.getUserId(),
                    1, // 默认自营账户
                    1, // 收入（退款对于用户是收入）
                    5, // 退款业务类型
                    refundOrder.getRefundAmount(),
                    refundOrder.getBizOrderNo(), // 使用业务订单号
                    description,
                    refundOrder.getRefundNo()
            );

            log.info("记录退款交易流水成功: refundNo={}", refundOrder.getRefundNo());

        } catch (Exception e) {
            log.error("记录退款交易流水失败", e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processMerchantIncome(Long merchantId, BigDecimal amount, String orderNo, String description) {
        try {
            // 检查商家是否完成进件
            ensureMerchantOnboardApproved(merchantId);

            // 增加商家收入
            int result = walletAccountMapper.updateBalance(merchantId, 1, amount);
            if (result <= 0) {
                throw new BusinessException(500, "更新商家收入失败");
            }

            // 记录交易流水
            createTransactionRecord(
                    merchantId,
                    1, // 自营账户
                    1, // 收入
                    1, // 商品销售
                    amount,
                    orderNo,
                    description,
                    generateTransactionNo(),
                    description
            );

            log.info("处理商家收入成功: merchantId={}, amount={}, orderNo={}", merchantId, amount, orderNo);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("处理商家收入失败", e);
            throw new BusinessException(500, "处理商家收入失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal processPlatformCommission(BigDecimal amount, String orderNo, Long merchantId) {
        try {
            // 计算平台分佣率（默认3%）
            BigDecimal commissionRate = new BigDecimal("0.03");
            BigDecimal commissionAmount = amount.multiply(commissionRate);

            // 平台账户ID（可以配置）
            Long platformUserId = 1L; // 假设平台账户ID为1

            // 增加平台佣金收入
            walletAccountMapper.updateBalance(platformUserId, 2, commissionAmount);

            // 记录平台佣金流水
            createTransactionRecord(
                    platformUserId,
                    2, // 佣金账户
                    1, // 收入
                    2, // 佣金收入
                    commissionAmount,
                    orderNo,
                    "平台分佣-" + orderNo,
                    generateTransactionNo()
            );

            log.info("处理平台分佣成功: amount={}, commission={}, orderNo={}", amount, commissionAmount, orderNo);
            return commissionAmount;

        } catch (Exception e) {
            log.error("处理平台分佣失败", e);
            return BigDecimal.ZERO;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean freezeBalance(Long userId, BigDecimal amount, Integer accountType, String orderNo, String description) {
        try {
            // 检查余额
            if (!hasEnoughBalance(userId, amount, accountType)) {
                return false;
            }

            // 冻结资金
            int result = walletAccountMapper.freezeAmount(userId, accountType, amount);
            if (result <= 0) {
                return false;
            }

            // 记录冻结流水
            createTransactionRecord(
                    userId,
                    accountType,
                    3, // 冻结
                    6, // 预授权业务类型
                    amount,
                    orderNo,
                    description,
                    generateTransactionNo()
            );

            log.info("冻结用户资金成功: userId={}, amount={}, orderNo={}", userId, amount, orderNo);
            return true;

        } catch (Exception e) {
            log.error("冻结用户资金失败", e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unfreezeBalance(Long userId, BigDecimal amount, Integer accountType, String orderNo, String description) {
        try {
            // TODO: 实现解冻逻辑，需要在WalletAccountMapper中添加unfreezeAmount方法
            // int result = walletAccountMapper.unfreezeAmount(userId, accountType, amount);

            // 临时实现：直接增加余额
            int result = walletAccountMapper.updateBalance(userId, accountType, amount);
            if (result <= 0) {
                return false;
            }

            // 记录解冻流水
            createTransactionRecord(
                    userId,
                    accountType,
                    4, // 解冻
                    6, // 解冻业务类型
                    amount,
                    orderNo,
                    description,
                    generateTransactionNo()
            );

            log.info("解冻用户资金成功: userId={}, amount={}, orderNo={}", userId, amount, orderNo);
            return true;

        } catch (Exception e) {
            log.error("解冻用户资金失败", e);
            return false;
        }
    }

    @Override
    public BigDecimal getAccountBalance(Long userId, Integer accountType) {
        try {
            WalletAccount account = walletAccountMapper.findByUserIdAndType(userId, accountType);
            return account != null ? account.getBalance() : BigDecimal.ZERO;
        } catch (Exception e) {
            log.error("获取账户余额失败", e);
            return BigDecimal.ZERO;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchTransfer(Long fromUserId, List<WalletService.TransferDetail> transfers, String orderNo) {
        try {
            // 计算总金额
            BigDecimal totalAmount = transfers.stream()
                    .map(WalletService.TransferDetail::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // 检查余额
            if (!hasEnoughBalance(fromUserId, totalAmount, 1)) {
                throw new BusinessException(400, "账户余额不足");
            }

            // 批量转账
            for (WalletService.TransferDetail transfer : transfers) {
                // 从源账户扣款
                walletAccountMapper.updateBalance(fromUserId, 1, transfer.getAmount().negate());

                // 向目标账户加款
                walletAccountMapper.updateBalance(transfer.getToUserId(), transfer.getToAccountType(), transfer.getAmount());

                // 记录转出流水
                createTransactionRecord(
                        fromUserId, 1, 2, 8, // 8-转账出
                        transfer.getAmount(), orderNo, "转账至用户" + transfer.getToUserId(),
                        generateTransactionNo()
                );

                // 记录转入流水
                createTransactionRecord(
                        transfer.getToUserId(), transfer.getToAccountType(), 1, 8, // 8-转账入
                        transfer.getAmount(), orderNo, transfer.getDescription(),
                        generateTransactionNo()
                );
            }

            log.info("批量转账成功: fromUserId={}, transfers={}, orderNo={}", fromUserId, transfers.size(), orderNo);
            return true;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("批量转账失败", e);
            throw new BusinessException(500, "批量转账失败: " + e.getMessage());
        }
    }

    // ================== 私有工具方法 ==================

    /**
     * 从汇付同步账户余额到本地数据库
     *
     * @param userId 用户ID
     */
    @Override
    public void syncHuifuAccountBalance(Long userId) {
        try {
            // 1. 获取用户的商户进件信息，查询huifuId（与提现接口保持一致的查询方式）
            MerchantOnboard merchantOnboard = merchantOnboardMapper.selectOne(
                Wrappers.<MerchantOnboard>lambdaQuery()
                    .select(MerchantOnboard::getHuifuId)
                    .eq(MerchantOnboard::getUserId, userId)
                    .last("limit 1")
            );

            if (merchantOnboard == null || StrUtil.isBlank(merchantOnboard.getHuifuId())) {
                log.debug("[汇付余额同步] 用户未完成进件或无huifuId，跳过同步: userId={}", userId);
                return;
            }

            String huifuId = merchantOnboard.getHuifuId();
            log.info("[汇付余额同步] 开始同步，userId={}, huifuId={}", userId, huifuId);

            // 2. 调用汇付接口查询余额
            Result<java.util.List<Map<String, Object>>> result = MerUtil.queryAccountBalance(huifuId);
            if (!result.getSuccess() || result.getData() == null || result.getData().isEmpty()) {
                log.warn("[汇付余额同步] 查询失败或无数据: userId={}, message={}", userId, result.getMessage());
                return;
            }

            // 3. 解析并更新本地数据库
            java.util.List<Map<String, Object>> acctInfoList = result.getData();
            for (Map<String, Object> acctInfo : acctInfoList) {
                String acctType = StrUtil.toString(acctInfo.get("acct_type"));
                String avlBal = StrUtil.toString(acctInfo.get("avl_bal"));      // 可用余额
                String frzBal = StrUtil.toString(acctInfo.get("frz_bal"));      // 冻结余额

                // 账户类型映射：汇付01=基本户 → 本地1=自营账户
                int localAccountType = "01".equals(acctType) ? 1 : ("02".equals(acctType) ? 2 : 0);
                if (localAccountType == 0) {
                    log.debug("[汇付余额同步] 忽略未知账户类型: {}", acctType);
                    continue;
                }

                // 更新本地钱包账户
                WalletAccount walletAccount = walletAccountMapper.findByUserIdAndType(userId, localAccountType);
                if (walletAccount == null) {
                    // 如果本地没有账户记录，创建一个
                    walletAccount = new WalletAccount();
                    walletAccount.setUserId(userId);
                    walletAccount.setAccountType(localAccountType);
                    walletAccount.setBalanceCent(0L);
                    walletAccount.setPendingAmountCent(0L);
                    walletAccount.setFrozenAmountCent(0L);
                    walletAccount.setCreateTime(LocalDateTime.now());
                }

                // 更新余额（汇付返回的是元，需要转换为分）
                BigDecimal avlBalDecimal = new BigDecimal(StrUtil.isBlank(avlBal) ? "0" : avlBal);
                BigDecimal frzBalDecimal = new BigDecimal(StrUtil.isBlank(frzBal) ? "0" : frzBal);

                walletAccount.setBalanceCent(avlBalDecimal.multiply(new BigDecimal("100")).longValue());
                walletAccount.setFrozenAmountCent(frzBalDecimal.multiply(new BigDecimal("100")).longValue());
                walletAccount.setUpdateTime(LocalDateTime.now());

                // 保存或更新
                if (walletAccount.getId() == null) {
                    walletAccountMapper.insert(walletAccount);
                    log.info("[汇付余额同步] 创建账户记录: userId={}, type={}, balance={}",
                        userId, localAccountType, avlBal);
                } else {
                    walletAccountMapper.updateById(walletAccount);
                    log.info("[汇付余额同步] 更新账户余额: userId={}, type={}, balance={}, frozen={}",
                        userId, localAccountType, avlBal, frzBal);
                }
            }

            log.info("[汇付余额同步] 同步完成: userId={}", userId);

        } catch (Exception e) {
            // 同步失败不影响主流程，只记录日志
            log.error("[汇付余额同步] 同步异常，使用本地数据: userId={}", userId, e);
        }
    }

    /**
     * 生成交易流水号
     */
    private String generateTransactionNo() {
        return "TXN" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 6);
    }

    /**
     * 创建交易记录
     */
    private void createTransactionRecord(Long userId, Integer accountType, Integer transactionType,
                                         Integer businessType, BigDecimal amount, String orderNo,
                                         String description, String transactionNo) {
        createTransactionRecord(userId, accountType, transactionType, businessType, amount,
                orderNo, description, transactionNo, null);
    }

    private void createTransactionRecord(Long userId, Integer accountType, Integer transactionType,
                                         Integer businessType, BigDecimal amount, String orderNo,
                                         String description, String transactionNo, String displayRemark) {
        createTransactionRecord(userId, accountType, transactionType, businessType, amount,
                orderNo, description, transactionNo, displayRemark, null);
    }

    private void createTransactionRecord(Long userId, Integer accountType, Integer transactionType,
                                         Integer businessType, BigDecimal amount, String orderNo,
                                         String description, String transactionNo, String displayRemark,
                                         Long relatedId) {
        try {
            // 获取交易前余额
            WalletAccount account = walletAccountMapper.findByUserIdAndType(userId, accountType);
            BigDecimal beforeBalance = account != null ? account.getBalance() : BigDecimal.ZERO;

            // 计算交易后余额
            BigDecimal afterBalance = transactionType == 1 ?
                    beforeBalance.add(amount) : beforeBalance.subtract(amount);

            // 创建交易记录
            TransactionRecord record = new TransactionRecord();
            record.setTransactionNo(transactionNo);
            record.setUserId(userId);
            record.setAccountType(accountType);
            record.setTransactionType(transactionType);
            record.setBusinessType(businessType);
            record.setAmount(amount);
            record.setBalance(afterBalance);
            record.setBeforeBalance(beforeBalance);
            record.setAfterBalance(afterBalance);
            record.setOrderNo(orderNo);
            record.setRelatedId(relatedId);
            if (Integer.valueOf(1).equals(accountType)
                    && Integer.valueOf(1).equals(transactionType)
                    && Integer.valueOf(1).equals(businessType)) {
                record.setLinkedOrderNo(orderNo);
            }
            record.setDescription(description);
            record.setRemark(displayRemark);
            record.setStatus(1); // 成功
            record.setCreateTime(LocalDateTime.now());
            record.setUpdateTime(LocalDateTime.now());

            transactionRecordMapper.insert(record);

        } catch (Exception e) {
            log.error("创建交易记录失败", e);
        }
    }

    /**
     * 根据支付方式获取业务类型
     */
    private Integer getBusinessTypeByPayMethod(String payMethod) {
        switch (payMethod) {
            case "BALANCE":
                return 7; // 余额支付
            case "WECHAT_MP":
                return 1; // 微信支付
            case "ALIPAY_MP":
                return 1; // 支付宝支付
            default:
                return 6; // 其他
        }
    }

    // ================== 提现状态机相关方法 ==================

    @Override
    public List<WithdrawRecordDTO> getWithdrawRecords(Long userId, Integer status, Integer page, Integer size) {
        log.info("查询用户提现记录: userId={}, status={}, page={}, size={}", userId, status, page, size);

        LambdaQueryWrapper<WithdrawRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WithdrawRecord::getUserId, userId);
        if (status != null) {
            wrapper.eq(WithdrawRecord::getStatus, status);
        }
        wrapper.orderByDesc(WithdrawRecord::getCreateTime);
        wrapper.last("LIMIT " + ((page - 1) * size) + ", " + size);

        List<WithdrawRecord> records = withdrawRecordMapper.selectList(wrapper);
        return records.stream().map(this::convertToWithdrawDTO).collect(Collectors.toList());
    }

    @Override
    public WithdrawRecord getWithdrawByNo(String withdrawNo) {
        log.info("根据提现单号查询提现记录: withdrawNo={}", withdrawNo);
        return withdrawRecordMapper.selectByWithdrawNo(withdrawNo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelWithdraw(Long userId, String withdrawNo) {
        log.info("取消提现申请: userId={}, withdrawNo={}", userId, withdrawNo);

        WithdrawRecord record = withdrawRecordMapper.selectByWithdrawNo(withdrawNo);
        if (record == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }

        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.PERMISSION_DENIED, "无权限操作该提现记录");
        }

        if (!record.canCancel()) {
            throw new BusinessException(ErrorCode.WITHDRAW_CANNOT_CANCEL, "当前状态不允许取消");
        }

        // 更新提现记录状态
        record.setStatus(WithdrawRecord.STATUS_CANCELLED);
        record.setUpdateTime(LocalDateTime.now());
        int updateResult = withdrawRecordMapper.updateById(record);
        if (updateResult <= 0) {
            throw new BusinessException(ErrorCode.WITHDRAW_CANCEL_FAILED, "取消提现失败");
        }

        // 解冻资金
        boolean unfreezeResult = unfreezeBalance(userId, record.getAmount(), record.getAccountType(),
                withdrawNo, "提现取消，解冻资金");
        if (!unfreezeResult) {
            log.error("提现取消解冻资金失败: withdrawNo={}, userId={}, amount={}", withdrawNo, userId, record.getAmount());
            // 这里可以考虑补偿机制或者人工处理
        }

        log.info("取消提现成功: withdrawNo={}, userId={}", withdrawNo, userId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditWithdraw(WithdrawAuditDTO auditDTO) {
        log.info("审核提现申请: {}", auditDTO);

        WithdrawRecord record = withdrawRecordMapper.selectById(auditDTO.getId());
        if (record == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }

        if (!record.canAudit()) {
            throw new BusinessException(ErrorCode.WITHDRAW_CANNOT_AUDIT, "当前状态不允许审核");
        }

        // 更新审核信息
        record.setStatus(auditDTO.getAuditResult());
        record.setAuditorId(auditDTO.getAuditorId());
        record.setAuditTime(LocalDateTime.now());
        record.setAuditRemark(auditDTO.getAuditRemark());
        record.setUpdateTime(LocalDateTime.now());

        int updateResult = withdrawRecordMapper.updateById(record);
        if (updateResult <= 0) {
            throw new BusinessException(ErrorCode.WITHDRAW_AUDIT_FAILED, "审核提现失败");
        }

        // 如果审核拒绝，需要解冻资金
        if (auditDTO.getAuditResult() == WithdrawRecord.STATUS_REJECTED) {
            boolean unfreezeResult = unfreezeBalance(record.getUserId(), record.getAmount(),
                    record.getAccountType(), record.getWithdrawNo(), "提现审核拒绝，解冻资金");
            if (!unfreezeResult) {
                log.error("提现审核拒绝解冻资金失败: withdrawNo={}, userId={}, amount={}",
                        record.getWithdrawNo(), record.getUserId(), record.getAmount());
                // 这里可以考虑补偿机制或者人工处理
            }
        }

        log.info("审核提现成功: withdrawNo={}, result={}, auditor={}",
                record.getWithdrawNo(), auditDTO.getAuditResult(), auditDTO.getAuditorId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmTransfer(Long withdrawId, String transferRemark, Long operatorId) {
        log.info("确认打款: withdrawId={}, operatorId={}", withdrawId, operatorId);

        WithdrawRecord record = withdrawRecordMapper.selectById(withdrawId);
        if (record == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }

        if (!record.canTransfer()) {
            throw new BusinessException(ErrorCode.WITHDRAW_CANNOT_TRANSFER, "当前状态不允许打款");
        }

        // 先更新为打款中状态
        record.setStatus(WithdrawRecord.STATUS_TRANSFERRING);
        record.setTransferTime(LocalDateTime.now());
        record.setTransferRemark(transferRemark);
        record.setUpdateTime(LocalDateTime.now());
        withdrawRecordMapper.updateById(record);

        try {
            // 这里应该调用银行API进行实际打款
            // 模拟打款成功
            Thread.sleep(1000); // 模拟网络延迟

            // 打款成功，更新状态
            record.setStatus(WithdrawRecord.STATUS_COMPLETED);
            record.setUpdateTime(LocalDateTime.now());
            withdrawRecordMapper.updateById(record);

            // 实际扣除冻结资金（之前只是冻结，现在实际扣除）
            int deductResult = walletAccountMapper.updateBalance(record.getUserId(),
                    record.getAccountType(), record.getAmount().negate());
            if (deductResult <= 0) {
                log.error("提现扣除资金失败: withdrawNo={}, userId={}, amount={}",
                        record.getWithdrawNo(), record.getUserId(), record.getAmount());
                // 这里需要补偿机制
            }

            // 记录提现成功的交易流水
            createTransactionRecord(
                    record.getUserId(),
                    record.getAccountType(),
                    2, // 支出
                    4, // 提现
                    record.getAmount(),
                    record.getWithdrawNo(),
                    "提现成功",
                    generateTransactionNo()
            );

            log.info("确认打款成功: withdrawNo={}, userId={}, amount={}",
                    record.getWithdrawNo(), record.getUserId(), record.getAmount());
            return true;

        } catch (Exception e) {
            log.error("打款失败: withdrawNo={}", record.getWithdrawNo(), e);
            // 打款失败，回滚状态
            record.setStatus(WithdrawRecord.STATUS_APPROVED);
            record.setTransferTime(null);
            record.setTransferRemark("打款失败: " + e.getMessage());
            record.setUpdateTime(LocalDateTime.now());
            withdrawRecordMapper.updateById(record);
            return false;
        }
    }

    @Override
    public boolean checkDailyWithdrawLimit(Long userId, BigDecimal amount) {
        log.info("检查每日提现限额: userId={}, amount={}", userId, amount);

        // 获取今日已提现金额
        BigDecimal todayAmount = withdrawRecordMapper.getTodayWithdrawAmount(userId);

        // 获取每日限额配置（这里写死，实际应该从配置表读取）
        BigDecimal dailyLimit = new BigDecimal("100000.00");

        // 检查是否超限
        boolean isWithinLimit = todayAmount.add(amount).compareTo(dailyLimit) <= 0;

        log.info("每日提现限额检查结果: userId={}, todayAmount={}, requestAmount={}, dailyLimit={}, result={}",
                userId, todayAmount, amount, dailyLimit, isWithinLimit);

        return isWithinLimit;
    }

    @Override
    public BigDecimal calculateWithdrawFee(BigDecimal amount) {
        // 平台提现不收手续费
        return BigDecimal.ZERO;
    }

    /**
     * 转换WithdrawRecord为WithdrawRecordDTO
     */
    private WithdrawRecordDTO convertToWithdrawDTO(WithdrawRecord record) {
        WithdrawRecordDTO dto = new WithdrawRecordDTO();
        dto.setId(record.getId());
        dto.setWithdrawNo(record.getWithdrawNo());
        dto.setAccountTypeText(record.getAccountType() == 1 ? "自营账户" : "佣金账户");
        dto.setAmount(record.getAmountYuan());
        dto.setFee(record.getFeeYuan());
        dto.setActualAmount(record.getActualAmountYuan());
        dto.setStatus(record.getStatus());
        dto.setStatusText(record.getStatusText());
        dto.setStatusColor(getWithdrawStatusColor(record.getStatus()));
        dto.setAuditRemark(record.getAuditRemark());
        dto.setCanCancel(record.canCancel());

        // 格式化时间
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        if (record.getCreateTime() != null) {
            dto.setCreateTime(record.getCreateTime().format(formatter));
        }
        if (record.getAuditTime() != null) {
            dto.setAuditTime(record.getAuditTime().format(formatter));
        }
        if (record.getTransferTime() != null) {
            dto.setTransferTime(record.getTransferTime().format(formatter));
        }
        if (record.getCompleteTime() != null) {
            dto.setCompleteTime(record.getCompleteTime().format(formatter));
        }

        // 获取银行卡信息
        BankCard bankCard = bankCardMapper.selectById(record.getBankCardId());
        if (bankCard != null) {
            String cardInfo = bankCard.getBankName() + "(****" +
                    bankCard.getCardNumber().substring(bankCard.getCardNumber().length() - 4) + ")";
            dto.setBankCardInfo(cardInfo);
        }

        return dto;
    }

    @Override
    public WithdrawRecordDTO getWithdrawDetailById(Long id, Long userId) {
        WithdrawRecord record = withdrawRecordMapper.selectById(id);
        if (record == null) {
            return null;
        }
        // 权限校验
        if (!record.getUserId().equals(userId)) {
            return null;
        }
        return convertToWithdrawDTO(record);
    }

    /**
     * 获取提现状态颜色
     */
    private String getWithdrawStatusColor(Integer status) {
        switch (status) {
            case 1:
                return "orange";   // 申请中
            case 2:
                return "blue";     // 审核通过
            case 3:
                return "red";      // 审核拒绝
            case 4:
                return "purple";   // 打款中
            case 5:
                return "green";    // 已完成
            case 6:
                return "gray";     // 已取消
            default:
                return "gray";
        }
    }

    /**
     * 转换BankCard为BankCardDTO
     */
    private BankCardDTO convertToBankCardDTO(BankCard bankCard) {
        BankCardDTO dto = new BankCardDTO();
        dto.setId(bankCard.getId());
        dto.setBankName(bankCard.getBankName());
        dto.setCardNumberMasked(bankCardValidationService.maskCardNumber(bankCard.getCardNumber()));
        dto.setHolderNameMasked(bankCardValidationService.maskHolderName(bankCard.getCardHolder()));
        dto.setIsDefault(bankCard.getIsDefault() != null && bankCard.getIsDefault() == 1);
        dto.setStatus(bankCard.getStatus());
        dto.setStatusText(bankCard.getStatus() != null && bankCard.getStatus() == 1 ? "正常" : "已禁用");
        dto.setCanDelete(canDeleteBankCard(bankCard));

        // 获取银行信息
        BankCardValidationService.BankInfo bankInfo = bankCardValidationService.getBankInfo(bankCard.getCardNumber());
        if (bankInfo != null) {
            dto.setCardType(bankInfo.getCardType());
            dto.setBankIcon(bankInfo.getIconUrl());
        } else {
            dto.setCardType("储蓄卡");
            dto.setBankIcon("/icons/default.png");
        }

        // 格式化时间（添加空值保护）
        if (bankCard.getCreateTime() != null) {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            dto.setCreateTime(bankCard.getCreateTime().format(formatter));
        } else {
            dto.setCreateTime("");
        }

        return dto;
    }

    /**
     * 检查银行卡是否可以删除
     */
    private boolean canDeleteBankCard(BankCard bankCard) {
        // 检查是否有未完成的提现申请
        LambdaQueryWrapper<WithdrawRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WithdrawRecord::getUserId, bankCard.getUserId())
                .eq(WithdrawRecord::getBankCardId, bankCard.getId())
                .in(WithdrawRecord::getStatus, WithdrawRecord.STATUS_PENDING,
                        WithdrawRecord.STATUS_APPROVED, WithdrawRecord.STATUS_TRANSFERRING);

        long pendingCount = withdrawRecordMapper.selectCount(wrapper);
        return pendingCount == 0;
    }

    /**
     * 解析时间字符串
     */
    private LocalDateTime parseDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return null;
        }

        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            return LocalDateTime.parse(dateTimeStr, formatter);
        } catch (Exception e) {
            try {
                // 尝试只解析日期部分
                DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
                return LocalDateTime.parse(dateTimeStr + " 00:00:00",
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            } catch (Exception ex) {
                log.warn("解析时间失败: {}", dateTimeStr, ex);
                return null;
            }
        }
    }

    /**
     * 转换业务类型统计数据
     */
    private TransactionStatisticsDTO.BusinessTypeStatistics convertToBusinessTypeStats(Map<String, Object> data) {
        TransactionStatisticsDTO.BusinessTypeStatistics stats = new TransactionStatisticsDTO.BusinessTypeStatistics();

        Object businessTypeValue = data.get("business_type");
        Integer businessType = businessTypeValue == null ? null
                : Integer.valueOf(businessTypeValue.toString());
        BigDecimal totalAmount = (BigDecimal) data.get("total_amount");
        Long count = ((Number) data.get("count")).longValue();

        stats.setBusinessType(businessType);
        stats.setBusinessTypeName(getBusinessTypeName(businessType));
        stats.setTotalAmount(totalAmount != null ? totalAmount : BigDecimal.ZERO);
        stats.setCount(count);

        // 计算百分比（这里简化处理，实际应该传入总金额）
        stats.setPercentage("0.0%");

        return stats;
    }

    /**
     * 获取业务类型名称
     */
    private String getBusinessTypeName(Integer businessType) {
        if (businessType == null) {
            return "未知";
        }

        switch (businessType) {
            case 1:
                return "商品销售";
            case 2:
                return "佣金收入";
            case 3:
                return "充值";
            case 4:
                return "提现";
            case 5:
                return "退款";
            case 6:
                return "其他";
            case 7:
                return "余额支付";
            case 8:
                return "转账";
            default:
                return "未知";
        }
    }

    /**
     * 获取交易类型名称
     */
    private String getTransactionTypeName(Long recordId) {
        // 这里应该根据 recordId 查询原始数据获取 transactionType
        // 为了简化，这里直接返回默认值
        return "未知";
    }

    // ================== 支付回调处理相关方法 ==================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleRechargeCallback(String rechargeNo, String thirdPayNo, BigDecimal amount) {
        log.info("处理充值成功回调: rechargeNo={}, thirdPayNo={}, amount={}", rechargeNo, thirdPayNo, amount);

        // TODO: 查询充值记录
        // RechargeRecord record = rechargeRecordMapper.selectByRechargeNo(rechargeNo);

        // TODO: 检查充值记录状态，防止重复处理

        // TODO: 更新充值记录状态
        // record.setStatus(RechargeRecord.STATUS_SUCCESS);
        // record.setThirdPayNo(thirdPayNo);
        // record.setSuccessTime(LocalDateTime.now());
        // rechargeRecordMapper.updateById(record);

        // TODO: 增加用户账户余额
        // addBalance(record.getUserId(), amount, record.getAccountType(), rechargeNo, "充值成功");

        // TODO: 记录交易流水
        // createTransactionRecord(
        //     record.getUserId(),
        //     record.getAccountType(),
        //     1, // 收入
        //     3, // 充值
        //     amount,
        //     rechargeNo,
        //     "充值成功",
        //     generateTransactionNo()
        // );

        log.info("充值回调处理完成: rechargeNo={}", rechargeNo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleWithdrawCallback(String withdrawNo, String status, String thirdTransferNo, String failReason) {
        log.info("处理提现回调: withdrawNo={}, status={}, thirdTransferNo={}, failReason={}",
                withdrawNo, status, thirdTransferNo, failReason);

        WithdrawRecord record = withdrawRecordMapper.selectByWithdrawNo(withdrawNo);
        if (record == null) {
            log.error("提现记录不存在: withdrawNo={}", withdrawNo);
            throw new BusinessException(ErrorCode.WITHDRAW_NOT_FOUND, "提现记录不存在");
        }

        if ("SUCCESS".equals(status)) {
            // 提现成功
            record.setStatus(WithdrawRecord.STATUS_COMPLETED);
            // 记录第三方打款编号到备注
            String remark = record.getTransferRemark();
            record.setTransferRemark((remark == null ? "" : (remark + "; ")) + "thirdTransferNo=" + thirdTransferNo);
            record.setTransferTime(LocalDateTime.now());
            record.setUpdateTime(LocalDateTime.now());

            // 实际扣除冻结资金
            int deductResult = walletAccountMapper.updateBalance(record.getUserId(),
                    record.getAccountType(), record.getAmountYuan().negate());
            if (deductResult <= 0) {
                log.error("提现扣除资金失败: withdrawNo={}, userId={}, amount={}",
                        withdrawNo, record.getUserId(), record.getAmountYuan());
                throw new BusinessException(ErrorCode.BALANCE_UPDATE_FAILED, "扣除资金失败");
            }

            // 记录提现成功的交易流水
            createTransactionRecord(
                    record.getUserId(),
                    record.getAccountType(),
                    2, // 支出
                    4, // 提现
                    record.getAmountYuan(),
                    withdrawNo,
                    "提现成功",
                    generateTransactionNo()
            );

            log.info("提现成功处理完成: withdrawNo={}", withdrawNo);

        } else {
            // 提现失败：回退到可再次打款的状态（与 confirmTransfer 失败策略保持一致）
            record.setStatus(WithdrawRecord.STATUS_APPROVED);
            record.setTransferRemark("提现失败: " + failReason);
            record.setUpdateTime(LocalDateTime.now());

            // 解冻资金
            boolean unfreezeResult = unfreezeBalance(record.getUserId(), record.getAmountYuan(),
                    record.getAccountType(), withdrawNo, "提现失败，解冻资金");
            if (!unfreezeResult) {
                log.error("提现失败解冻资金失败: withdrawNo={}, userId={}, amount={}",
                        withdrawNo, record.getUserId(), record.getAmountYuan());
            }

            log.info("提现失败处理完成: withdrawNo={}, reason={}", withdrawNo, failReason);
        }

        // 更新提现记录
        int updateResult = withdrawRecordMapper.updateById(record);
        if (updateResult <= 0) {
            log.error("更新提现记录失败: withdrawNo={}", withdrawNo);
            throw new BusinessException(ErrorCode.WITHDRAW_AUDIT_FAILED, "更新提现记录失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleSplitAccountCallback(String orderNo, String merchantId, BigDecimal amount, String status) {
        log.info("处理分账回调: orderNo={}, merchantId={}, amount={}, status={}",
                orderNo, merchantId, amount, status);

        if ("SUCCESS".equals(status)) {
            // 分账成功，给商家增加佣金账户余额
            Long merchantUserId = Long.valueOf(merchantId);

            // 增加商家佣金账户余额
            boolean addResult = addBalance(merchantUserId, amount, 2, orderNo, "订单分账");
            if (!addResult) {
                log.error("分账增加商家余额失败: orderNo={}, merchantId={}, amount={}",
                        orderNo, merchantId, amount);
                throw new BusinessException(ErrorCode.SPLIT_ACCOUNT_FAILED, "分账失败");
            }

            // 记录分账交易流水
            createTransactionRecord(
                    merchantUserId,
                    2, // 佣金账户
                    1, // 收入
                    2, // 佣金收入
                    amount,
                    orderNo,
                    "订单分账收入",
                    generateTransactionNo()
            );

            log.info("分账成功处理完成: orderNo={}, merchantId={}", orderNo, merchantId);

        } else {
            log.warn("分账失败: orderNo={}, merchantId={}, amount={}", orderNo, merchantId, amount);
            // 分账失败的处理逻辑
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createDailySettlementTask(LocalDateTime settlementDate) {
        log.info("创建日终汇总任务: settlementDate={}", settlementDate);

        // TODO: 创建日终汇总任务记录
        // SettlementTask task = new SettlementTask();
        // task.setSettlementDate(settlementDate.toLocalDate());
        // task.setTaskType(1); // 日终汇总
        // task.setStatus(1); // 待执行
        // task.setCreateTime(LocalDateTime.now());
        // settlementTaskMapper.insert(task);

        log.info("日终汇总任务创建完成: settlementDate={}", settlementDate);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void executeDailySettlement(LocalDate settlementDate) {
        log.info("执行日终汇总: settlementDate={}", settlementDate);

        try {
            // 1. 统计当日交易总额
            BigDecimal dailyTotalAmount = transactionRecordMapper
                    .getDailyTotalAmount(settlementDate);

            // 2. 统计当日各业务类型交易金额
            List<Map<String, Object>> businessStats = transactionRecordMapper
                    .getDailyBusinessStats(settlementDate);

            // 3. 统计当日提现总额
            BigDecimal dailyWithdrawAmount = withdrawRecordMapper
                    .getDailyWithdrawAmount(settlementDate);

            // 4. 统计当日充值总额
            // BigDecimal dailyRechargeAmount = rechargeRecordMapper
            //         .getDailyRechargeAmount(settlementDate);

            // 5. 生成汇总报表
            // DailySettlementReport report = new DailySettlementReport();
            // report.setSettlementDate(settlementDate);
            // report.setTotalAmount(dailyTotalAmount);
            // report.setWithdrawAmount(dailyWithdrawAmount);
            // report.setRechargeAmount(dailyRechargeAmount);
            // report.setBusinessStats(JSON.toJSONString(businessStats));
            // report.setCreateTime(LocalDateTime.now());
            // settlementReportMapper.insert(report);

            log.info("日终汇总执行完成: settlementDate={}, totalAmount={}, withdrawAmount={}",
                    settlementDate, dailyTotalAmount, dailyWithdrawAmount);

        } catch (Exception e) {
            log.error("日终汇总执行失败: settlementDate={}", settlementDate, e);
            throw new BusinessException(ErrorCode.ERROR, "日终汇总执行失败: " + e.getMessage());
        }

    }

    /**
     * 增加账户余额（最小实现，仅更新余额）
     */
    private boolean addBalance(Long userId, BigDecimal amount, int accountType, String orderNo, String description) {
        try {
            int result = walletAccountMapper.updateBalance(userId, accountType, amount);
            return result > 0;
        } catch (Exception e) {
            log.error("增加账户余额失败: userId={}, amount={}, accountType={}, orderNo={}", userId, amount, accountType, orderNo, e);
            return false;
        }
    }

    /**
     * 创建测试交易记录
     * 用于开发和测试环境生成模拟数据
     *
     * @param userId 用户ID
     */
    @Override
    public void createTestTransactionRecords(Long userId) {
        log.info("为用户{}创建测试交易记录", userId);
        // TODO: 实现测试数据生成逻辑
        // 1. 生成多条不同类型的交易记录
        // 2. 包含收入、支出、冻结、解冻等各种场景
        // 3. 覆盖不同的业务类型
        log.info("测试交易记录创建完成(当前为空实现)");
    }

}
