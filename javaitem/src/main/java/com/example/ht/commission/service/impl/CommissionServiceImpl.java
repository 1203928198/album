package com.example.ht.commission.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.commission.dto.*;
import com.example.ht.commission.entity.CommissionAccount;
import com.example.ht.commission.entity.CommissionRecord;
import com.example.ht.commission.entity.CommissionWithdraw;
import com.example.ht.commission.entity.UserReferral;
import com.example.ht.commission.enums.CommissionSourceType;
import com.example.ht.dto.WechatWithdrawResponseDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.TransactionRecord;
import com.example.ht.enums.OrderType;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.commission.mapper.CommissionAccountMapper;
import com.example.ht.commission.mapper.CommissionRecordMapper;
import com.example.ht.commission.mapper.CommissionWithdrawMapper;
import com.example.ht.commission.mapper.UserReferralMapper;
import com.example.ht.commission.mapper.CommissionDailyStatsMapper;
import com.example.ht.commission.entity.CommissionDailyStats;
import com.example.ht.commission.dto.DailyCommissionStatsDTO;
import com.example.ht.commission.dto.AccountBalanceUpdateDTO;
import com.example.ht.commission.monitor.CommissionPerformanceMonitor;
import com.example.ht.commission.service.CommissionService;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.exception.BusinessException;
import com.example.ht.membership.service.CommissionConfigService;
import com.example.ht.service.OrderService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.websocket.WebSocketService;

import com.example.ht.mapper.TransactionRecordMapper;
import cn.hutool.crypto.SecureUtil;
import org.springframework.web.client.RestTemplate;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.user.service.WeChatService;
import java.util.stream.Collectors;
import java.util.Arrays;

/**
 * 佣金服务实现
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommissionServiceImpl implements CommissionService {

    private final UserReferralMapper userReferralMapper;
    private final CommissionRecordMapper commissionRecordMapper;
    private final CommissionAccountMapper commissionAccountMapper;
    private final CommissionWithdrawMapper commissionWithdrawMapper;
    private final CommissionDailyStatsMapper commissionDailyStatsMapper;
    private final CommissionPerformanceMonitor performanceMonitor;
    private final UserMapper userMapper;
    private final AdminPackageMapper adminPackageMapper;
    private final CommissionConfigService commissionConfigService;
    private final TransactionRecordMapper transactionRecordMapper;
    private final RestTemplate restTemplate;
    private final SystemConfigService systemConfigService;
    private final WeChatService weChatService;


    private final OrderService orderService;
    private final WebSocketService webSocketService;
    private final com.example.ht.push.service.PushNotificationService pushNotificationService;

    @Value("${wechat.pay.withdraw-api-url:https://api.mch.weixin.qq.com/mmpaymkttransfers/promotion/transfers}")
    private String wechatWithdrawApiUrl;

    // 从配置文件读取佣金比例
    @Value("${commission.level1-rate:0.10}")
    private BigDecimal level1Rate;

    @Value("${commission.level2-rate:0.05}")
    private BigDecimal level2Rate;

    @Value("${commission.min-withdraw:100}")
    private BigDecimal minWithdrawAmount;

    @Value("${commission.withdraw-fee-rate:0.01}")
    private BigDecimal withdrawFeeRate;

    @Override
    public ReferralCodeDTO getReferralCode(Long userId) {
        // 查询推荐关系
        UserReferral referral = userReferralMapper.selectByUserId(userId);
        
        if (referral == null) {
            // 如果没有，自动生成
            referral = createReferralForUser(userId);
        }

        // 查询推荐人信息
        User referrer = null;
        if (referral.getReferrerId() != null) {
            referrer = userMapper.selectById(referral.getReferrerId());
        }

        // 统计推荐人数
        Integer directCount = userReferralMapper.countDirectReferrals(userId);
        Integer indirectCount = userReferralMapper.countIndirectReferrals(userId);

        ReferralCodeDTO dto = new ReferralCodeDTO();
        dto.setUserId(userId);
        dto.setReferralCode(referral.getReferralCode());
        dto.setReferrerId(referral.getReferrerId());
        dto.setReferrerNickname(referrer != null ? referrer.getNickname() : null);
        dto.setDirectReferralCount(directCount);
        dto.setIndirectReferralCount(indirectCount);
        dto.setReferralCount(directCount + indirectCount);
        String apiBaseUrl = systemConfigService.getApiBaseUrl();
        if (apiBaseUrl == null || !apiBaseUrl.startsWith("http")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请先配置对外访问域名");
        }
        dto.setReferralLink(org.springframework.web.util.UriComponentsBuilder
                .fromHttpUrl(apiBaseUrl).pathSegment("public", "referral", referral.getReferralCode())
                .build().encode().toUriString());

        return dto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean bindReferrer(Long userId, BindReferrerDTO bindDTO) {
        log.info("用户 {} 绑定推荐人，推荐码: {}, 绑定来源: {}", userId, bindDTO.getReferralCode(), bindDTO.getBindSource());

        // 检查返佣功能是否启用
        if (!commissionConfigService.isCommissionEnabled()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "返佣功能已关闭，暂不支持绑定推荐人");
        }

        // 检查是否已绑定
        UserReferral existingReferral = userReferralMapper.selectByUserId(userId);
        if (existingReferral != null && existingReferral.getReferrerId() != null) {
            throw new BusinessException(ErrorCode.CONFLICT, "您已绑定过推荐人，无法重复绑定");
        }

        // 检查是否为新注册用户（仅注册30分钟内的用户允许绑定推荐人）
        User currentUser = userMapper.selectById(userId);
        if (currentUser == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        LocalDateTime registerTime = currentUser.getCreateTime();
        long minutesSinceRegister = Duration.between(registerTime, LocalDateTime.now()).toMinutes();
        if (minutesSinceRegister > 30) {
            log.info("用户 {} 注册时间 {}，距今 {} 分钟，超过绑定窗口期，拒绝绑定",
                    userId, registerTime, minutesSinceRegister);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "仅新注册用户可绑定推荐人");
        }

        // 根据推荐码查询推荐人
        UserReferral referrerReferral = userReferralMapper.selectByReferralCode(bindDTO.getReferralCode());
        if (referrerReferral == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "推荐码不存在");
        }

        Long referrerId = referrerReferral.getUserId();
        if (referrerId.equals(userId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能填写自己的推荐码");
        }

        // 更新推荐关系
        if (existingReferral == null) {
            existingReferral = createReferralForUser(userId);
        }

        existingReferral.setReferrerId(referrerId);
        existingReferral.setLevel(UserReferral.LEVEL_DIRECT);
        existingReferral.setBindTime(LocalDateTime.now());
        
        // 记录绑定来源
        Integer bindSource = bindDTO.getBindSource();
        if (bindSource == null) {
            bindSource = UserReferral.BIND_SOURCE_OTHER; // 默认为其他来源
        }
        existingReferral.setBindSource(bindSource);
        
        // 构建推荐路径
        String referralPath = String.valueOf(referrerId);
        if (referrerReferral.getReferrerId() != null) {
            // 如果推荐人也有推荐人，加入路径
            referralPath = referrerReferral.getReferrerId() + "," + referrerId;
        }
        existingReferral.setReferralPath(referralPath);

        userReferralMapper.updateById(existingReferral);

        log.info("用户 {} 成功绑定推荐人 {}，绑定来源: {}", userId, referrerId, bindSource);

        // 通过WebSocket通知推荐人有新用户绑定
        try {
            User newUser = userMapper.selectById(userId);
            Map<String, Object> notification = new HashMap<>();
            notification.put("type", "new_referral");
            notification.put("userId", userId);
            notification.put("nickname", newUser != null ? newUser.getNickname() : "");
            notification.put("avatar", newUser != null ? newUser.getAvatarName() : "");
            notification.put("bindTime", LocalDateTime.now().toString());
            webSocketService.sendToUser(referrerId, "/queue/referral-new", notification);
        } catch (Exception e) {
            log.warn("推送新用户绑定通知失败: referrerId={}, error={}", referrerId, e.getMessage());
        }

        return true;
    }

    @Override
    public ReferralStatsDTO getReferralStats(Long userId) {
        UserReferral referral = userReferralMapper.selectByUserId(userId);
        if (referral == null) {
            referral = createReferralForUser(userId);
        }

        ReferralStatsDTO stats = new ReferralStatsDTO();
        stats.setUserId(userId);
        stats.setReferralCode(referral.getReferralCode());
        
        // 统计推荐人数
        Integer directCount = userReferralMapper.countDirectReferrals(userId);
        Integer indirectCount = userReferralMapper.countIndirectReferrals(userId);
        stats.setDirectReferralCount(directCount);
        stats.setIndirectReferralCount(indirectCount);
        stats.setTotalReferralCount(directCount + indirectCount);

        // 统计佣金
        stats.setTotalCommission(commissionRecordMapper.sumTotalCommission(userId));
        stats.setMonthCommission(commissionRecordMapper.sumMonthCommission(userId));

        // 获取最近推荐用户列表
        List<Map<String, Object>> recentUsers = userReferralMapper.selectDirectReferrals(userId, 10);
        List<ReferralStatsDTO.ReferralUserDTO> referralUsers = recentUsers.stream()
                .map(map -> {
                    ReferralStatsDTO.ReferralUserDTO user = new ReferralStatsDTO.ReferralUserDTO();
                    user.setUserId(getLong(map.get("user_id")));
                    user.setNickname((String) map.get("nickname"));
                    // 处理头像URL：拼接完整域名前缀
                    String avatarName = (String) map.get("avatar_name");
                    if (avatarName != null && !avatarName.isEmpty()) {
                        if (!avatarName.startsWith("http://") && !avatarName.startsWith("https://")) {
                            String cleanName = avatarName.replaceFirst("^/uploads/", "");
                            avatarName = systemConfigService.getFileBaseUrl() + "/" + cleanName;
                        }
                    }
                    user.setAvatar(avatarName);
                    user.setLevel(getInteger(map.get("level")));
                    user.setBindTime(formatDateTime(map.get("bind_time")));
                    return user;
                })
                .collect(Collectors.toList());
        stats.setRecentReferrals(referralUsers);

        return stats;
    }

    @Override
    public PageResult<ReferralStatsDTO.ReferralUserDTO> getReferralList(Long userId, Integer page, Integer size) {
        // 总数
        Integer total = userReferralMapper.countDirectReferrals(userId);
        if (total == null || total == 0) {
            return new PageResult<>(java.util.Collections.emptyList(), 0L, page, size);
        }

        int offset = (page - 1) * size;
        List<Map<String, Object>> rows = userReferralMapper.selectDirectReferralsPage(userId, offset, size);

        List<ReferralStatsDTO.ReferralUserDTO> list = rows.stream()
                .map(map -> {
                    ReferralStatsDTO.ReferralUserDTO user = new ReferralStatsDTO.ReferralUserDTO();
                    user.setUserId(getLong(map.get("user_id")));
                    user.setNickname((String) map.get("nickname"));
                    String avatarName = (String) map.get("avatar_name");
                    if (avatarName != null && !avatarName.isEmpty()) {
                        if (!avatarName.startsWith("http://") && !avatarName.startsWith("https://")) {
                            String cleanName = avatarName.replaceFirst("^/uploads/", "");
                            avatarName = systemConfigService.getFileBaseUrl() + "/" + cleanName;
                        }
                    }
                    user.setAvatar(avatarName);
                    user.setLevel(getInteger(map.get("level")));
                    user.setBindTime(formatDateTime(map.get("bind_time")));
                    return user;
                })
                .collect(Collectors.toList());

        return new PageResult<>(list, (long) total, page, size);
    }

    @Override
    public CommissionSummaryDTO getCommissionSummary(Long userId) {
        // 获取佣金账户
        CommissionAccount account = getOrCreateAccount(userId);

        CommissionSummaryDTO summary = new CommissionSummaryDTO();
        summary.setTotalCommission(account.getTotalCommission());
        summary.setAvailableBalance(account.getAvailableBalance());
        summary.setFrozenBalance(account.getFrozenBalance());
        summary.setPendingCommission(commissionRecordMapper.sumPendingCommission(userId));
        summary.setWithdrawnAmount(account.getWithdrawnAmount());
        summary.setMonthCommission(commissionRecordMapper.sumMonthCommission(userId));
        summary.setTodayCommission(commissionRecordMapper.sumTodayCommission(userId));

        // 统计推荐人数
        Integer directCount = userReferralMapper.countDirectReferrals(userId);
        Integer indirectCount = userReferralMapper.countIndirectReferrals(userId);
        summary.setDirectReferralCount(directCount);
        summary.setIndirectReferralCount(indirectCount);
        summary.setTotalReferralCount(directCount + indirectCount);

        return summary;
    }

    @Override
    public PageResult<CommissionEarningsDTO> getEarningsList(
            Long userId, Integer page, Integer size, String commissionType, Integer status) {
        
        Page<Map<String, Object>> pageObj = new Page<>(page, size);
        IPage<Map<String, Object>> result = commissionRecordMapper.selectEarningsPage(
                pageObj, userId, commissionType, null, null, status, null, null);

        List<CommissionEarningsDTO> dtoList = result.getRecords().stream()
                .map(this::convertToEarningsDTO)
                .collect(Collectors.toList());

        return new PageResult<>(dtoList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "commissionAccount", key = "#userId")
    public WechatWithdrawResponseDTO applyWithdraw(Long userId, CommissionWithdrawDTO withdrawDTO) {
        log.info("用户 {} 申请提现，金额: {}", userId, withdrawDTO.getWithdrawAmount());

        // 1. 验证用户是否绑定微信
        if (!checkWechatBound(userId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "您还未绑定微信账号，请先绑定微信");
        }

        // 检查提现金额 限制100
//        if (withdrawDTO.getWithdrawAmount().compareTo(minWithdrawAmount) < 0) {
//            throw new BusinessException(ErrorCode.BAD_REQUEST,
//                    "提现金额不能低于" + minWithdrawAmount + "元");
//        }

        // 检查账户余额
        CommissionAccount account = getOrCreateAccount(userId);
        if (account.getAvailableBalance().compareTo(withdrawDTO.getWithdrawAmount()) < 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "可用余额不足");
        }

        // 计算手续费
        BigDecimal feeAmount = withdrawDTO.getWithdrawAmount()
                .multiply(withdrawFeeRate)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal actualAmount = withdrawDTO.getWithdrawAmount().subtract(feeAmount);

        // 冻结余额
        int freezeResult = commissionAccountMapper.freezeBalance(
                userId, withdrawDTO.getWithdrawAmount(), account.getVersion());
        if (freezeResult == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "余额冻结失败，请重试");
        }

        // ★ 判断是否需要人工审核（使用佣金专用配置）
        String autoPayConfig = systemConfigService.getConfigValueByKey("commission_withdraw_auto_pay");
        boolean autoPayEnabled = "true".equalsIgnoreCase(autoPayConfig != null ? autoPayConfig : "true");

        String thresholdConfig = systemConfigService.getConfigValueByKey("commission_withdraw_threshold");
        BigDecimal threshold = new BigDecimal(thresholdConfig != null ? thresholdConfig : "500");

        boolean needReview = false;
        if (!autoPayEnabled) {
            needReview = true; // 自动打款关闭，全部需要审核
        } else if (withdrawDTO.getWithdrawAmount().compareTo(threshold) >= 0) {
            needReview = true; // 大于等于阈值需要审核
        }

        // 6. 创建佣金提现记录（只写 commission_withdraw，不写 withdraw_record）
        CommissionWithdraw withdraw = new CommissionWithdraw();
        withdraw.setWithdrawNo("WD" + System.currentTimeMillis() + "U" + userId);
        withdraw.setUserId(userId);
        withdraw.setWithdrawAmount(withdrawDTO.getWithdrawAmount());
        withdraw.setFeeAmount(feeAmount);
        withdraw.setActualAmount(actualAmount);
        withdraw.setWithdrawType(withdrawDTO.getWithdrawType());
        withdraw.setBankCardId(withdrawDTO.getBankCardId());
        withdraw.setRemark(withdrawDTO.getRemark());

        // 先设初始状态
        if (needReview) {
            withdraw.setStatus(CommissionWithdraw.STATUS_PENDING); // 0=待审核
        } else {
            withdraw.setStatus(CommissionWithdraw.STATUS_PROCESSING); // 1=处理中
        }
        commissionWithdrawMapper.insert(withdraw);

        // ★ 不需要审核时直接调用微信打款
        String v3PackageInfo = null;
        long deductAmountCent = withdrawDTO.getWithdrawAmount().multiply(new BigDecimal("100")).longValue();
        long availableBalanceCent = account.getAvailableBalance().multiply(new BigDecimal("100")).longValue();

        if (!needReview) {
            String transferVersion = getTransferApiVersion();
            log.info("当前微信转账API版本: {}", transferVersion);

            if ("V3".equals(transferVersion)) {
                // ========== V3 新版商家转账 ==========
                try {
                    String packageInfo = callWechatEnterprisePaymentV3(userId, withdraw);
                    v3PackageInfo = packageInfo;

                    // V3：API调用成功只是受理，等用户确认收款后才到账
                    withdraw.setStatus(CommissionWithdraw.STATUS_PROCESSING); // 1=处理中
                    withdraw.setPackageInfo(packageInfo); // 存储packageInfo，用户取消后可重新获取
                    withdraw.setRemark("V3商家转账已受理，等待用户确认收款");
                    commissionWithdrawMapper.updateById(withdraw);

                    // 创建交易记录
                    TransactionRecord transactionRecord = new TransactionRecord();
                    transactionRecord.setTransactionNo(withdraw.getThirdPartyOrderNo());
                    transactionRecord.setUserId(userId);
                    transactionRecord.setAccountType(2);
                    transactionRecord.setTransactionType(2); // 2=支出
                    transactionRecord.setBusinessType(4);    // 4=提现
                    transactionRecord.setAmountCent(deductAmountCent);
                    transactionRecord.setAfterBalanceCent(availableBalanceCent - deductAmountCent);
                    transactionRecord.setOrderNo(withdraw.getWithdrawNo());
                    transactionRecord.setDescription("微信零钱提现(V3-待确认)");
                    transactionRecord.setStatus(0); // 0=处理中
                    transactionRecord.setCreateTime(LocalDateTime.now());
                    transactionRecordMapper.insert(transactionRecord);

                    log.info("[V3] 商家转账已受理，提现单号: {}, 等待用户确认收款", withdraw.getWithdrawNo());

                } catch (Exception e) {
                    log.error("[V3] 调用微信商家转账API失败", e);
                    withdraw.setStatus(CommissionWithdraw.STATUS_REJECTED); // 失败
                    withdraw.setRemark(e.getMessage());
                    commissionWithdrawMapper.updateById(withdraw);
                    throw new BusinessException(ErrorCode.ERROR, "提现失败: " + e.getMessage());
                }
            } else {
                // ========== V2 企业付款到零钱 ==========
                try {
                    String wechatPaymentNo = callWechatEnterprisePayment(userId, withdraw);

                    TransactionRecord transactionRecord = new TransactionRecord();
                    transactionRecord.setTransactionNo(wechatPaymentNo);
                    transactionRecord.setUserId(userId);
                    transactionRecord.setAccountType(2);
                    transactionRecord.setTransactionType(2);
                    transactionRecord.setBusinessType(4);
                    transactionRecord.setAmountCent(deductAmountCent);
                    transactionRecord.setAfterBalanceCent(availableBalanceCent - deductAmountCent);
                    transactionRecord.setOrderNo(withdraw.getWithdrawNo());
                    transactionRecord.setDescription("微信零钱提现");
                    transactionRecord.setStatus(1); // 1=成功
                    transactionRecord.setCreateTime(LocalDateTime.now());
                    transactionRecordMapper.insert(transactionRecord);

                    withdraw.setThirdPartyOrderNo(wechatPaymentNo);
                    withdraw.setStatus(CommissionWithdraw.STATUS_COMPLETED); // 2=成功
                    withdraw.setCompleteTime(LocalDateTime.now());
                    commissionWithdrawMapper.updateById(withdraw);

                    log.info("[V2] 微信零钱提现成功，提现单号: {}", withdraw.getWithdrawNo());

                } catch (Exception e) {
                    log.error("[V2] 调用微信企业付款API失败", e);
                    withdraw.setStatus(CommissionWithdraw.STATUS_REJECTED);
                    withdraw.setRemark(e.getMessage());
                    commissionWithdrawMapper.updateById(withdraw);
                    throw new BusinessException(ErrorCode.ERROR, "提现失败: " + e.getMessage());
                }
            }
        } else {
            log.info("佣金提现需人工审核，提现单号: {}, 金额: {}", withdraw.getWithdrawNo(), withdrawDTO.getWithdrawAmount());
        }

        // 10. 构建响应（从 commission_withdraw 读取）
        WechatWithdrawResponseDTO response = new WechatWithdrawResponseDTO();
        response.setWithdrawNo(withdraw.getWithdrawNo());
        response.setWithdrawId(withdraw.getId());
        response.setWechatPaymentNo(withdraw.getThirdPartyOrderNo());
        response.setAmount(withdrawDTO.getWithdrawAmount());
        response.setFee(feeAmount);
        response.setActualAmount(actualAmount);
        response.setStatus(withdraw.getStatus());
        response.setStatusDesc(getStatusDesc(withdraw.getStatus()));
        response.setApplyTime(withdraw.getCreateTime());
        response.setCompleteTime(withdraw.getCompleteTime());
        // V3模式下返回packageInfo、商户号和AppID
        if (v3PackageInfo != null) {
            response.setPackageInfo(v3PackageInfo);
            response.setMchId(systemConfigService.getConfigValueByKey("wechat_pay_config_code"));
            response.setAppId(systemConfigService.getConfigValueByKey("wechat_pay_config_appid"));
        }

        try {
            String statusText = needReview ? "待审核" : "处理中";
            pushNotificationService.sendWithdrawSubscribeNotification(
                    userId, "commission", withdrawDTO.getWithdrawAmount(), withdraw.getWithdrawNo(), statusText);
        } catch (Exception e) {
            log.warn("佣金提现订阅通知发送失败: userId={}", userId, e);
        }

        return response;
    }

    @Override
    public PageResult<CommissionWithdrawRecordDTO> getWithdrawRecords(
            Long userId, Integer page, Integer size, Integer status) {
        
        Page<CommissionWithdraw> pageObj = new Page<>(page, size);
        IPage<CommissionWithdraw> result = commissionWithdrawMapper.selectWithdrawPage(
                pageObj, userId, status);

        // 当前用户信息（提现记录只会返回自己的数据）
        User user = userMapper.selectById(userId);
        final String nickname;
        final String avatar;
        final String phone;
        final boolean userDeleted;
        if (user != null) {
            nickname = (user.getNickname() != null && !user.getNickname().trim().isEmpty())
                    ? user.getNickname() : "用户" + userId;
            phone = user.getPhone();
            String avatarValue = user.getAvatarUrl();
            if ((avatarValue == null || avatarValue.isEmpty())
                    && user.getAvatarName() != null && !user.getAvatarName().isEmpty()) {
                String avatarName = user.getAvatarName().replaceFirst("^/uploads/", "");
                avatarValue = systemConfigService.getFileBaseUrl() + "/" + avatarName;
            }
            avatar = avatarValue;
            userDeleted = false;
        } else {
            nickname = "用户" + userId;
            avatar = null;
            phone = null;
            userDeleted = true;
        }

        List<CommissionWithdrawRecordDTO> dtoList = result.getRecords().stream()
                .map(withdraw -> {
                    CommissionWithdrawRecordDTO dto = convertToWithdrawRecordDTO(withdraw);
                    dto.setNickname(nickname);
                    dto.setAvatarUrl(avatar);
                    dto.setPhone(phone);
                    dto.setUserDeleted(userDeleted);
                    return dto;
                })
                .collect(Collectors.toList());

        return new PageResult<>(dtoList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void calculateOrderCommission(String orderNo, Long buyerUserId, BigDecimal orderAmount) {
        log.info("计算订单 {} 的佣金，买家: {}, 金额: {}", orderNo, buyerUserId, orderAmount);

        // 检查返佣功能是否启用
        if (!commissionConfigService.isCommissionEnabled()) {
            log.info("返佣功能已关闭，跳过订单 {} 的佣金计算", orderNo);
            return;
        }

        // 检查是否已计算过
        List<CommissionRecord> existing = commissionRecordMapper.selectByOrderNo(orderNo);
        if (!existing.isEmpty()) {
            log.warn("订单 {} 的佣金已计算，跳过", orderNo);
            return;
        }

        // 查询买家的推荐关系
        UserReferral buyerReferral = userReferralMapper.selectByUserId(buyerUserId);
        if (buyerReferral == null || buyerReferral.getReferrerId() == null) {
            log.info("买家 {} 无推荐人，无需计算佣金", buyerUserId);
            return;
        }

        // 根据订单类型确定返佣比例
        BigDecimal actualLevel1Rate = level1Rate;
        BigDecimal actualLevel2Rate = level2Rate;
        
        // 查询订单信息，判断订单类型
        OrderInfo orderInfo = orderService.getOrderByNoAndUserId(buyerUserId, orderNo);

        // 只有商品(1)、会员(2)、代理商(3)订单才产生佣金，其他类型（卡密购买、赠送等）跳过
        if (Objects.nonNull(orderInfo)) {
            Integer orderType = orderInfo.getOrderType();
            if (orderType != OrderType.PRODUCT.getCode()
                    && orderType != OrderType.MEMBERSHIP.getCode()
                    && orderType != OrderType.AGENT.getCode()) {
                log.info("订单 {} 类型为 {}，不参与佣金计算，跳过", orderNo, orderType);
                return;
            }
        }

        // 如果是会员订单，尝试从返佣配置表获取套餐返佣比例
        if (Objects.nonNull(orderInfo) && orderInfo.getOrderType().equals(OrderType.MEMBERSHIP.getCode())) {
            try {
                Long packageId = orderInfo.getProductId();
                // 优先从返佣配置表获取比例
                com.example.ht.membership.entity.CommissionConfig commissionConfig = 
                    commissionConfigService.getByPackageId(packageId);
                if (commissionConfig != null && commissionConfig.getStatus() == 1) {
                    // 返佣配置表中的比例是百分比值，需要除以100
                    actualLevel1Rate = commissionConfig.getCommissionRate()
                        .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
                    log.info("会员订单 {} 使用返佣配置表比例: {}%", orderNo, commissionConfig.getCommissionRate());
                } else {
                    // 回退到套餐表的返佣比例
                    AdminPackage packageInfo = adminPackageMapper.selectById(packageId);
                    if (packageInfo != null && packageInfo.getRebateRatio() != null) {
                        actualLevel1Rate = packageInfo.getRebateRatio()
                            .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
                        log.info("会员订单 {} 使用套餐表返佣比例: {}%", orderNo, packageInfo.getRebateRatio());
                    } else {
                        log.info("会员订单 {} 使用默认返佣比例: {}", orderNo, actualLevel1Rate);
                    }
                }
            } catch (Exception e) {
                log.warn("获取套餐返佣比例失败，使用默认比例: {}", e.getMessage());
            }
        } else if (Objects.nonNull(orderInfo) && orderInfo.getOrderType().equals(OrderType.AGENT.getCode())) {
            // ★ 代理商订单：从 commission_config (config_type=2) 获取比例
            try {
                Long packageId = orderInfo.getProductId();
                com.example.ht.membership.entity.CommissionConfig commissionConfig =
                    commissionConfigService.getByPackageIdAndType(packageId, com.example.ht.membership.entity.CommissionConfig.CONFIG_TYPE_AGENT);
                if (commissionConfig != null && commissionConfig.getStatus() == 1) {
                    actualLevel1Rate = commissionConfig.getCommissionRate()
                        .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
                    log.info("代理商订单 {} 使用返佣配置表比例: {}%", orderNo, commissionConfig.getCommissionRate());
                } else {
                    log.info("代理商订单 {} 无返佣配置或已禁用，使用默认比例: {}", orderNo, actualLevel1Rate);
                }
            } catch (Exception e) {
                log.warn("获取代理商套餐返佣比例失败，使用默认比例: {}", e.getMessage());
            }
        }

        // 1. 计算一级佣金（直推人）
        Long level1ReferrerId = buyerReferral.getReferrerId();
        BigDecimal level1Commission = orderAmount.multiply(actualLevel1Rate)
                .setScale(2, RoundingMode.HALF_UP);

        CommissionRecord level1Record = new CommissionRecord();
        level1Record.setUserId(level1ReferrerId);
        level1Record.setSourceUserId(buyerUserId);
        level1Record.setOrderNo(orderNo);
        level1Record.setCommissionType(1); // 固定金额
        level1Record.setCommissionLevel(1);
        level1Record.setBaseAmount(orderAmount);
        level1Record.setCommissionRate(actualLevel1Rate);
        level1Record.setCommissionAmount(level1Commission);
        level1Record.setStatus(0); // 待结算
        // ★ 根据订单类型设置结算周期和来源信息
        if (Objects.nonNull(orderInfo) && orderInfo.getOrderType().equals(OrderType.MEMBERSHIP.getCode())) {
            // 会员返现：T+2
            level1Record.setSettleType(1);
            level1Record.setExpectedSettleTime(LocalDateTime.now().plusDays(2));
            level1Record.setSourceType(3); // 会员升级
            level1Record.setSourceId(orderInfo.getProductId() != null ? orderInfo.getProductId() : 0L);
        } else if (Objects.nonNull(orderInfo) && orderInfo.getOrderType().equals(OrderType.AGENT.getCode())) {
            // 代理商返佣：T+2
            level1Record.setSettleType(3);
            level1Record.setExpectedSettleTime(LocalDateTime.now().plusDays(2));
            level1Record.setSourceType(8); // 代理商购买
            level1Record.setSourceId(orderInfo.getProductId() != null ? orderInfo.getProductId() : 0L);
        } else {
            // 交易订单：T+10
            level1Record.setSettleType(2);
            level1Record.setExpectedSettleTime(LocalDateTime.now().plusDays(10));
            level1Record.setSourceType(4); // 商品交易
            level1Record.setSourceId(orderInfo != null && orderInfo.getProductId() != null ? orderInfo.getProductId() : 0L);
        }
        // ★ 写入余额快照（总余额 = 可提现余额 + 待结算金额）
        CommissionAccount l1Account = getOrCreateAccount(level1ReferrerId);
        BigDecimal l1Available = l1Account.getAvailableBalance() != null ? l1Account.getAvailableBalance() : BigDecimal.ZERO;
        LambdaQueryWrapper<CommissionRecord> l1PendingWrapper = new LambdaQueryWrapper<>();
        l1PendingWrapper.eq(CommissionRecord::getUserId, level1ReferrerId)
                        .eq(CommissionRecord::getStatus, 0);
        BigDecimal l1Pending = commissionRecordMapper.selectList(l1PendingWrapper).stream()
                .map(CommissionRecord::getCommissionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal l1TotalBalance = l1Available.add(l1Pending);
        level1Record.setBalanceBefore(l1TotalBalance);
        level1Record.setBalanceAfter(l1TotalBalance.add(level1Commission));

        commissionRecordMapper.insert(level1Record);

        log.info("订单 {} 生成一级佣金: 用户 {} 获得 {} (比例: {})", orderNo, level1ReferrerId, level1Commission, actualLevel1Rate);

        // 2. 计算二级佣金（间推人）—— 已注释掉，代理商订单不产生二级佣金
        /*
        UserReferral level1Referral = userReferralMapper.selectByUserId(level1ReferrerId);
        if (level1Referral != null && level1Referral.getReferrerId() != null) {
            Long level2ReferrerId = level1Referral.getReferrerId();
            BigDecimal level2Commission = orderAmount.multiply(actualLevel1Rate)
                    .setScale(2, RoundingMode.HALF_UP);

            CommissionRecord level2Record = new CommissionRecord();
            level2Record.setUserId(level2ReferrerId);
            level2Record.setSourceUserId(buyerUserId);
            level2Record.setOrderNo(orderNo);
            level2Record.setCommissionType(1); // 固定金额
            level2Record.setCommissionLevel(2);
            level2Record.setBaseAmount(orderAmount);
            level2Record.setCommissionRate(actualLevel1Rate);
            level2Record.setCommissionAmount(level2Commission);
            level2Record.setStatus(0); // 待结算
            // ★ 根据订单类型设置结算周期和来源信息（与一级佣金一致）
            if (Objects.nonNull(orderInfo) && orderInfo.getOrderType().equals(OrderType.MEMBERSHIP.getCode())) {
                level2Record.setSettleType(1);
                level2Record.setExpectedSettleTime(LocalDateTime.now().plusDays(2));
                level2Record.setSourceType(3);
                level2Record.setSourceId(orderInfo.getProductId() != null ? orderInfo.getProductId() : 0L);
            } else if (Objects.nonNull(orderInfo) && orderInfo.getOrderType().equals(OrderType.AGENT.getCode())) {
                level2Record.setSettleType(1);
                level2Record.setExpectedSettleTime(LocalDateTime.now().plusDays(2));
                level2Record.setSourceType(8);
                level2Record.setSourceId(orderInfo.getProductId() != null ? orderInfo.getProductId() : 0L);
            } else {
                level2Record.setSettleType(2);
                level2Record.setExpectedSettleTime(LocalDateTime.now().plusDays(10));
                level2Record.setSourceType(4);
                level2Record.setSourceId(orderInfo != null && orderInfo.getProductId() != null ? orderInfo.getProductId() : 0L);
            }
            // ★ 写入余额快照（总余额 = 可提现余额 + 待结算金额）
            CommissionAccount l2Account = getOrCreateAccount(level2ReferrerId);
            BigDecimal l2Available = l2Account.getAvailableBalance() != null ? l2Account.getAvailableBalance() : BigDecimal.ZERO;
            LambdaQueryWrapper<CommissionRecord> l2PendingWrapper = new LambdaQueryWrapper<>();
            l2PendingWrapper.eq(CommissionRecord::getUserId, level2ReferrerId)
                            .eq(CommissionRecord::getStatus, 0);
            BigDecimal l2Pending = commissionRecordMapper.selectList(l2PendingWrapper).stream()
                    .map(CommissionRecord::getCommissionAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal l2TotalBalance = l2Available.add(l2Pending);
            level2Record.setBalanceBefore(l2TotalBalance);
            level2Record.setBalanceAfter(l2TotalBalance.add(level2Commission));

            commissionRecordMapper.insert(level2Record);

            log.info("订单 {} 生成二级佣金: 用户 {} 获得 {} (比例: {})", orderNo, level2ReferrerId, level2Commission, actualLevel1Rate);
        }
        */
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "commissionAccount", allEntries = true)
    public void settlePendingCommissions(Long userId) {
        log.info("结算待结算佣金，用户: {}", userId);

        LambdaQueryWrapper<CommissionRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CommissionRecord::getStatus, 0); // 待结算
        if (userId != null) {
            wrapper.eq(CommissionRecord::getUserId, userId);
        }
        // ★ 只结算已到预计结算时间的记录
        // expected_settle_time 为空的（存量数据）视为可立即结算
        wrapper.and(w -> w
            .isNull(CommissionRecord::getExpectedSettleTime)
            .or()
            .le(CommissionRecord::getExpectedSettleTime, LocalDateTime.now())
        );

        List<CommissionRecord> pendingRecords = commissionRecordMapper.selectList(wrapper);
        log.info("待结算佣金记录数: {}", pendingRecords.size());

        for (CommissionRecord record : pendingRecords) {
            try {
                // 获取佣金账户
                CommissionAccount account = getOrCreateAccount(record.getUserId());

                // 记录变动前余额快照
                BigDecimal beforeBalance = account.getAvailableBalance();

                // 增加可用余额（使用乐观锁）
                int result = commissionAccountMapper.increaseBalance(
                        record.getUserId(),
                        record.getCommissionAmount(),
                        account.getVersion());

                if (result > 0) {
                    // 更新佣金记录状态 + 余额快照
                    record.setStatus(1); // 已结算
                    record.setSettleTime(LocalDateTime.now());
                    // record.setBalanceBefore(beforeBalance);
                    // record.setBalanceAfter(beforeBalance.add(record.getCommissionAmount()));
                    commissionRecordMapper.updateById(record);

                    log.info("佣金结算成功: 记录ID={}, 用户={}, 金额={}",
                            record.getId(), record.getUserId(), record.getCommissionAmount());
                } else {
                    log.warn("佣金结算失败（乐观锁冲突），将在下次重试: 记录ID={}", record.getId());
                }
            } catch (Exception e) {
                log.error("佣金结算异常: 记录ID={}, 错误: {}", record.getId(), e.getMessage(), e);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditCommissionWithdraw(Long withdrawId, WithdrawAuditDTO auditDTO) {
        log.info("审核佣金提现申请: withdrawId={}, auditResult={}", withdrawId, auditDTO.getAuditResult());
        
        // 1. 查询提现记录
        CommissionWithdraw withdraw = commissionWithdrawMapper.selectById(withdrawId);
        if (withdraw == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "提现记录不存在");
        }
        
        // 2. 状态检查
        if (withdraw.getStatus() != CommissionWithdraw.STATUS_PENDING) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, 
                "当前状态不允许审核，状态: " + withdraw.getStatus());
        }
        
        // 3. 审核通过（1=通过）
        if (auditDTO.getAuditResult() == 1) {
            log.info("提现审核通过，开始调用微信打款: withdrawNo={}, userId={}, amount={}",
                withdraw.getWithdrawNo(), withdraw.getUserId(), withdraw.getWithdrawAmount());

            // 设为处理中（不直接标记完成，等打款结果）
            withdraw.setStatus(CommissionWithdraw.STATUS_PROCESSING);

            // ★ 读取配置判断V2/V3版本（与自动打款保持一致）
            String transferVersion = getTransferApiVersion();
            log.info("审核后打款使用API版本: {}", transferVersion);

            try {
                // 创建交易记录所需的金额信息
                long amountCent = withdraw.getWithdrawAmount().multiply(new BigDecimal("100")).longValue();
                CommissionAccount account = getOrCreateAccount(withdraw.getUserId());
                long balanceCent = account.getAvailableBalance().multiply(new BigDecimal("100")).longValue();

                if ("V3".equals(transferVersion)) {
                    // ========== V3 商家转账：发起后等用户确认收款 ==========
                    String packageInfo = callWechatEnterprisePaymentV3(withdraw.getUserId(), withdraw);

                    // V3调用成功 → 存储packageInfo → 等待用户确认收款 → V3回调处理
                    withdraw.setPackageInfo(packageInfo);
                    withdraw.setRemark("V3商家转账已受理，等待用户确认收款");
                    commissionWithdrawMapper.updateById(withdraw);

                    // 创建交易记录（处理中）
                    TransactionRecord transactionRecord = new TransactionRecord();
                    transactionRecord.setTransactionNo(withdraw.getThirdPartyOrderNo());
                    transactionRecord.setUserId(withdraw.getUserId());
                    transactionRecord.setAccountType(2);
                    transactionRecord.setTransactionType(2);
                    transactionRecord.setBusinessType(4);
                    transactionRecord.setAmountCent(amountCent);
                    transactionRecord.setAfterBalanceCent(balanceCent);
                    transactionRecord.setOrderNo(withdraw.getWithdrawNo());
                    transactionRecord.setDescription("微信零钱提现(V3-审核后打款)");
                    transactionRecord.setStatus(0); // 0=处理中
                    transactionRecord.setCreateTime(LocalDateTime.now());
                    transactionRecordMapper.insert(transactionRecord);

                    log.info("[V3] 审核后打款已受理，等待用户确认: withdrawNo={}", withdraw.getWithdrawNo());

                } else {
                    // ========== V2 企业付款到零钱：打款即时到账 ==========
                    String wechatPaymentNo = callWechatEnterprisePayment(withdraw.getUserId(), withdraw);

                    // V2打款成功，直接完成
                    withdraw.setThirdPartyOrderNo(wechatPaymentNo);
                    withdraw.setStatus(CommissionWithdraw.STATUS_COMPLETED);
                    withdraw.setCompleteTime(LocalDateTime.now());
                    withdraw.setRemark("V2企业付款成功");
                    commissionWithdrawMapper.updateById(withdraw);

                    // 扣减冻结余额
                    int result = commissionAccountMapper.completeWithdraw(
                        withdraw.getUserId(), withdraw.getWithdrawAmount(), account.getVersion());
                    if (result == 0) {
                        throw new BusinessException(ErrorCode.CONFLICT, "账户更新失败，请重试");
                    }
                    evictAccountCache(withdraw.getUserId());

                    // 创建交易记录（成功）
                    TransactionRecord transactionRecord = new TransactionRecord();
                    transactionRecord.setTransactionNo(wechatPaymentNo);
                    transactionRecord.setUserId(withdraw.getUserId());
                    transactionRecord.setAccountType(2);
                    transactionRecord.setTransactionType(2);
                    transactionRecord.setBusinessType(4);
                    transactionRecord.setAmountCent(amountCent);
                    transactionRecord.setAfterBalanceCent(balanceCent - amountCent);
                    transactionRecord.setOrderNo(withdraw.getWithdrawNo());
                    transactionRecord.setDescription("微信零钱提现(V2-审核后打款)");
                    transactionRecord.setStatus(1); // 1=成功
                    transactionRecord.setCreateTime(LocalDateTime.now());
                    transactionRecordMapper.insert(transactionRecord);

                    log.info("[V2] 审核后打款成功: withdrawNo={}", withdraw.getWithdrawNo());
                }

            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                log.error("审核通过后打款失败: withdrawNo={}", withdraw.getWithdrawNo(), e);
                // 打款失败，回退为待审核，让管理员可以重新操作
                withdraw.setStatus(CommissionWithdraw.STATUS_PENDING);
                withdraw.setRemark("打款失败: " + e.getMessage());
                commissionWithdrawMapper.updateById(withdraw);
                throw new BusinessException(ErrorCode.ERROR, "打款失败: " + e.getMessage());
            }
        } 
        // 4. 审核拒绝（2=拒绝）
        else if (auditDTO.getAuditResult() == 2) {
            withdraw.setStatus(CommissionWithdraw.STATUS_REJECTED);
            withdraw.setRejectReason(auditDTO.getRejectReason());
            
            // 获取账户信息（需要version）
            CommissionAccount account = getOrCreateAccount(withdraw.getUserId());
            
            // 解冻余额（冻结 → 可用）
            int result = commissionAccountMapper.unfreezeBalance(
                withdraw.getUserId(),
                withdraw.getWithdrawAmount(),
                account.getVersion()
            );
            
            if (result == 0) {
                throw new BusinessException(ErrorCode.CONFLICT, 
                    "余额解冻失败，请重试（可能是并发操作）");
            }
            
            log.info("提现审核拒绝: withdrawNo={}, userId={}, reason={}", 
                withdraw.getWithdrawNo(), withdraw.getUserId(), auditDTO.getRejectReason());
            
            // 清除用户账户缓存
            evictAccountCache(withdraw.getUserId());
        } 
        else {
            throw new BusinessException(ErrorCode.BAD_REQUEST, 
                "无效的审核结果: " + auditDTO.getAuditResult());
        }
        
        // 5. 更新审核信息
        withdraw.setAuditTime(LocalDateTime.now());
        withdraw.setAuditUserId(auditDTO.getAuditUserId());
        commissionWithdrawMapper.updateById(withdraw);
        
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchAuditCommissionWithdraw(List<Long> withdrawIds, WithdrawAuditDTO auditDTO) {
        log.info("批量审核佣金提现申请: count={}, auditResult={}", 
            withdrawIds.size(), auditDTO.getAuditResult());
        
        int successCount = 0;
        
        for (Long withdrawId : withdrawIds) {
            try {
                auditCommissionWithdraw(withdrawId, auditDTO);
                successCount++;
            } catch (Exception e) {
                log.error("批量审核失败: withdrawId={}, error={}", withdrawId, e.getMessage(), e);
                // 继续处理其他提现记录
            }
        }
        
        log.info("批量审核完成: total={}, success={}, failed={}", 
            withdrawIds.size(), successCount, withdrawIds.size() - successCount);
        
        return successCount;
    }

    @Override
    public PageResult<CommissionWithdrawRecordDTO> getPendingWithdraws(Integer page, Integer size) {
        Page<CommissionWithdraw> pageObj = new Page<>(page, size);
        
        IPage<CommissionWithdraw> result = commissionWithdrawMapper.selectPage(
            pageObj,
            new LambdaQueryWrapper<CommissionWithdraw>()
                .eq(CommissionWithdraw::getStatus, CommissionWithdraw.STATUS_PENDING)
                .orderByAsc(CommissionWithdraw::getCreateTime)
        );
        
        List<CommissionWithdrawRecordDTO> dtoList = result.getRecords().stream()
            .map(this::convertToWithdrawRecordDTO)
            .collect(Collectors.toList());

        return new PageResult<>(dtoList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public PageResult<CommissionWithdrawRecordDTO> getCommissionWithdrawList(
            Integer page, Integer pageSize, Integer status, Long userId, String userNickname,
            LocalDateTime startTime, LocalDateTime endTime) {

        Page<CommissionWithdraw> pageObj = new Page<>(page, pageSize);

        LambdaQueryWrapper<CommissionWithdraw> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(CommissionWithdraw::getStatus, status);
        }
        if (userId != null) {
            wrapper.eq(CommissionWithdraw::getUserId, userId);
        }
        // 昵称模糊搜索：先查用户表拿到匹配的 userId 列表
        if (userNickname != null && !userNickname.trim().isEmpty()) {
            List<User> matchedUsers = userMapper.selectList(
                    new LambdaQueryWrapper<User>().like(User::getNickname, userNickname.trim()));
            if (matchedUsers.isEmpty()) {
                return new PageResult<>(new ArrayList<>(), 0L, (long) page, (long) pageSize);
            }
            List<Long> matchedUserIds = matchedUsers.stream().map(User::getId).collect(Collectors.toList());
            wrapper.in(CommissionWithdraw::getUserId, matchedUserIds);
        }
        if (startTime != null) {
            wrapper.ge(CommissionWithdraw::getCreateTime, startTime);
        }
        if (endTime != null) {
            wrapper.le(CommissionWithdraw::getCreateTime, endTime);
        }
        wrapper.orderByDesc(CommissionWithdraw::getCreateTime);

        IPage<CommissionWithdraw> result = commissionWithdrawMapper.selectPage(pageObj, wrapper);

        List<CommissionWithdrawRecordDTO> dtoList = result.getRecords().stream()
            .map(withdraw -> {
                CommissionWithdrawRecordDTO dto = convertToWithdrawRecordDTO(withdraw);
                // 关联用户信息
                User user = userMapper.selectById(withdraw.getUserId());
                if (user != null) {
                    String nickname = (user.getNickname() != null && !user.getNickname().trim().isEmpty())
                            ? user.getNickname() : "用户" + withdraw.getUserId();
                    dto.setNickname(nickname);
                    dto.setPhone(user.getPhone());
                    String avatar = user.getAvatarUrl();
                    if ((avatar == null || avatar.isEmpty()) && user.getAvatarName() != null && !user.getAvatarName().isEmpty()) {
                        String avatarName = user.getAvatarName().replaceFirst("^/uploads/", "");
                        avatar = systemConfigService.getFileBaseUrl() + "/" + avatarName;
                    }
                    dto.setAvatarUrl(avatar);
                    dto.setUserDeleted(false);
                } else {
                    dto.setNickname("用户" + withdraw.getUserId());
                    dto.setUserDeleted(true);
                }
                return dto;
            })
            .collect(Collectors.toList());

        return new PageResult<>(dtoList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "commissionAccount", allEntries = true)
    public void revokeCommission(String orderNo, String reason) {
        log.info("回收订单 {} 的佣金，原因: {}", orderNo, reason);

        // 1. 查询该订单的所有佣金记录
        List<CommissionRecord> records = commissionRecordMapper.selectByOrderNo(orderNo);
        
        if (records.isEmpty()) {
            log.info("订单 {} 无佣金记录，跳过回收", orderNo);
            return;
        }

        for (CommissionRecord record : records) {
            try {
                // 2. 如果佣金已结算，需要扣减账户余额
                if (record.getStatus() == 1) { // 已结算
                    CommissionAccount account = getOrCreateAccount(record.getUserId());

                    // 记录变动前余额快照
                    BigDecimal beforeBalance = account.getAvailableBalance();

                    // 扣减可用余额和累计佣金（使用乐观锁）
                    int result = commissionAccountMapper.decreaseBalance(
                        record.getUserId(),
                        record.getCommissionAmount(),
                        account.getVersion()
                    );

                    if (result > 0) {
                        // 写入余额快照（扣减）- 已在创建时写入，不再覆盖
                        // record.setBalanceBefore(beforeBalance);
                        // record.setBalanceAfter(beforeBalance.subtract(record.getCommissionAmount()));
                        log.info("扣减用户 {} 佣金账户余额成功: -{}",
                            record.getUserId(), record.getCommissionAmount());
                    } else {
                        log.warn("扣减用户 {} 佣金账户余额失败（乐观锁冲突），记录ID: {}",
                            record.getUserId(), record.getId());
                        // 失败时可以考虑重试或人工处理
                        continue;
                    }
                }

                // 3. 更新佣金记录状态为已取消
                record.setStatus(2); // 已提取
                record.setRemark((record.getRemark() != null ? record.getRemark() + "; " : "") + reason);
                commissionRecordMapper.updateById(record);
                
                log.info("佣金记录已取消: recordId={}, userId={}, amount={}", 
                    record.getId(), record.getUserId(), record.getCommissionAmount());
                
            } catch (Exception e) {
                log.error("回收佣金失败: recordId={}, 错误: {}", record.getId(), e.getMessage(), e);
                // 继续处理其他佣金记录
            }
        }
        
        log.info("订单 {} 佣金回收完成，共处理 {} 条记录", orderNo, records.size());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void generateDailyStats(LocalDate statDate) {
        log.info("生成每日佣金统计: {}", statDate);

        // 检查是否已存在该日期的统计
        CommissionDailyStats existing = commissionDailyStatsMapper.selectByStatDate(statDate);
        if (existing != null) {
            log.info("日期 {} 的统计已存在，跳过生成", statDate);
            return;
        }

        LocalDateTime dayStart = statDate.atStartOfDay();
        LocalDateTime dayEnd = statDate.plusDays(1).atStartOfDay();

        CommissionDailyStats stats = new CommissionDailyStats();
        stats.setStatDate(statDate);

        // 1. 统计新增推荐人数
        Integer newReferralCount = userReferralMapper.countNewReferrals(dayStart, dayEnd);
        stats.setNewReferralCount(newReferralCount);

        // 2. 统计新增直推人数
        Integer newDirectReferralCount = userReferralMapper.countNewDirectReferrals(dayStart, dayEnd);
        stats.setNewDirectReferralCount(newDirectReferralCount);

        // 3. 统计新增间推人数
        Integer newIndirectReferralCount = userReferralMapper.countNewIndirectReferrals(dayStart, dayEnd);
        stats.setNewIndirectReferralCount(newIndirectReferralCount);

        // 4. 统计当日佣金总额
        BigDecimal totalCommissionAmount = commissionRecordMapper.sumCommissionByDate(dayStart, dayEnd);
        stats.setTotalCommissionAmount(totalCommissionAmount);

        // 5. 统计当日直推佣金
        BigDecimal directCommissionAmount = commissionRecordMapper.sumDirectCommissionByDate(dayStart, dayEnd);
        stats.setDirectCommissionAmount(directCommissionAmount);

        // 6. 统计当日间推佣金
        BigDecimal indirectCommissionAmount = commissionRecordMapper.sumIndirectCommissionByDate(dayStart, dayEnd);
        stats.setIndirectCommissionAmount(indirectCommissionAmount);

        // 7. 统计当日结算佣金笔数
        Integer settledCommissionCount = commissionRecordMapper.countSettledCommissionByDate(dayStart, dayEnd);
        stats.setSettledCommissionCount(settledCommissionCount);

        // 8. 统计当日提现申请
        Integer withdrawApplicationCount = commissionWithdrawMapper.countWithdrawByDate(dayStart, dayEnd);
        stats.setWithdrawApplicationCount(withdrawApplicationCount);

        BigDecimal withdrawApplicationAmount = commissionWithdrawMapper.sumWithdrawAmountByDate(dayStart, dayEnd);
        stats.setWithdrawApplicationAmount(withdrawApplicationAmount);

        // 9. 统计当日提现完成
        Integer withdrawCompletedCount = commissionWithdrawMapper.countCompletedWithdrawByDate(dayStart, dayEnd);
        stats.setWithdrawCompletedCount(withdrawCompletedCount);

        BigDecimal withdrawCompletedAmount = commissionWithdrawMapper.sumCompletedWithdrawAmountByDate(dayStart, dayEnd);
        stats.setWithdrawCompletedAmount(withdrawCompletedAmount);

        // 10. 统计活跃推荐人数
        Integer activeReferrerCount = commissionRecordMapper.countActiveReferrersByDate(dayStart, dayEnd);
        stats.setActiveReferrerCount(activeReferrerCount);

        // 11. 计算平均每笔佣金金额
        if (settledCommissionCount > 0) {
            BigDecimal avgCommissionAmount = totalCommissionAmount.divide(
                BigDecimal.valueOf(settledCommissionCount), 2, RoundingMode.HALF_UP);
            stats.setAvgCommissionAmount(avgCommissionAmount);
        } else {
            stats.setAvgCommissionAmount(BigDecimal.ZERO);
        }

        // 12. 计算佣金转化率
        if (newReferralCount > 0) {
            BigDecimal conversionRate = BigDecimal.valueOf(activeReferrerCount)
                .divide(BigDecimal.valueOf(newReferralCount), 4, RoundingMode.HALF_UP);
            stats.setCommissionConversionRate(conversionRate);
        } else {
            stats.setCommissionConversionRate(BigDecimal.ZERO);
        }

        stats.setCreateTime(LocalDateTime.now());
        stats.setUpdateTime(LocalDateTime.now());

        commissionDailyStatsMapper.insert(stats);
        log.info("每日佣金统计生成完成: {}, 新增推荐: {}, 佣金总额: {}", 
            statDate, newReferralCount, totalCommissionAmount);
    }

    @Override
    public DailyCommissionStatsDTO getDailyStats(LocalDate statDate) {
        CommissionDailyStats stats = commissionDailyStatsMapper.selectByStatDate(statDate);
        if (stats == null) {
            return null;
        }

        return convertToDailyStatsDTO(stats);
    }

    @Override
    public List<DailyCommissionStatsDTO> getRecentStats(Integer days) {
        LocalDate startDate = LocalDate.now().minusDays(days - 1);
        List<CommissionDailyStats> statsList = commissionDailyStatsMapper.selectRecentStats(startDate, days);
        
        return statsList.stream()
            .map(this::convertToDailyStatsDTO)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "commissionAccount", allEntries = true)
    public void batchSettlePendingCommissions(Long userId, Integer batchSize) {
        log.info("批量结算待结算佣金，用户: {}, 批次大小: {}", userId, batchSize);
        
        if (batchSize == null || batchSize <= 0) {
            batchSize = 1000; // 默认批次大小
        }

        int offset = 0;
        int totalProcessed = 0;
        int totalSuccess = 0;
        long startTime = System.currentTimeMillis();

        while (true) {
            // 分页查询待结算记录
            List<CommissionRecord> batch = commissionRecordMapper.selectPendingCommissionsPage(offset, batchSize);
            if (batch.isEmpty()) {
                break;
            }

            log.info("处理第 {} 批佣金记录，数量: {}", (offset / batchSize + 1), batch.size());

            // 按用户分组
            Map<Long, List<CommissionRecord>> userGroups = batch.stream()
                .collect(Collectors.groupingBy(CommissionRecord::getUserId));

            // 过滤指定用户
            if (userId != null) {
                userGroups = userGroups.entrySet().stream()
                    .filter(entry -> entry.getKey().equals(userId))
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            }

            // 批量处理每个用户的佣金
            for (Map.Entry<Long, List<CommissionRecord>> entry : userGroups.entrySet()) {
                try {
                    Long currentUserId = entry.getKey();
                    List<CommissionRecord> userRecords = entry.getValue();
                    
                    int successCount = processUserCommissionBatchInternal(currentUserId, userRecords);
                    totalSuccess += successCount;
                    totalProcessed += userRecords.size();
                    
                    log.debug("用户 {} 处理完成: 成功 {}/{}", currentUserId, successCount, userRecords.size());
                } catch (Exception e) {
                    log.error("处理用户 {} 佣金失败", entry.getKey(), e);
                    totalProcessed += entry.getValue().size();
                }
            }

            offset += batchSize;
        }

        long endTime = System.currentTimeMillis();
        long processingTime = endTime - startTime;
        
        // 记录性能监控
        performanceMonitor.recordProcessResult(totalProcessed, totalSuccess, totalProcessed - totalSuccess, processingTime);
        
        log.info("批量结算完成: 总处理 {}, 成功 {}, 耗时 {}ms", 
            totalProcessed, totalSuccess, processingTime);
    }

    @Override
    public Map<Long, CommissionAccount> batchGetOrCreateAccounts(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return new HashMap<>();
        }

        // 批量查询现有账户
        List<CommissionAccount> existingAccounts = commissionAccountMapper.selectByUserIds(userIds);
        Map<Long, CommissionAccount> accountMap = existingAccounts.stream()
            .collect(Collectors.toMap(CommissionAccount::getUserId, account -> account));

        // 创建缺失的账户
        List<CommissionAccount> newAccounts = new ArrayList<>();
        for (Long userId : userIds) {
            if (!accountMap.containsKey(userId)) {
                CommissionAccount newAccount = new CommissionAccount();
                newAccount.setUserId(userId);
                newAccount.setTotalCommission(BigDecimal.ZERO);
                newAccount.setAvailableBalance(BigDecimal.ZERO);
                newAccount.setFrozenBalance(BigDecimal.ZERO);
                newAccount.setWithdrawnAmount(BigDecimal.ZERO);
                newAccount.setVersion(0);
                newAccount.setCreateTime(LocalDateTime.now());
                newAccount.setUpdateTime(LocalDateTime.now());
                
                newAccounts.add(newAccount);
                accountMap.put(userId, newAccount);
            }
        }

        // 批量插入新账户
        if (!newAccounts.isEmpty()) {
            commissionAccountMapper.batchInsert(newAccounts);
            log.info("批量创建 {} 个新账户", newAccounts.size());
        }

        return accountMap;
    }

    @Override
    public List<CommissionRecord> getPendingCommissionsPage(Integer offset, Integer limit) {
        return commissionRecordMapper.selectPendingCommissionsPage(offset, limit);
    }

    @Override
    public int processUserCommissionBatch(Long userId, List<CommissionRecord> records) {
        return processUserCommissionBatchInternal(userId, records);
    }

    /**
     * 处理单个用户的佣金批次（内部方法）
     */
    private int processUserCommissionBatchInternal(Long userId, List<CommissionRecord> records) {
        if (records.isEmpty()) {
            return 0;
        }

        // 获取用户账户信息
        CommissionAccount account = getOrCreateAccount(userId);

        // 准备批量更新数据
        List<AccountBalanceUpdateDTO> balanceUpdates = new ArrayList<>();
        List<Long> recordIds = new ArrayList<>();

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CommissionRecord record : records) {
            totalAmount = totalAmount.add(record.getCommissionAmount());
            recordIds.add(record.getId());
        }

        // 创建账户余额更新
        balanceUpdates.add(new AccountBalanceUpdateDTO(userId, totalAmount, account.getVersion()));

        try {
            // 使用优化后的单用户批量更新
            int updateResult = commissionAccountMapper.increaseBalanceOptimized(userId, totalAmount, account.getVersion());
            if (updateResult > 0) {
                // 使用优化后的单用户批量更新佣金记录
                commissionRecordMapper.batchUpdateSettledStatusByUser(userId, recordIds);

                // 逐条写入余额快照 - 已在创建时写入，不再覆盖
                // BigDecimal runningBalance = account.getAvailableBalance();
                // for (CommissionRecord record : records) {
                //     record.setBalanceBefore(runningBalance);
                //     runningBalance = runningBalance.add(record.getCommissionAmount());
                //     record.setBalanceAfter(runningBalance);
                //     commissionRecordMapper.updateById(record);
                // }

                log.info("用户 {} 批量结算成功: {} 条记录, 总金额: {}", userId, records.size(), totalAmount);
                return records.size();
            } else {
                log.warn("用户 {} 批量结算失败（乐观锁冲突）", userId);
                return 0;
            }
        } catch (Exception e) {
            log.error("用户 {} 批量结算异常", userId, e);
            return 0;
        }
    }

    /**
     * 转换每日统计实体为DTO
     */
    private DailyCommissionStatsDTO convertToDailyStatsDTO(CommissionDailyStats stats) {
        DailyCommissionStatsDTO dto = new DailyCommissionStatsDTO();
        dto.setStatDate(stats.getStatDate());
        dto.setNewReferralCount(stats.getNewReferralCount());
        dto.setNewDirectReferralCount(stats.getNewDirectReferralCount());
        dto.setNewIndirectReferralCount(stats.getNewIndirectReferralCount());
        dto.setTotalCommissionAmount(stats.getTotalCommissionAmount());
        dto.setDirectCommissionAmount(stats.getDirectCommissionAmount());
        dto.setIndirectCommissionAmount(stats.getIndirectCommissionAmount());
        dto.setSettledCommissionCount(stats.getSettledCommissionCount());
        dto.setWithdrawApplicationCount(stats.getWithdrawApplicationCount());
        dto.setWithdrawApplicationAmount(stats.getWithdrawApplicationAmount());
        dto.setWithdrawCompletedCount(stats.getWithdrawCompletedCount());
        dto.setWithdrawCompletedAmount(stats.getWithdrawCompletedAmount());
        dto.setActiveReferrerCount(stats.getActiveReferrerCount());
        dto.setAvgCommissionAmount(stats.getAvgCommissionAmount());
        dto.setCommissionConversionRate(stats.getCommissionConversionRate());
        return dto;
    }

    // ======== 私有辅助方法 ========

    /**
     * 为用户创建推荐关系
     */
    private UserReferral createReferralForUser(Long userId) {
        UserReferral referral = new UserReferral();
        referral.setUserId(userId);
        referral.setReferralCode(generateReferralCode(userId));
        referral.setStatus(UserReferral.STATUS_VALID);
        userReferralMapper.insert(referral);

        // 同时创建佣金账户
        getOrCreateAccount(userId);

        return referral;
    }

    /**
     * 生成推荐码
     */
    private String generateReferralCode(Long userId) {
        return "REF" + String.format("%06d", userId);
    }

    /**
     * 生成提现单号
     */
    private String generateWithdrawNo() {
        return "WD" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) 
                + String.format("%04d", (int) (Math.random() * 10000));
    }

    /**
     * 清除用户账户缓存
     */
    @CacheEvict(value = "commissionAccount", key = "#userId")
    public void evictAccountCache(Long userId) {
        log.debug("清除用户 {} 的账户缓存", userId);
    }

    /**
     * 获取或创建佣金账户
     */
    @Cacheable(value = "commissionAccount", key = "#userId")
    public CommissionAccount getOrCreateAccount(Long userId) {
        LambdaQueryWrapper<CommissionAccount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CommissionAccount::getUserId, userId);
        CommissionAccount account = commissionAccountMapper.selectOne(wrapper);

        if (account == null) {
            account = new CommissionAccount();
            account.setUserId(userId);
            account.setTotalCommission(BigDecimal.ZERO);
            account.setAvailableBalance(BigDecimal.ZERO);
            account.setFrozenBalance(BigDecimal.ZERO);
            account.setWithdrawnAmount(BigDecimal.ZERO);
            account.setVersion(0);
            commissionAccountMapper.insert(account);
        }

        return account;
    }


    /**
     * 转换为提现记录DTO
     */
    private CommissionWithdrawRecordDTO convertToWithdrawRecordDTO(CommissionWithdraw withdraw) {
        CommissionWithdrawRecordDTO dto = new CommissionWithdrawRecordDTO();
        dto.setId(withdraw.getId());
        dto.setUserId(withdraw.getUserId());
        dto.setWithdrawNo(withdraw.getWithdrawNo());
        dto.setWithdrawAmount(withdraw.getWithdrawAmount());
        dto.setFeeAmount(withdraw.getFeeAmount());
        dto.setActualAmount(withdraw.getActualAmount());
        dto.setWithdrawType(withdraw.getWithdrawType());
        dto.setWithdrawTypeDesc(getWithdrawTypeDesc(withdraw.getWithdrawType()));
        dto.setAccountNo(withdraw.getAccountNo());
        dto.setAccountName(withdraw.getAccountName());
        dto.setStatus(withdraw.getStatus());
        dto.setStatusDesc(getWithdrawStatusDesc(withdraw.getStatus()));
        dto.setRejectReason(withdraw.getRejectReason());
        dto.setCreateTime(withdraw.getCreateTime());
        dto.setCompleteTime(withdraw.getCompleteTime());
        dto.setAuditTime(withdraw.getAuditTime());
        // 处理中且有packageInfo的记录需要用户确认收款（已确认的不再显示按钮）
        boolean userConfirmed = Boolean.TRUE.equals(withdraw.getUserConfirmed());
        dto.setNeedConfirm(CommissionWithdraw.STATUS_PROCESSING.equals(withdraw.getStatus())
                && withdraw.getPackageInfo() != null
                && !withdraw.getPackageInfo().isEmpty()
                && !userConfirmed);
        return dto;
    }

    // ======== 辅助方法 ========


    private String getWithdrawTypeDesc(String type) {
        if ("BANK_CARD".equals(type)) return "银行卡";
        if ("WECHAT".equals(type)) return "微信";
        return "未知";
    }

    private String getWithdrawStatusDesc(Integer status) {
        if (status == null) return "未知";
        if (status == 0) return "待审核";
        if (status == 1) return "处理中";
        if (status == 2) return "已完成";
        if (status == 3) return "已拒绝";
        if (status == 4) return "已取消";
        return "未知";
    }

    private Long getLong(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Long) return (Long) obj;
        return Long.parseLong(obj.toString());
    }

    private Integer getInteger(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Integer) return (Integer) obj;
        return Integer.parseInt(obj.toString());
    }


    private String formatDateTime(Object obj) {
        if (obj == null) return null;
        if (obj instanceof LocalDateTime) {
            return ((LocalDateTime) obj).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        }
        return obj.toString();
    }

    @Override
    public List<CommissionRuleDTO> getCommissionRules() {
        log.info("获取返佣规则列表");
        
        // 查询所有启用的套餐
        List<AdminPackage> packages = adminPackageMapper.selectCommissionRules();
        
        // 转换为DTO
        return packages.stream().map(this::convertToCommissionRuleDTO).collect(Collectors.toList());
    }

    /**
     * 根据套餐ID计算订单佣金（重载方法）
     * 
     * @param orderNo 订单号
     * @param buyerUserId 买家用户ID
     * @param orderAmount 订单金额
     * @param packageId 套餐ID
     * @update BlackJack 2026-01-12 增加返佣功能开关检查，优先从返佣配置表获取比例
     */
    @Transactional(rollbackFor = Exception.class)
    public void calculateOrderCommission(String orderNo, Long buyerUserId, BigDecimal orderAmount, Integer packageId) {
        log.info("计算订单 {} 的佣金，买家: {}, 金额: {}, 套餐ID: {}", orderNo, buyerUserId, orderAmount, packageId);

        // 检查返佣功能是否启用
        if (!commissionConfigService.isCommissionEnabled()) {
            log.info("返佣功能已关闭，跳过订单 {} 的佣金计算", orderNo);
            return;
        }

        // 检查是否已计算过
        List<CommissionRecord> existing = commissionRecordMapper.selectByOrderNo(orderNo);
        if (!existing.isEmpty()) {
            log.warn("订单 {} 的佣金已计算，跳过", orderNo);
            return;
        }

        // 查询买家的推荐关系
        UserReferral buyerReferral = userReferralMapper.selectByUserId(buyerUserId);
        if (buyerReferral == null || buyerReferral.getReferrerId() == null) {
            log.info("买家 {} 无推荐人，无需计算佣金", buyerUserId);
            return;
        }

        // 根据套餐ID获取返佣比例
        BigDecimal actualLevel1Rate = level1Rate;
        BigDecimal actualLevel2Rate = level2Rate;
        
        if (packageId != null) {
            try {
                // 优先从返佣配置表获取比例
                com.example.ht.membership.entity.CommissionConfig commissionConfig = 
                    commissionConfigService.getByPackageId(packageId.longValue());
                if (commissionConfig != null && commissionConfig.getStatus() == 1) {
                    actualLevel1Rate = commissionConfig.getCommissionRate()
                        .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
                    actualLevel2Rate = actualLevel1Rate.multiply(new BigDecimal("0.5"));
                    log.info("使用返佣配置表比例: {}%", commissionConfig.getCommissionRate());
                } else {
                    // 回退到套餐表的返佣比例
                    AdminPackage adminPackage = adminPackageMapper.selectById(packageId);
                    if (adminPackage != null && adminPackage.getRebateRatio() != null) {
                        actualLevel1Rate = adminPackage.getRebateRatio()
                            .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
                        actualLevel2Rate = actualLevel1Rate.multiply(new BigDecimal("0.5"));
                        log.info("使用套餐 {} 返佣比例: {}%", adminPackage.getPackageName(), adminPackage.getRebateRatio());
                    }
                }
            } catch (Exception e) {
                log.warn("获取套餐 {} 返佣比例失败，使用默认比例: {}", packageId, e.getMessage());
            }
        }

        // 1. 计算一级佣金（直推人）
        Long level1ReferrerId = buyerReferral.getReferrerId();
        BigDecimal level1Commission = orderAmount.multiply(actualLevel1Rate)
                .setScale(2, RoundingMode.HALF_UP);

        CommissionRecord level1Record = new CommissionRecord();
        level1Record.setUserId(level1ReferrerId);
        level1Record.setSourceUserId(buyerUserId);
        level1Record.setOrderNo(orderNo);
        level1Record.setCommissionType(1); // 固定金额
        level1Record.setCommissionLevel(1);
        level1Record.setBaseAmount(orderAmount);
        level1Record.setCommissionRate(actualLevel1Rate);
        level1Record.setCommissionAmount(level1Commission);
        level1Record.setStatus(0); // 待结算
        // ★ 根据是否有packageId判断结算类型和来源信息
        if (packageId != null) {
            level1Record.setSettleType(1);  // 会员返现T+2
            level1Record.setExpectedSettleTime(LocalDateTime.now().plusDays(2));
            level1Record.setSourceType(3); // 会员升级
            level1Record.setSourceId(packageId.longValue());
        } else {
            level1Record.setSettleType(2);  // 交易订单T+10
            level1Record.setExpectedSettleTime(LocalDateTime.now().plusDays(10));
            level1Record.setSourceType(4); // 商品交易
            level1Record.setSourceId(0L);
        }
        commissionRecordMapper.insert(level1Record);

        log.info("订单 {} 生成一级佣金: 用户 {} 获得 {} (比例: {})", orderNo, level1ReferrerId, level1Commission, actualLevel1Rate);

        // 2. 计算二级佣金（间推人）
        UserReferral level1Referral = userReferralMapper.selectByUserId(level1ReferrerId);
        if (level1Referral != null && level1Referral.getReferrerId() != null) {
            Long level2ReferrerId = level1Referral.getReferrerId();
            BigDecimal level2Commission = orderAmount.multiply(actualLevel2Rate)
                    .setScale(2, RoundingMode.HALF_UP);

            CommissionRecord level2Record = new CommissionRecord();
            level2Record.setUserId(level2ReferrerId);
            level2Record.setSourceUserId(buyerUserId);
            level2Record.setOrderNo(orderNo);
            level2Record.setCommissionType(1); // 固定金额
            level2Record.setCommissionLevel(2);
            level2Record.setBaseAmount(orderAmount);
            level2Record.setCommissionRate(actualLevel2Rate);
            level2Record.setCommissionAmount(level2Commission);
            level2Record.setStatus(0); // 待结算
            // ★ 二级佣金结算类型
            if (packageId != null) {
                level2Record.setSettleType(1);  // 会员返现T+2
                level2Record.setExpectedSettleTime(LocalDateTime.now().plusDays(2));
                level2Record.setSourceType(3); // 会员升级
                level2Record.setSourceId(packageId.longValue());
            } else {
                level2Record.setSettleType(2);  // 交易订单T+10
                level2Record.setExpectedSettleTime(LocalDateTime.now().plusDays(10));
                level2Record.setSourceType(4); // 商品交易
                level2Record.setSourceId(0L);
            }
            commissionRecordMapper.insert(level2Record);

            log.info("订单 {} 生成二级佣金: 用户 {} 获得 {} (比例: {})", orderNo, level2ReferrerId, level2Commission, actualLevel2Rate);
        }
    }

    /**
     * 转换套餐实体为返佣规则DTO
     */
    private CommissionRuleDTO convertToCommissionRuleDTO(AdminPackage adminPackage) {
        CommissionRuleDTO dto = new CommissionRuleDTO();
        dto.setId(adminPackage.getId());
        dto.setPackageName(adminPackage.getPackageName());
        dto.setPrice(adminPackage.getPrice());
        dto.setValidDays(adminPackage.getValidDays());
        dto.setRebateRatio(adminPackage.getRebateRatio());
        dto.setEstimatedRebate(adminPackage.getEstimatedRebate());
        dto.setDescription(adminPackage.getDescription());
        dto.setStatus(adminPackage.getStatus());
        return dto;
    }

    @Override
    public PageResult<CommissionEarningsDTO> getAgentCardEarningsList(
            Long userId, Integer page, Integer size, Integer status, Integer sourceType,
            LocalDateTime startTime, LocalDateTime endTime) {
        
        // 根据sourceType参数决定查询范围
        List<Integer> cardSourceTypes;
        if (sourceType != null) {
            // 如果指定了来源类型，只查询该类型
            cardSourceTypes = Arrays.asList(sourceType);
        } else {
            // 如果未指定，查询所有卡密相关类型
            cardSourceTypes = Arrays.asList(CommissionSourceType.getAgentCardSourceTypes());
        }
        
        Page<Map<String, Object>> pageObj = new Page<>(page, size);
        IPage<Map<String, Object>> result = commissionRecordMapper.selectAgentCardEarningsPage(
            pageObj, userId, cardSourceTypes, status, startTime, endTime
        );
        
        // 转换为DTO
        List<CommissionEarningsDTO> dtoList = result.getRecords().stream()
            .map(this::convertToEarningsDTO)
            .collect(Collectors.toList());
        
        return new PageResult<>(dtoList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public AgentCardEarningsSummaryDTO getAgentCardEarningsSummary(Long userId) {
        List<Integer> cardSourceTypes = Arrays.asList(CommissionSourceType.getAgentCardSourceTypes());
        
        AgentCardEarningsSummaryDTO summary = new AgentCardEarningsSummaryDTO();
        
        // 累计收益（所有状态）
        summary.setTotalEarnings(
            commissionRecordMapper.sumAgentCardEarnings(userId, cardSourceTypes, null, null, null)
        );
        
        // 可提现（待结算）
        summary.setAvailableBalance(
            commissionRecordMapper.sumAgentCardEarnings(userId, cardSourceTypes, 0, null, null)
        );
        
        // 已提现（已提取）
        summary.setWithdrawnAmount(
            commissionRecordMapper.sumAgentCardEarnings(userId, cardSourceTypes, 2, null, null)
        );
        
        // 本月收益
        LocalDateTime monthStart = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);
        summary.setMonthEarnings(
            commissionRecordMapper.sumAgentCardEarnings(userId, cardSourceTypes, null, monthStart, null)
        );
        
        // 今日收益
        LocalDateTime todayStart = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0);
        summary.setTodayEarnings(
            commissionRecordMapper.sumAgentCardEarnings(userId, cardSourceTypes, null, todayStart, null)
        );
        
        // 分类统计
        summary.setCardSaleEarnings(
            commissionRecordMapper.sumAgentCardEarnings(userId, Arrays.asList(CommissionSourceType.CARD_SALE.getCode()), null, null, null)
        );
        
        summary.setSubordinateEarnings(
            commissionRecordMapper.sumAgentCardEarnings(userId, Arrays.asList(CommissionSourceType.CARD_SUBORDINATE.getCode()), null, null, null)
        );
        
        summary.setTeamRewardEarnings(
            commissionRecordMapper.sumAgentCardEarnings(userId, Arrays.asList(CommissionSourceType.CARD_TEAM_REWARD.getCode()), null, null, null)
        );
        
        return summary;
    }

    /**
     * 转换Map为CommissionEarningsDTO
     */
    private CommissionEarningsDTO convertToEarningsDTO(Map<String, Object> record) {
        CommissionEarningsDTO dto = new CommissionEarningsDTO();
        dto.setId((Long) record.get("id"));
        dto.setSourceType(toInteger(record.get("source_type")));
        dto.setCommissionType(toInteger(record.get("commission_type")));
        dto.setCommissionLevel(toInteger(record.get("commission_level")));
        dto.setOrderNo((String) record.get("order_no"));
        dto.setBaseAmount((BigDecimal) record.get("base_amount"));
        dto.setCommissionRate((BigDecimal) record.get("commission_rate"));
        dto.setCommissionAmount((BigDecimal) record.get("commission_amount"));
        dto.setSourceUserId((Long) record.get("source_user_id"));
        dto.setSourceUserNickname((String) record.get("source_user_nickname"));
        // 处理头像URL：拼接完整域名前缀
        String avatarName = (String) record.get("source_user_avatar");
        if (avatarName != null && !avatarName.isEmpty()) {
            if (!avatarName.startsWith("http://") && !avatarName.startsWith("https://")) {
                String cleanName = avatarName.replaceFirst("^/uploads/", "");
                avatarName = systemConfigService.getFileBaseUrl() + "/" + cleanName;
            }
        }
        dto.setSourceUserAvatar(avatarName);
        dto.setStatus(toInteger(record.get("status")));
        dto.setSettleTime((LocalDateTime) record.get("settle_time"));
        dto.setCreateTime((LocalDateTime) record.get("create_time"));

        // 设置描述信息
        dto.setSourceTypeDesc();
        dto.setStatusDesc();

        return dto;
    }

    /**
     * 安全地将Object转换为Integer（兼容Boolean/TINYINT映射问题）
     */
    private Integer toInteger(Object value) {
        if (value == null) return null;
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Boolean) return ((Boolean) value) ? 1 : 0;
        if (value instanceof Number) return ((Number) value).intValue();
        return Integer.parseInt(value.toString());
    }



    @Override
    public boolean checkWechatBound(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return false;
        }
        return user.getOpenid() != null && !user.getOpenid().isEmpty();
    }

    @Override
    public String getUserWechatOpenid(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null || user.getOpenid() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户未绑定微信");
        }
        return user.getOpenid();
    }

    // ==================== 用户上下级管理实现 ====================

    @Override
    public UserReferralDetailDTO getUserReferralDetail(Long userId) {
        log.info("获取用户推荐关系详情: userId={}", userId);

        // 获取用户信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }

        UserReferralDetailDTO dto = new UserReferralDetailDTO();
        dto.setUserId(userId);
        dto.setNickname(user.getNickname());
        dto.setPhone(user.getPhone());

        // 获取推荐关系
        UserReferral referral = userReferralMapper.selectByUserId(userId);
        if (referral != null && referral.getReferrerId() != null) {
            dto.setReferrerId(referral.getReferrerId());
            dto.setBindTime(referral.getBindTime());
            dto.setReferralPath(referral.getReferralPath());

            // 获取推荐人信息
            User referrer = userMapper.selectById(referral.getReferrerId());
            if (referrer != null) {
                dto.setReferrerNickname(referrer.getNickname());
                dto.setReferrerPhone(referrer.getPhone());
            }
        }

        // 获取直推下级数量
        Integer directCount = userReferralMapper.countDirectReferrals(userId);
        dto.setDirectCount(directCount != null ? directCount : 0);

        // 获取佣金账户信息
        CommissionAccount account = commissionAccountMapper.selectByUserId(userId);
        if (account != null) {
            dto.setTotalCommission(account.getTotalCommission());
            dto.setAvailableCommission(account.getAvailableBalance());
        } else {
            dto.setTotalCommission(BigDecimal.ZERO);
            dto.setAvailableCommission(BigDecimal.ZERO);
        }

        return dto;
    }

    @Override
    public PageResult<ReferralRelationVO> getReferralRelationList(ReferralRelationQueryDTO queryDTO) {
        log.info("分页查询推荐关系列表: keyword={}", queryDTO.getKeyword());

        int page = queryDTO.getPage() == null || queryDTO.getPage() < 1 ? 1 : queryDTO.getPage();
        int pageSize = queryDTO.getPageSize() == null || queryDTO.getPageSize() < 1 ? 10 : queryDTO.getPageSize();

        // 关键词：按用户 ID/昵称/手机号 匹配用户ID集合，再匹配 user_id 或 referrer_id
        List<Long> matchedUserIds = null;
        String keyword = queryDTO.getKeyword();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim();
            LambdaQueryWrapper<User> userWrapper = new LambdaQueryWrapper<>();
            userWrapper.select(User::getId);
            if (kw.matches("^\\d+$")) {
                userWrapper.and(w -> w.eq(User::getId, Long.parseLong(kw))
                        .or().like(User::getNickname, kw)
                        .or().like(User::getPhone, kw));
            } else {
                userWrapper.and(w -> w.like(User::getNickname, kw)
                        .or().like(User::getPhone, kw));
            }
            matchedUserIds = userMapper.selectList(userWrapper).stream()
                    .map(User::getId).collect(Collectors.toList());
            if (matchedUserIds.isEmpty()) {
                return new PageResult<>(new ArrayList<>(), 0L, page, pageSize);
            }
        }

        LambdaQueryWrapper<UserReferral> wrapper = new LambdaQueryWrapper<>();
        // 只展示有效绑定关系（一行=一个下级与TA的推荐人；无推荐人的记录不进列表）
        wrapper.isNotNull(UserReferral::getReferrerId);
        if (matchedUserIds != null) {
            final List<Long> matchedIds = matchedUserIds;
            wrapper.and(w -> w.in(UserReferral::getUserId, matchedIds)
                    .or().in(UserReferral::getReferrerId, matchedIds));
        }
        wrapper.orderByDesc(UserReferral::getBindTime);
        wrapper.orderByDesc(UserReferral::getId);

        IPage<UserReferral> result = userReferralMapper.selectPage(new Page<>(page, pageSize), wrapper);
        List<UserReferral> records = result.getRecords();
        if (records.isEmpty()) {
            return new PageResult<>(new ArrayList<>(), result.getTotal(), result.getCurrent(), result.getSize());
        }

        // 批量取双方用户信息
        Set<Long> allUserIds = new HashSet<>();
        for (UserReferral r : records) {
            allUserIds.add(r.getUserId());
            allUserIds.add(r.getReferrerId());
        }
        Map<Long, User> userMap = userMapper.selectBatchIds(allUserIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        // 每行下级的直推数量（页大小有限，复用既有 count 查询）
        Map<Long, Integer> directCountMap = new HashMap<>();
        for (UserReferral r : records) {
            Integer cnt = userReferralMapper.countDirectReferrals(r.getUserId());
            directCountMap.put(r.getUserId(), cnt != null ? cnt : 0);
        }

        List<ReferralRelationVO> voList = records.stream().map(r -> {
            ReferralRelationVO vo = new ReferralRelationVO();
            vo.setId(r.getId());
            vo.setUserId(r.getUserId());
            vo.setReferrerId(r.getReferrerId());
            vo.setBindTime(r.getBindTime());
            vo.setCreateTime(r.getCreateTime());
            vo.setDirectCount(directCountMap.getOrDefault(r.getUserId(), 0));

            User self = userMap.get(r.getUserId());
            if (self != null) {
                vo.setNickname(self.getNickname());
                vo.setUsername(self.getUsername());
                vo.setPhone(self.getPhone());
                vo.setUserStatus(self.getStatus());
            }
            User referrer = userMap.get(r.getReferrerId());
            if (referrer != null) {
                vo.setReferrerNickname(referrer.getNickname());
                vo.setReferrerUsername(referrer.getUsername());
                vo.setReferrerPhone(referrer.getPhone());
            }
            return vo;
        }).collect(Collectors.toList());

        return new PageResult<>(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public CommissionWithdraw getWithdrawById(Long withdrawId) {
        return commissionWithdrawMapper.selectById(withdrawId);
    }

    @Override
    public CommissionWithdraw getWithdrawByIdForUser(Long userId, Long withdrawId) {
        CommissionWithdraw withdraw = commissionWithdrawMapper.selectById(withdrawId);
        if (withdraw == null) {
            return null;
        }
        if (userId == null || !userId.equals(withdraw.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权访问此提现记录");
        }
        return withdraw;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmWithdraw(Long userId, Long withdrawId) {
        CommissionWithdraw withdraw = commissionWithdrawMapper.selectById(withdrawId);
        if (withdraw == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "提现记录不存在");
        }
        if (!withdraw.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作此提现记录");
        }
        if (!CommissionWithdraw.STATUS_PROCESSING.equals(withdraw.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前提现状态无需确认收款");
        }
        if (withdraw.getPackageInfo() == null || withdraw.getPackageInfo().isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "转账信息不存在，无法确认收款");
        }
        if (Boolean.TRUE.equals(withdraw.getUserConfirmed())) {
            return true;
        }

        com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<CommissionWithdraw> updateWrapper =
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<>();
        updateWrapper.eq(CommissionWithdraw::getId, withdrawId)
                .eq(CommissionWithdraw::getUserId, userId)
                .eq(CommissionWithdraw::getStatus, CommissionWithdraw.STATUS_PROCESSING)
                .set(CommissionWithdraw::getUserConfirmed, true)
                .set(CommissionWithdraw::getConfirmTime, LocalDateTime.now())
                .set(CommissionWithdraw::getUpdateTime, LocalDateTime.now());

        commissionWithdrawMapper.update(null, updateWrapper);
        return true;
    }

    @Override
    public void syncProcessingWithdrawStatus() {
        int pageNo = 1;
        int pageSize = 200;
        LocalDateTime limitTime = LocalDateTime.now().minusDays(30);

        while (true) {
            com.baomidou.mybatisplus.extension.plugins.pagination.Page<CommissionWithdraw> page =
                    new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize);
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<CommissionWithdraw> wrapper =
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
            wrapper.in(CommissionWithdraw::getStatus,
                            CommissionWithdraw.STATUS_PROCESSING,
                            CommissionWithdraw.STATUS_PENDING)
                    .ge(CommissionWithdraw::getCreateTime, limitTime)
                    .orderByAsc(CommissionWithdraw::getId);

            com.baomidou.mybatisplus.core.metadata.IPage<CommissionWithdraw> result =
                    commissionWithdrawMapper.selectPage(page, wrapper);

            if (result.getRecords() == null || result.getRecords().isEmpty()) {
                break;
            }

            for (CommissionWithdraw withdraw : result.getRecords()) {
                try {
                    if (withdraw.getWithdrawNo() == null || withdraw.getWithdrawNo().isEmpty()) {
                        continue;
                    }
                    com.alibaba.fastjson2.JSONObject resp =
                            queryWechatTransferStatusV3(withdraw.getWithdrawNo());
                    if (resp == null) {
                        continue;
                    }
                    String state = resp.getString("state");
                    if (state == null || state.isEmpty()) {
                        continue;
                    }
                    String transferBillNo = resp.getString("transfer_bill_no");
                    String failReason = resp.getString("fail_reason");

                    if ("SUCCESS".equals(state)
                            || "FAIL".equals(state)
                            || "CANCELLED".equals(state)
                            || "CANCLED".equals(state)) {
                        handleV3TransferCallback(withdraw.getWithdrawNo(), transferBillNo, state, failReason);
                    }
                } catch (Exception e) {
                    log.error("[V3查询] 同步提现状态失败: withdrawNo={}", withdraw.getWithdrawNo(), e);
                }
            }

            if (pageNo >= result.getPages()) {
                break;
            }
            pageNo++;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adjustUserReferrer(Long userId, Long newReferrerId) {
        log.info("调整用户推荐人: userId={}, newReferrerId={}", userId, newReferrerId);

        // 1. 校验不能自己推荐自己
        if (userId.equals(newReferrerId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能将自己设为自己的推荐人");
        }

        // 2. 校验新推荐人是否存在
        if (newReferrerId != null) {
            User newReferrer = userMapper.selectById(newReferrerId);
            if (newReferrer == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "新推荐人不存在");
            }

            // 校验不能形成循环推荐（双向检查）
            if (checkCircularReferral(userId, newReferrerId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "不能形成循环推荐关系");
            }
        }

        // 3. 获取或创建用户推荐记录
        UserReferral userReferral = userReferralMapper.selectByUserId(userId);
        Long oldReferrerId = null;

        if (userReferral == null) {
            // 创建新记录
            userReferral = new UserReferral();
            userReferral.setUserId(userId);
            userReferral.setReferrerId(newReferrerId);
            userReferral.setLevel(UserReferral.LEVEL_DIRECT);
            userReferral.setStatus(UserReferral.STATUS_VALID);
            userReferral.setBindTime(LocalDateTime.now());
            userReferral.setBindSource(UserReferral.BIND_SOURCE_OTHER);

            // 计算推荐路径
            if (newReferrerId != null) {
                UserReferral newReferrerReferral = userReferralMapper.selectByUserId(newReferrerId);
                String newPath = newReferrerReferral != null && newReferrerReferral.getReferralPath() != null
                        ? newReferrerReferral.getReferralPath() + "," + newReferrerId
                        : String.valueOf(newReferrerId);
                userReferral.setReferralPath(newPath);
            }

            userReferralMapper.insert(userReferral);
        } else {
            // 更新现有记录
            oldReferrerId = userReferral.getReferrerId();
            userReferral.setReferrerId(newReferrerId);
            userReferral.setBindTime(LocalDateTime.now());

            // 重新计算推荐路径
            if (newReferrerId != null) {
                UserReferral newReferrerReferral = userReferralMapper.selectByUserId(newReferrerId);
                String newPath = newReferrerReferral != null && newReferrerReferral.getReferralPath() != null
                        ? newReferrerReferral.getReferralPath() + "," + newReferrerId
                        : String.valueOf(newReferrerId);
                userReferral.setReferralPath(newPath);
            } else {
                userReferral.setReferralPath(null);
            }

            userReferralMapper.updateById(userReferral);
        }

        // 4. 同步更新user表的superiorUserId
        User user = userMapper.selectById(userId);
        if (user != null) {
            user.setSuperiorUserId(newReferrerId != null ? newReferrerId.intValue() : null);
            userMapper.updateById(user);
        }

        log.info("管理员调整用户{}的推荐人：{} -> {}", userId, oldReferrerId, newReferrerId);
    }

    /**
     * 检查是否会形成循环推荐
     * @param userId 当前用户ID
     * @param newReferrerId 新推荐人ID
     * @return true=会形成循环，false=不会
     */
    private boolean checkCircularReferral(Long userId, Long newReferrerId) {
        if (newReferrerId == null) {
            return false;
        }

        // 检查1: 新推荐人的上级链是否包含当前用户（使用精确匹配）
        UserReferral newReferrerReferral = userReferralMapper.selectByUserId(newReferrerId);
        if (newReferrerReferral != null && newReferrerReferral.getReferralPath() != null) {
            String[] pathIds = newReferrerReferral.getReferralPath().split(",");
            for (String pathId : pathIds) {
                if (String.valueOf(userId).equals(pathId.trim())) {
                    log.warn("检测到循环推荐(上级链): userId={}, newReferrerId={}, path={}",
                            userId, newReferrerId, newReferrerReferral.getReferralPath());
                    return true;
                }
            }
        }

        // 检查2: 当前用户的下级链是否包含新推荐人
        if (hasSubordinateUser(userId, newReferrerId, new HashSet<>())) {
            log.warn("检测到循环推荐(下级链): userId={}, newReferrerId={}", userId, newReferrerId);
            return true;
        }

        return false;
    }

    /**
     * 递归检查某用户的下级中是否包含目标用户
     * @param userId 当前用户ID
     * @param targetId 目标用户ID
     * @param visited 已访问的用户ID集合（防止无限递归）
     */
    private boolean hasSubordinateUser(Long userId, Long targetId, Set<Long> visited) {
        if (visited.contains(userId)) {
            return false; // 防止无限递归
        }
        visited.add(userId);

        // 限制递归深度，防止性能问题
        if (visited.size() > 100) {
            log.warn("循环检查递归深度超过100层，userId={}", userId);
            return false;
        }

        List<UserReferral> subordinates = userReferralMapper.selectList(
            new LambdaQueryWrapper<UserReferral>()
                .eq(UserReferral::getReferrerId, userId)
                .eq(UserReferral::getStatus, UserReferral.STATUS_VALID)
        );

        for (UserReferral sub : subordinates) {
            if (sub.getUserId().equals(targetId)) {
                return true;
            }
            if (hasSubordinateUser(sub.getUserId(), targetId, visited)) {
                return true;
            }
        }

        return false;
    }



    /**
     * 调用微信企业付款API（使用SSL证书双向认证）
     */
    private String callWechatEnterprisePayment(Long userId, CommissionWithdraw withdraw) {
        log.info("调用微信企业付款API，提现单号: {}", withdraw.getWithdrawNo());

        // 从system_config表读取微信支付配置（与平台支付模块保持一致）
        String wechatAppId = systemConfigService.getConfigValueByKey("wechat_pay_config_appid");
        String wechatMchId = systemConfigService.getConfigValueByKey("wechat_pay_config_code");
        String wechatApiKey = systemConfigService.getConfigValueByKey("wechat_pay_config_api_key");
        String certBase64 = systemConfigService.getConfigValueByKey("wechat_pay_config_api_ssl");

        if (wechatMchId == null || wechatMchId.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付商户号未配置，请在系统配置中设置");
        }
        if (wechatAppId == null || wechatAppId.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付AppID未配置，请在系统配置中设置");
        }
        if (wechatApiKey == null || wechatApiKey.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付API密钥未配置，请在系统配置中设置");
        }
        if (certBase64 == null || certBase64.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付API证书未配置，请在系统配置中设置");
        }

        // 获取用户openid
        String openid = getUserWechatOpenid(userId);

        // 构建请求参数
        Map<String, Object> params = new HashMap<>();
        params.put("mch_appid", wechatAppId);
        params.put("mchid", wechatMchId);
        params.put("nonce_str", generateNonceStr());
        params.put("partner_trade_no", withdraw.getWithdrawNo());
        params.put("openid", openid);
        params.put("check_name", "NO_CHECK"); // 不校验真实姓名
        params.put("amount", withdraw.getActualAmount().multiply(new BigDecimal("100")).longValue()); // 金额（分）
        params.put("desc", "微信零钱提现");
        params.put("spbill_create_ip", "127.0.0.1");

        // 计算签名
        String sign = calculateSign(params, wechatApiKey);
        params.put("sign", sign);

        // 使用SSL证书发送请求
        try {
            // 从Base64解码证书
            byte[] certBytes = java.util.Base64.getDecoder().decode(certBase64);

            // 加载PKCS12证书，密码为商户号
            java.security.KeyStore keyStore = java.security.KeyStore.getInstance("PKCS12");
            keyStore.load(new java.io.ByteArrayInputStream(certBytes), wechatMchId.toCharArray());

            // 创建SSL上下文
            javax.net.ssl.KeyManagerFactory kmf = javax.net.ssl.KeyManagerFactory.getInstance(
                    javax.net.ssl.KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(keyStore, wechatMchId.toCharArray());

            javax.net.ssl.SSLContext sslContext = javax.net.ssl.SSLContext.getInstance("TLS");
            sslContext.init(kmf.getKeyManagers(), null, new java.security.SecureRandom());

            // 使用JDK原生HttpsURLConnection发送SSL请求
            java.net.URL url = new java.net.URL(wechatWithdrawApiUrl);
            javax.net.ssl.HttpsURLConnection conn = (javax.net.ssl.HttpsURLConnection) url.openConnection();
            conn.setSSLSocketFactory(sslContext.getSocketFactory());
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/xml; charset=UTF-8");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(30000);

            // 写入请求体
            String xmlBody = mapToXml(params);
            try (java.io.OutputStream os = conn.getOutputStream()) {
                os.write(xmlBody.getBytes("UTF-8"));
                os.flush();
            }

            // 读取响应
            String responseBody;
            try (java.io.InputStream is = conn.getInputStream();
                 java.io.BufferedReader reader = new java.io.BufferedReader(
                         new java.io.InputStreamReader(is, "UTF-8"))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                responseBody = sb.toString();
            }

            log.info("微信企业付款响应: {}", responseBody);

            // 解析XML响应
            Map<String, String> responseMap = xmlToMap(responseBody);
            String returnCode = responseMap.get("return_code");
            String resultCode = responseMap.get("result_code");

            if (!"SUCCESS".equals(returnCode) || !"SUCCESS".equals(resultCode)) {
                String errMsg = responseMap.getOrDefault("err_code_des",
                        responseMap.getOrDefault("return_msg", "未知错误"));
                log.error("微信企业付款失败: return_code={}, result_code={}, err_code={}, err_msg={}",
                        returnCode, resultCode, responseMap.get("err_code"), errMsg);
                throw new BusinessException(ErrorCode.ERROR, "微信打款失败: " + errMsg);
            }

            // 返回微信付款单号
            String paymentNo = responseMap.get("payment_no");
            return paymentNo != null ? paymentNo : withdraw.getWithdrawNo();

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用微信企业付款API异常", e);
            throw new BusinessException(ErrorCode.ERROR, "调用微信支付接口失败: " + e.getMessage());
        }
    }

    /**
     * 生成随机字符串
     */
    private String generateNonceStr() {
        return String.valueOf(System.currentTimeMillis());
    }

    /**
     * 计算签名
     * 微信支付签名算法：参数按key的ASCII码排序，拼接后加上API密钥，MD5加密转大写
     */
    private String calculateSign(Map<String, Object> params, String apiKey) {
        // 1. 参数按key的ASCII码排序
        List<String> keys = new ArrayList<>(params.keySet());
        Collections.sort(keys);

        // 2. 拼接参数字符串
        StringBuilder sb = new StringBuilder();
        for (String key : keys) {
            Object value = params.get(key);
            // 跳过空值和sign本身
            if (value != null && !"".equals(value.toString()) && !"sign".equals(key)) {
                sb.append(key).append("=").append(value).append("&");
            }
        }

        // 3. 拼接API密钥
        sb.append("key=").append(apiKey);

        // 4. MD5加密并转大写
        return SecureUtil.md5(sb.toString()).toUpperCase();
    }

    /**
     * Map转XML
     */
    private String mapToXml(Map<String, Object> params) {
        StringBuilder xml = new StringBuilder("<xml>");
        params.forEach((key, value) -> {
            xml.append("<").append(key).append(">");
            xml.append(value);
            xml.append("</").append(key).append(">");
        });
        xml.append("</xml>");
        return xml.toString();
    }

    /**
     * XML转Map
     */
    private Map<String, String> xmlToMap(String xml) {
        Map<String, String> map = new HashMap<>();
        if (xml == null || xml.isEmpty()) return map;
        try {
            javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            javax.xml.parsers.DocumentBuilder builder = factory.newDocumentBuilder();
            org.w3c.dom.Document doc = builder.parse(new org.xml.sax.InputSource(new java.io.StringReader(xml)));
            org.w3c.dom.NodeList nodeList = doc.getDocumentElement().getChildNodes();
            for (int i = 0; i < nodeList.getLength(); i++) {
                org.w3c.dom.Node node = nodeList.item(i);
                if (node.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE) {
                    map.put(node.getNodeName(), node.getTextContent());
                }
            }
        } catch (Exception e) {
            log.error("解析微信XML响应失败", e);
        }
        return map;
    }

    // ==================== V3 新版商家转账（/v3/fund-app/mch-transfer/transfer-bills） ====================

    private static final String WECHAT_TRANSFER_V3_URL = "https://api.mch.weixin.qq.com/v3/fund-app/mch-transfer/transfer-bills";
    private static final String WECHAT_TRANSFER_V3_PATH = "/v3/fund-app/mch-transfer/transfer-bills";
    private static final String WECHAT_TRANSFER_V3_QUERY_URL_PREFIX =
            "https://api.mch.weixin.qq.com/v3/fund-app/mch-transfer/transfer-bills/out-bill-no/";
    private static final String WECHAT_TRANSFER_V3_QUERY_PATH_PREFIX =
            "/v3/fund-app/mch-transfer/transfer-bills/out-bill-no/";

    /**
     * V3新版商家转账API
     * 文档：https://pay.weixin.qq.com/doc/v3/merchant/4012458841
     *
     * 流程：API发起 → 返回package_info → 前端调起用户确认收款 → 用户确认后到账
     * 返回值为 package_info（前端需要用它调起微信确认收款页面）
     */
    private String callWechatEnterprisePaymentV3(Long userId, CommissionWithdraw withdraw) {
        log.info("[V3] 调用微信商家转账API，提现单号: {}", withdraw.getWithdrawNo());

        // 从system_config表读取配置
        String wechatAppId = systemConfigService.getConfigValueByKey("wechat_pay_config_appid");
        String wechatMchId = systemConfigService.getConfigValueByKey("wechat_pay_config_code");
        String privateKeyStr = systemConfigService.getConfigValueByKey("wechat_pay_config_private_key");
        String certSerialNo = systemConfigService.getConfigValueByKey("wechat_pay_config_cert_serial_no");

        if (wechatMchId == null || wechatMchId.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付商户号未配置");
        }
        if (wechatAppId == null || wechatAppId.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付AppID未配置");
        }
        if (privateKeyStr == null || privateKeyStr.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付商户私钥未配置(wechat_pay_config_private_key)");
        }
        if (certSerialNo == null || certSerialNo.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付证书序列号未配置(wechat_pay_config_cert_serial_no)");
        }

        String openid = getUserWechatOpenid(userId);
        String outBillNo = withdraw.getWithdrawNo();
        long amountInCent = withdraw.getActualAmount().multiply(new BigDecimal("100")).longValue();

        // 构造请求体
        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("appid", wechatAppId);
        requestBody.put("out_bill_no", outBillNo);
        requestBody.put("transfer_scene_id", "1005");
        requestBody.put("openid", openid);
        requestBody.put("transfer_amount", amountInCent);
        requestBody.put("transfer_remark", "佣金提现");
        // 转账场景报备信息（场景1005佣金报酬，必须传岗位类型+佣金信息）
        java.util.List<Map<String, String>> sceneReportInfos = new java.util.ArrayList<>();
        Map<String, String> infoItem1 = new LinkedHashMap<>();
        infoItem1.put("info_type", "岗位类型");
        infoItem1.put("info_content", "推广员");
        sceneReportInfos.add(infoItem1);
        Map<String, String> infoItem2 = new LinkedHashMap<>();
        infoItem2.put("info_type", "报酬说明");
        infoItem2.put("info_content", "推广佣金提现");
        sceneReportInfos.add(infoItem2);
        requestBody.put("transfer_scene_report_infos", sceneReportInfos);
        // 回调通知地址（V3转账结果通知）
        String notifyBaseDomain = systemConfigService.getBaseDomain();
        if (!notifyBaseDomain.isEmpty()) {
            requestBody.put("notify_url", notifyBaseDomain + "/api/commission/withdraw/v3notify");
        }

        try {
            String jsonBody = com.alibaba.fastjson2.JSON.toJSONString(requestBody);
            log.info("[V3] 请求体: {}", jsonBody);

            java.security.PrivateKey privateKey = loadPrivateKey(privateKeyStr);

            String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
            String nonceStr = generateNonceStr();

            // 签名串
            String signMessage = "POST\n" + WECHAT_TRANSFER_V3_PATH + "\n" + timestamp + "\n" + nonceStr + "\n" + jsonBody + "\n";

            java.security.Signature signature = java.security.Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(signMessage.getBytes("UTF-8"));
            String signatureBase64 = java.util.Base64.getEncoder().encodeToString(signature.sign());

            // Authorization头
            String authorization = "WECHATPAY2-SHA256-RSA2048 "
                    + "mchid=\"" + wechatMchId + "\","
                    + "serial_no=\"" + certSerialNo + "\","
                    + "nonce_str=\"" + nonceStr + "\","
                    + "timestamp=\"" + timestamp + "\","
                    + "signature=\"" + signatureBase64 + "\"";

            java.net.URL url = new java.net.URL(WECHAT_TRANSFER_V3_URL);
            javax.net.ssl.HttpsURLConnection conn = (javax.net.ssl.HttpsURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Authorization", authorization);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(30000);

            try (java.io.OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes("UTF-8"));
                os.flush();
            }

            int responseCode = conn.getResponseCode();
            String responseBody;
            java.io.InputStream is = responseCode >= 400 ? conn.getErrorStream() : conn.getInputStream();
            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(is, "UTF-8"))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                responseBody = sb.toString();
            }

            log.info("[V3] 响应 HTTP {}: {}", responseCode, responseBody);

            if (responseCode == 200) {
                com.alibaba.fastjson2.JSONObject respJson = com.alibaba.fastjson2.JSON.parseObject(responseBody);
                String packageInfo = respJson.getString("package_info");
                String transferBillNo = respJson.getString("transfer_bill_no");

                log.info("[V3] 受理成功，微信单号: {}, packageInfo长度: {}",
                        transferBillNo, packageInfo != null ? packageInfo.length() : 0);

                if (transferBillNo != null) {
                    withdraw.setThirdPartyOrderNo(transferBillNo);
                    // 不在这里updateById，由调用方统一更新，避免冗余写入
                }

                return packageInfo;
            } else {
                com.alibaba.fastjson2.JSONObject errJson = com.alibaba.fastjson2.JSON.parseObject(responseBody);
                String errCode = errJson.getString("code");
                String errMessage = errJson.getString("message");
                log.error("[V3] 商家转账失败: HTTP={}, code={}, message={}", responseCode, errCode, errMessage);
                throw new BusinessException(ErrorCode.ERROR, "微信打款失败: " + (errMessage != null ? errMessage : errCode));
            }

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("[V3] 调用微信商家转账API异常", e);
            throw new BusinessException(ErrorCode.ERROR, "调用微信支付接口失败: " + e.getMessage());
        }
    }

    /**
     * V3商家转账查询（按商户转账单号查询）
     */
    private com.alibaba.fastjson2.JSONObject queryWechatTransferStatusV3(String outBillNo) {
        String wechatMchId = systemConfigService.getConfigValueByKey("wechat_pay_config_code");
        String privateKeyStr = systemConfigService.getConfigValueByKey("wechat_pay_config_private_key");
        String certSerialNo = systemConfigService.getConfigValueByKey("wechat_pay_config_cert_serial_no");

        if (wechatMchId == null || wechatMchId.isEmpty()
                || privateKeyStr == null || privateKeyStr.isEmpty()
                || certSerialNo == null || certSerialNo.isEmpty()) {
            log.warn("[V3查询] 微信支付配置缺失，跳过查询: withdrawNo={}", outBillNo);
            return null;
        }

        String path = WECHAT_TRANSFER_V3_QUERY_PATH_PREFIX + outBillNo;
        String urlStr = WECHAT_TRANSFER_V3_QUERY_URL_PREFIX + outBillNo;

        try {
            java.security.PrivateKey privateKey = loadPrivateKey(privateKeyStr);
            String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
            String nonceStr = generateNonceStr();

            String signMessage = "GET\n" + path + "\n" + timestamp + "\n" + nonceStr + "\n\n";
            java.security.Signature signature = java.security.Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(signMessage.getBytes("UTF-8"));
            String signatureBase64 = java.util.Base64.getEncoder().encodeToString(signature.sign());

            String authorization = "WECHATPAY2-SHA256-RSA2048 "
                    + "mchid=\"" + wechatMchId + "\","
                    + "serial_no=\"" + certSerialNo + "\","
                    + "nonce_str=\"" + nonceStr + "\","
                    + "timestamp=\"" + timestamp + "\","
                    + "signature=\"" + signatureBase64 + "\"";

            java.net.URL url = new java.net.URL(urlStr);
            javax.net.ssl.HttpsURLConnection conn = (javax.net.ssl.HttpsURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Authorization", authorization);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(30000);

            int responseCode = conn.getResponseCode();
            java.io.InputStream is = responseCode >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String responseBody;
            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(is, "UTF-8"))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                responseBody = sb.toString();
            }

            if (responseCode == 200) {
                return com.alibaba.fastjson2.JSON.parseObject(responseBody);
            }

            log.warn("[V3查询] 查询失败: withdrawNo={}, http={}, body={}", outBillNo, responseCode, responseBody);
            return null;
        } catch (Exception e) {
            log.error("[V3查询] 查询异常: withdrawNo={}", outBillNo, e);
            return null;
        }
    }

    /**
     * 加载RSA私钥（PKCS8格式，V3签名用）
     */
    private java.security.PrivateKey loadPrivateKey(String privateKeyStr) throws Exception {
        String cleanKey = privateKeyStr
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] keyBytes = java.util.Base64.getDecoder().decode(cleanKey);
        java.security.spec.PKCS8EncodedKeySpec keySpec = new java.security.spec.PKCS8EncodedKeySpec(keyBytes);
        java.security.KeyFactory keyFactory = java.security.KeyFactory.getInstance("RSA");
        return keyFactory.generatePrivate(keySpec);
    }

    /**
     * 获取当前微信转账API版本（V2 或 V3）
     */
    private String getTransferApiVersion() {
        String version = systemConfigService.getConfigValueByKey("wechat_pay_transfer_version");
        if (version != null && "V3".equalsIgnoreCase(version.trim())) {
            return "V3";
        }
        return "V2"; // 默认V2
    }

    /**
     * 获取状态描述
     */
    private String getStatusDesc(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 0: return "待审核";
            case 1: return "处理中";
            case 2: return "成功";
            case 3: return "失败";
            case 4: return "已取消";
            default: return "未知";
        }
    }

    // ==================== V3 转账回调处理 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleV3TransferCallback(String outBillNo, String transferBillNo, String state, String failReason) {
        log.info("[V3回调] 收到转账通知: outBillNo={}, transferBillNo={}, state={}, failReason={}",
                outBillNo, transferBillNo, state, failReason);

        // 1. 按 withdrawNo 查 commission_withdraw（不再查 withdraw_record）
        LambdaQueryWrapper<CommissionWithdraw> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CommissionWithdraw::getWithdrawNo, outBillNo);
        CommissionWithdraw withdraw = commissionWithdrawMapper.selectOne(wrapper);
        if (withdraw == null) {
            log.warn("[V3回调] 佣金提现记录不存在: outBillNo={}", outBillNo);
            return;
        }

        // 2. 幂等检查：已是终态则跳过
        if (CommissionWithdraw.STATUS_COMPLETED.equals(withdraw.getStatus())
                || CommissionWithdraw.STATUS_REJECTED.equals(withdraw.getStatus())) {
            log.info("[V3回调] 记录已为终态(status={})，跳过: outBillNo={}", withdraw.getStatus(), outBillNo);
            return;
        }

        // 3. 更新微信转账单号
        if (transferBillNo != null && !transferBillNo.isEmpty()) {
            withdraw.setThirdPartyOrderNo(transferBillNo);
        }

        Long userId = withdraw.getUserId();
        BigDecimal withdrawAmount = withdraw.getWithdrawAmount();

        // 4. 根据状态处理
        if ("SUCCESS".equals(state)) {
            // ========== 转账成功 ==========
            log.info("[V3回调] 转账成功: outBillNo={}, 金额={}", outBillNo, withdrawAmount);

            // 完成提现：frozen_balance减少，withdrawn_amount增加
            CommissionAccount account = commissionAccountMapper.selectByUserId(userId);
            if (account != null) {
                int rows = commissionAccountMapper.completeWithdraw(userId, withdrawAmount, account.getVersion());
                if (rows == 0) {
                    log.error("[V3回调] 扣减冻结余额失败(乐观锁冲突): userId={}, amount={}", userId, withdrawAmount);
                }
            }

            // 更新 commission_withdraw 状态
            withdraw.setStatus(CommissionWithdraw.STATUS_COMPLETED);
            withdraw.setCompleteTime(LocalDateTime.now());
            withdraw.setRemark("V3转账成功");
            withdraw.setUpdateTime(LocalDateTime.now());
            commissionWithdrawMapper.updateById(withdraw);

            // 清除佣金账户缓存
            evictAccountCache(userId);

            // 更新交易记录为成功（用thirdPartyOrderNo匹配，因为交易记录的transactionNo存的是微信单号）
            updateTransactionRecordStatus(withdraw.getThirdPartyOrderNo(), 1);

            log.info("[V3回调] 处理完成(成功): outBillNo={}, userId={}", outBillNo, userId);

        } else if ("FAIL".equals(state) || "CANCELLED".equals(state) || "CANCLED".equals(state)) {
            // ========== 转账失败或用户取消 ==========
            boolean cancelled = "CANCELLED".equals(state) || "CANCLED".equals(state);
            log.info("[V3回调] 转账{}: outBillNo={}, 原因={}",
                    cancelled ? "被取消" : "失败", outBillNo, failReason);

            // 解冻余额
            CommissionAccount account = commissionAccountMapper.selectByUserId(userId);
            if (account != null) {
                int rows = commissionAccountMapper.unfreezeBalance(userId, withdrawAmount, account.getVersion());
                if (rows == 0) {
                    log.error("[V3回调] 退回冻结余额失败(乐观锁冲突): userId={}, amount={}", userId, withdrawAmount);
                }
            }

            // 更新 commission_withdraw 状态
            String reason = (failReason != null && !failReason.isEmpty())
                    ? failReason
                    : (cancelled ? "用户取消确认收款" : "转账失败");
            withdraw.setStatus(cancelled ? CommissionWithdraw.STATUS_CANCELLED : CommissionWithdraw.STATUS_REJECTED);
            withdraw.setRejectReason(reason);
            withdraw.setCompleteTime(LocalDateTime.now());
            withdraw.setUpdateTime(LocalDateTime.now());
            commissionWithdrawMapper.updateById(withdraw);

            // 清除佣金账户缓存
            evictAccountCache(userId);

            // 更新交易记录为失败（用thirdPartyOrderNo匹配）
            updateTransactionRecordStatus(withdraw.getThirdPartyOrderNo(), 2);

            log.info("[V3回调] 处理完成({}): outBillNo={}, userId={}",
                    cancelled ? "取消" : "失败", outBillNo, userId);

        } else {
            log.info("[V3回调] 中间状态({}), 不做处理: outBillNo={}", state, outBillNo);
        }
    }

    /**
     * 更新交易记录状态（根据提现单号找到对应的交易记录）
     */
    private void updateTransactionRecordStatus(String transactionNo, int status) {
        try {
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TransactionRecord> wrapper =
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
            wrapper.eq(TransactionRecord::getTransactionNo, transactionNo)
                   .eq(TransactionRecord::getBusinessType, 4); // 4=提现
            TransactionRecord record = transactionRecordMapper.selectOne(wrapper);
            if (record != null) {
                record.setStatus(status);
                transactionRecordMapper.updateById(record);
            }
        } catch (Exception e) {
            log.error("[V3回调] 更新交易记录状态失败: transactionNo={}, status={}", transactionNo, status, e);
        }
    }

    /**
     * V3回调通知解密（AEAD_AES_256_GCM）
     * 微信V3的回调通知payload是加密的，需要用APIv3密钥解密
     */
    public String decryptV3Notification(String nonce, String ciphertext, String associatedData) {
        String apiV3Key = systemConfigService.getConfigValueByKey("wechat_pay_config_apiv3_key");
        if (apiV3Key == null || apiV3Key.isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "微信支付APIv3密钥未配置(wechat_pay_config_apiv3_key)");
        }
        try {
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            javax.crypto.spec.SecretKeySpec key = new javax.crypto.spec.SecretKeySpec(apiV3Key.getBytes("UTF-8"), "AES");
            javax.crypto.spec.GCMParameterSpec spec = new javax.crypto.spec.GCMParameterSpec(128, nonce.getBytes("UTF-8"));
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, spec);
            if (associatedData != null && !associatedData.isEmpty()) {
                cipher.updateAAD(associatedData.getBytes("UTF-8"));
            }
            byte[] decrypted = cipher.doFinal(java.util.Base64.getDecoder().decode(ciphertext));
            return new String(decrypted, "UTF-8");
        } catch (Exception e) {
            log.error("[V3回调] 解密通知失败", e);
            throw new BusinessException(ErrorCode.ERROR, "解密微信通知失败: " + e.getMessage());
        }
    }

    @Override
    public PageResult<CommissionDetailVO> getCommissionDetailList(Long userId, CommissionDetailQueryDTO query) {
        LambdaQueryWrapper<CommissionRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CommissionRecord::getUserId, userId);

        if (query.getStatus() != null) {
            wrapper.eq(CommissionRecord::getStatus, query.getStatus());
        }
        if (query.getSettleType() != null) {
            wrapper.eq(CommissionRecord::getSettleType, query.getSettleType());
        }
        // 时间范围
        if (query.getStartTime() != null) {
            wrapper.ge(CommissionRecord::getCreateTime, LocalDateTime.parse(query.getStartTime(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        }
        if (query.getEndTime() != null) {
            wrapper.le(CommissionRecord::getCreateTime, LocalDateTime.parse(query.getEndTime(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        }
        wrapper.orderByDesc(CommissionRecord::getCreateTime);

        // 分页查询
        Page<CommissionRecord> page = new Page<>(query.getPage(), query.getPageSize());
        Page<CommissionRecord> result = commissionRecordMapper.selectPage(page, wrapper);

        // 转换VO
        List<CommissionDetailVO> voList = result.getRecords().stream().map(record -> {
            CommissionDetailVO vo = new CommissionDetailVO();
            vo.setId(record.getId());
            vo.setCommissionAmount(record.getCommissionAmount());
            vo.setStatus(record.getStatus());
            vo.setStatusText(getDetailStatusText(record.getStatus()));
            vo.setSettleType(record.getSettleType());
            vo.setSettleTypeText(getSettleTypeText(record.getSettleType()));
            vo.setCommissionLevel(record.getCommissionLevel());
            vo.setExpectedSettleTime(record.getExpectedSettleTime() != null
                ? record.getExpectedSettleTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : null);
            vo.setSettleTime(record.getSettleTime() != null
                ? record.getSettleTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : null);
            vo.setCreateTime(record.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            vo.setRemark(record.getRemark());

            // 构建来源描述（关联查询source_user的昵称）
            User sourceUser = userMapper.selectById(record.getSourceUserId());
            String sourceNickname = sourceUser != null ? sourceUser.getNickname() : "用户" + record.getSourceUserId();
            vo.setSourceDescription(getSourceDescription(record.getSourceType(), sourceNickname));

            // 设置来源用户头像和昵称
            if (sourceUser != null) {
                vo.setUserNickname(sourceUser.getNickname());
                String avatar = sourceUser.getAvatarUrl();
                if ((avatar == null || avatar.isEmpty()) && sourceUser.getAvatarName() != null && !sourceUser.getAvatarName().isEmpty()) {
                    String avatarName = sourceUser.getAvatarName().replaceFirst("^/uploads/", "");
                    avatar = systemConfigService.getFileBaseUrl() + "/" + avatarName;
                }
                vo.setUserAvatar(avatar);
            }

            return vo;
        }).collect(Collectors.toList());

        return new PageResult<>(voList, result.getTotal());
    }

    @Override
    public Map<String, Object> getGlobalCommissionSummary() {
        // 佣金总余额：所有用户 commission_account.available_balance 之和
        LambdaQueryWrapper<CommissionAccount> accountWrapper = new LambdaQueryWrapper<>();
        List<CommissionAccount> allAccounts = commissionAccountMapper.selectList(accountWrapper);
        BigDecimal totalAvailableBalance = allAccounts.stream()
                .map(CommissionAccount::getAvailableBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 待结算佣金总金额：所有 status=0 的 commission_record.commission_amount 之和
        LambdaQueryWrapper<CommissionRecord> pendingWrapper = new LambdaQueryWrapper<>();
        pendingWrapper.eq(CommissionRecord::getStatus, 0);
        List<CommissionRecord> pendingRecords = commissionRecordMapper.selectList(pendingWrapper);
        BigDecimal totalPendingAmount = pendingRecords.stream()
                .map(CommissionRecord::getCommissionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> summary = new java.util.HashMap<>();
        summary.put("totalAvailableBalance", totalAvailableBalance);
        summary.put("totalPendingAmount", totalPendingAmount);
        return summary;
    }

    @Override
    public PageResult<CommissionDetailVO> getAdminCommissionRecordList(
            Integer page, Integer pageSize, Integer status, Integer settleType,
            Long userId, String userNickname, String startTime, String endTime) {

        LambdaQueryWrapper<CommissionRecord> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(CommissionRecord::getUserId, userId);
        }
        // 按昵称模糊搜索：先查user表拿到匹配的userId列表，再作为in条件
        if (userNickname != null && !userNickname.trim().isEmpty() && userId == null) {
            LambdaQueryWrapper<User> userWrapper = new LambdaQueryWrapper<>();
            userWrapper.like(User::getNickname, userNickname.trim());
            List<Long> matchedUserIds = userMapper.selectList(userWrapper)
                    .stream().map(User::getId).collect(Collectors.toList());
            if (matchedUserIds.isEmpty()) {
                return new PageResult<>(java.util.Collections.emptyList(), 0L);
            }
            wrapper.in(CommissionRecord::getUserId, matchedUserIds);
        }
        if (status != null) {
            wrapper.eq(CommissionRecord::getStatus, status);
        }
        if (settleType != null) {
            wrapper.eq(CommissionRecord::getSettleType, settleType);
        }
        if (startTime != null && !startTime.trim().isEmpty()) {
            wrapper.ge(CommissionRecord::getCreateTime,
                    LocalDateTime.parse(startTime, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        }
        if (endTime != null && !endTime.trim().isEmpty()) {
            wrapper.le(CommissionRecord::getCreateTime,
                    LocalDateTime.parse(endTime, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        }
        wrapper.orderByDesc(CommissionRecord::getCreateTime);

        Page<CommissionRecord> pageObj = new Page<>(page, pageSize);
        Page<CommissionRecord> result = commissionRecordMapper.selectPage(pageObj, wrapper);

        // 批量收集当前页涉及的所有 userId（去重）
        Set<Long> allUserIds = new java.util.HashSet<>();
        for (CommissionRecord r : result.getRecords()) {
            allUserIds.add(r.getUserId());
            if (r.getSourceUserId() != null) allUserIds.add(r.getSourceUserId());
        }

        // 批量查询用户信息（昵称、头像）
        Map<Long, User> userMap = new java.util.HashMap<>();
        if (!allUserIds.isEmpty()) {
            List<User> users = userMapper.selectBatchIds(allUserIds);
            for (User u : users) {
                userMap.put(u.getId(), u);
            }
        }

        // 批量查询佣金账户余额（获佣用户）
        Set<Long> commissionUserIds = result.getRecords().stream()
                .map(CommissionRecord::getUserId).collect(Collectors.toSet());
        Map<Long, BigDecimal> balanceMap = new java.util.HashMap<>();
        if (!commissionUserIds.isEmpty()) {
            List<CommissionAccount> accounts = commissionAccountMapper.selectList(
                    new LambdaQueryWrapper<CommissionAccount>().in(CommissionAccount::getUserId, commissionUserIds));
            for (CommissionAccount acc : accounts) {
                balanceMap.put(acc.getUserId(), acc.getAvailableBalance());
            }
        }

        // 批量查询待结算佣金（status=0 按 userId 聚合）
        Map<Long, BigDecimal> pendingMap = new java.util.HashMap<>();
        if (!commissionUserIds.isEmpty()) {
            List<CommissionRecord> pendingRecords = commissionRecordMapper.selectList(
                    new LambdaQueryWrapper<CommissionRecord>()
                            .in(CommissionRecord::getUserId, commissionUserIds)
                            .eq(CommissionRecord::getStatus, 0));
            for (CommissionRecord pr : pendingRecords) {
                pendingMap.merge(pr.getUserId(), pr.getCommissionAmount(), BigDecimal::add);
            }
        }

        List<CommissionDetailVO> voList = result.getRecords().stream().map(record -> {
            CommissionDetailVO vo = new CommissionDetailVO();
            vo.setId(record.getId());
            vo.setCommissionAmount(record.getCommissionAmount());
            vo.setStatus(record.getStatus());
            vo.setStatusText(getDetailStatusText(record.getStatus()));
            vo.setSettleType(record.getSettleType());
            vo.setSettleTypeText(getSettleTypeText(record.getSettleType()));
            vo.setCommissionLevel(record.getCommissionLevel());
            vo.setExpectedSettleTime(record.getExpectedSettleTime() != null
                    ? record.getExpectedSettleTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : null);
            vo.setSettleTime(record.getSettleTime() != null
                    ? record.getSettleTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : null);
            vo.setCreateTime(record.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            vo.setRemark(record.getRemark());
            vo.setOrderNo(record.getOrderNo());
            vo.setBaseAmount(record.getBaseAmount());
            vo.setCommissionRate(record.getCommissionRate());
            vo.setSourceType(record.getSourceType());
            vo.setUserId(record.getUserId());
            vo.setBalanceBefore(record.getBalanceBefore());
            vo.setBalanceAfter(record.getBalanceAfter());

            // 获佣用户信息（昵称、头像、是否删除）
            User commissionUser = userMap.get(record.getUserId());
            if (commissionUser == null) {
                vo.setUserNickname("用户" + record.getUserId());
                vo.setUserDeleted(true);
                vo.setUserAvatar(null);
            } else {
                String nickname = (commissionUser.getNickname() != null && !commissionUser.getNickname().trim().isEmpty())
                        ? commissionUser.getNickname() : "用户" + record.getUserId();
                vo.setUserNickname(nickname);
                vo.setUserDeleted(false);
                vo.setUserAvatar(commissionUser.getAvatarUrl());
            }

            // 用户佣金余额和待结算金额
            BigDecimal avail = balanceMap.getOrDefault(record.getUserId(), BigDecimal.ZERO);
            BigDecimal pending = pendingMap.getOrDefault(record.getUserId(), BigDecimal.ZERO);
            vo.setAvailableBalance(avail);
            vo.setPendingAmount(pending);
            vo.setTotalBalance(avail.add(pending));

            // 来源描述
            User sourceUser = userMap.get(record.getSourceUserId());
            String sourceNickname = sourceUser != null ? sourceUser.getNickname() : "用户" + record.getSourceUserId();
            vo.setSourceDescription(getSourceDescription(record.getSourceType(), sourceNickname));

            return vo;
        }).collect(Collectors.toList());

        return new PageResult<>(voList, result.getTotal());
    }

    // 佣金明细辅助方法
    private String getDetailStatusText(Integer status) {
        switch (status) {
            case 0: return "待结算";
            case 1: return "已结算";
            case 2: return "已扣除";
            case 3: return "已消费";
            default: return "未知";
        }
    }

    private String getSettleTypeText(Integer settleType) {
        if (settleType == null) return "默认";
        switch (settleType) {
            case 1: return "会员返现T+2";
            case 2: return "交易佣金T+10";
            case 3: return "代理商返佣T+2";
            default: return "默认";
        }
    }

    private String getSourceDescription(Integer sourceType, String nickname) {
        switch (sourceType) {
            case 3: return "会员升级返现 - " + nickname;
            case 4: return "商品交易佣金 - " + nickname;
            case 5: return "卡密销售佣金 - " + nickname;
            case 6: return "下级卡密分成 - " + nickname;
            case 7: return "团队卡密奖励 - " + nickname;
            case 8: return "代理商购买佣金 - " + nickname;
            default: return "佣金收入 - " + nickname;
        }
    }
}
