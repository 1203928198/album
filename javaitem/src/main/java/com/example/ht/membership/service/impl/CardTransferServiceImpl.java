package com.example.ht.membership.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.commission.entity.CommissionAccount;
import com.example.ht.commission.entity.CommissionRecord;
import com.example.ht.commission.enums.CommissionSourceType;
import com.example.ht.commission.enums.CommissionStatus;
import com.example.ht.commission.mapper.CommissionAccountMapper;
import com.example.ht.commission.mapper.CommissionRecordMapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.membership.dto.GiftPurchaseDTO;
import com.example.ht.membership.dto.SubordinateVO;
import com.example.ht.membership.dto.TransferCardDTO;
import com.example.ht.membership.dto.TransferResultVO;
import com.example.ht.membership.entity.AgentCardTransfer;
import com.example.ht.membership.entity.UserAgent;
import com.example.ht.membership.mapper.AgentCardTransferMapper;
import com.example.ht.membership.mapper.UserAgentMapper;
import com.example.ht.membership.service.AgentPurchaseService;
import com.example.ht.membership.service.CardTransferService;
import com.example.ht.membership.util.AgentPriceUtil;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.mapper.AdminCardSecretMapper;
import com.example.ht.newdata.mapper.AdminPackageCardMapper;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.PlatformPaymentRequest;
import com.example.ht.payment.dto.VirtualPayCreateOrderDto;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.PlatformPaymentService;
import com.example.ht.common.PageResult;
import com.example.ht.payment.service.VirtualPaymentService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 卡密赠送服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CardTransferServiceImpl implements CardTransferService {

    private final AgentPurchaseService agentPurchaseService;
    private final UserAgentMapper userAgentMapper;
    private final AdminCardSecretMapper adminCardSecretMapper;
    private final AdminPackageCardMapper adminPackageCardMapper;
    private final AdminPackageMapper adminPackageMapper;
    private final AgentCardTransferMapper agentCardTransferMapper;
    private final CommissionAccountMapper commissionAccountMapper;
    private final CommissionRecordMapper commissionRecordMapper;
    private final PlatformPaymentService platformPaymentService;
    private final OrderInfoMapper orderInfoMapper;
    private final UserMapper userMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final VirtualPaymentService virtualPaymentService;

    /** 卡密锁定有效期（分钟） */
    private static final int LOCK_EXPIRE_MINUTES = 30;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TransferResultVO transferCards(Long userId, TransferCardDTO dto) {
        log.info("代理商 {} 赠送卡密给用户 {}, 卡密数量: {}, 支付方式: {}",
                userId, dto.getTargetUserId(), dto.getCardIds().size(), dto.getPaymentMethod());

        // 0. 校验代理商身份
        if (!agentPurchaseService.isAgent(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅代理商可赠送卡密");
        }

        // 获取代理商信息
        UserAgent agentInfo = userAgentMapper.selectOne(
                new LambdaQueryWrapper<UserAgent>()
                        .eq(UserAgent::getUserId, userId)
                        .eq(UserAgent::getStatus, UserAgent.STATUS_ENABLED));
        if (agentInfo == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "代理商信息不存在");
        }

        // ★ 修正31：获取代理商等级
        AdminPackageCard agentPackage = adminPackageCardMapper.selectById(agentInfo.getAgentPackageId());
        int agentLevel = agentPackage != null && agentPackage.getAgentLevel() != null
                ? agentPackage.getAgentLevel() : 1;

        // 1. 校验目标用户不是自己
        if (userId.equals(dto.getTargetUserId())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能赠送给自己");
        }

        // 2. 查询并校验所有卡密
        List<AdminCardSecret> cards = new ArrayList<>();
        boolean hasAgentCards = false;
        for (Integer cardId : dto.getCardIds()) {
            AdminCardSecret card = adminCardSecretMapper.selectById(cardId);
            if (card == null || card.getDeleted() == 1) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "卡密不存在: " + cardId);
            }
            if (!userId.equals(card.getCurrentOwnerId())) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作此卡密: " + cardId);
            }
            if (card.getIsActivated() == AdminCardSecret.ACTIVATED_YES) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "已激活的卡密不能赠送: " + card.getCardAccount());
            }
            if (card.getTransferStatus() != null && card.getTransferStatus() != 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "卡密已在赠送流程中: " + card.getCardAccount());
            }
            if (card.getCardType() != null && card.getCardType() == AdminCardSecret.CARD_TYPE_AGENT) {
                hasAgentCards = true;
            }
            cards.add(card);
        }

        // ★ 修正31：校验赠送权限 — 2级代理商不能赠送代理商卡密
        if (hasAgentCards && agentLevel != 1) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅1级代理商可赠送代理商卡密");
        }

        // ★ 修正32：校验赠送目标身份 — 已是1级代理商不能接收2级代理商卡密
        if (hasAgentCards) {
            UserAgent targetAgent = userAgentMapper.selectOne(
                    new LambdaQueryWrapper<UserAgent>()
                            .eq(UserAgent::getUserId, dto.getTargetUserId())
                            .eq(UserAgent::getStatus, UserAgent.STATUS_ENABLED));
            if (targetAgent != null) {
                AdminPackageCard targetPkg = adminPackageCardMapper.selectById(targetAgent.getAgentPackageId());
                if (targetPkg != null && targetPkg.getAgentLevel() != null && targetPkg.getAgentLevel() == 1) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "目标用户已是1级代理商，无需赠送2级代理商卡密");
                }
            }
        }

        // 3. 计算赠送费用
        BigDecimal totalCost = calculateTransferCost(cards, agentPackage);

        // 4. 生成赠送订单号
        String orderNo = "TRANSFER_" + System.currentTimeMillis() + "_" + RandomUtil.randomNumbers(4);

        // 5. 根据支付方式处理
        int paymentMethod = dto.getPaymentMethod();
        TransferResultVO result = new TransferResultVO();
        result.setOrderNo(orderNo);
        result.setCardCount(cards.size());
        result.setTotalAmount(totalCost);

        switch (paymentMethod) {
            case AgentCardTransfer.PAY_FREE:
                // 免费赠送 — 直接完成
                doTransfer(userId, dto.getTargetUserId(), cards, orderNo,
                        AgentCardTransfer.PAY_FREE, BigDecimal.ZERO, dto.getRemark());
                result.setNeedPay(false);
                result.setPaymentMethodText("免费赠送");
                break;

            case AgentCardTransfer.PAY_COMMISSION:
                // 佣金支付 — 扣减佣金后完成
                deductCommission(userId, totalCost, dto.getTargetUserId(), orderNo, 0L);
                doTransfer(userId, dto.getTargetUserId(), cards, orderNo,
                        AgentCardTransfer.PAY_COMMISSION, totalCost, dto.getRemark());
                result.setNeedPay(false);
                result.setPaymentMethodText("佣金支付");
                break;

            case AgentCardTransfer.PAY_WECHAT:
                // 微信支付 — 锁定卡密，创建待支付记录
                lockCards(cards, orderNo);
                createPendingTransferRecords(userId, dto.getTargetUserId(), cards, orderNo,
                        totalCost, dto.getRemark());
                // 创建支付订单
                PaymentResponseDTO paymentResponse = createTransferPayment(
                        userId, orderNo, totalCost, cards.size());
                result.setNeedPay(true);
                result.setPaymentMethodText("微信支付");
                result.setPaymentParams(paymentResponse);
                break;

            default:
                throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的支付方式: " + paymentMethod);
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeTransferAfterPayment(String orderNo) {
        log.info("支付完成，执行赠送: orderNo={}", orderNo);

        // 查询待支付的赠送记录
        List<AgentCardTransfer> transfers = agentCardTransferMapper.selectList(
                new LambdaQueryWrapper<AgentCardTransfer>()
                        .eq(AgentCardTransfer::getOrderNo, orderNo)
                        .eq(AgentCardTransfer::getStatus, AgentCardTransfer.STATUS_PENDING));
        if (transfers.isEmpty()) {
            log.warn("赠送记录不存在或已处理: orderNo={}", orderNo);
            return;
        }

        Long agentUserId = transfers.get(0).getAgentUserId();
        Long targetUserId = transfers.get(0).getTargetUserId();

        for (AgentCardTransfer transfer : transfers) {
            // 更新赠送记录状态
            transfer.setStatus(AgentCardTransfer.STATUS_COMPLETED);
            agentCardTransferMapper.updateById(transfer);

            // 更新卡密所有权
            AdminCardSecret card = adminCardSecretMapper.selectById(transfer.getCardSecretId());
            if (card != null) {
                card.setCurrentOwnerId(targetUserId);
                card.setTransferStatus(1);
                card.setTransferToUserId(targetUserId);
                card.setTransferTime(LocalDateTime.now());
                card.setLockOrderNo(null);
                card.setLockExpireTime(null);
                adminCardSecretMapper.updateById(card);
            }
        }

        log.info("赠送完成: orderNo={}, from={}, to={}, count={}",
                orderNo, agentUserId, targetUserId, transfers.size());

        // 卡密赠送为虚拟商品，支付完成后直接标记订单为已完成
        OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(orderNo);
        if (orderInfo != null) {
            orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
            orderInfo.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(orderInfo);
            log.info("卡密赠送订单 {} 已标记为已完成", orderNo);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelExpiredTransfers() {
        LocalDateTime now = LocalDateTime.now();

        // 查找锁定已过期的卡密
        List<AdminCardSecret> lockedCards = adminCardSecretMapper.selectList(
                new LambdaQueryWrapper<AdminCardSecret>()
                        .eq(AdminCardSecret::getTransferStatus, 2)
                        .isNotNull(AdminCardSecret::getLockExpireTime)
                        .lt(AdminCardSecret::getLockExpireTime, now));

        if (lockedCards.isEmpty()) {
            return;
        }

        log.info("释放 {} 张过期锁定的卡密", lockedCards.size());

        for (AdminCardSecret card : lockedCards) {
            String lockOrderNo = card.getLockOrderNo();

            // 释放卡密锁定
            card.setTransferStatus(0);
            card.setLockOrderNo(null);
            card.setLockExpireTime(null);
            adminCardSecretMapper.updateById(card);

            // 取消对应的赠送记录
            if (lockOrderNo != null) {
                agentCardTransferMapper.update(null,
                        new LambdaUpdateWrapper<AgentCardTransfer>()
                                .eq(AgentCardTransfer::getOrderNo, lockOrderNo)
                                .eq(AgentCardTransfer::getStatus, AgentCardTransfer.STATUS_PENDING)
                                .set(AgentCardTransfer::getStatus, AgentCardTransfer.STATUS_CANCELLED));
            }
        }
    }

    // ==================== 私有方法 ====================

    /**
     * ★ 修正25：计算赠送费用（带空值防御）
     */
    private BigDecimal calculateTransferCost(List<AdminCardSecret> cards, AdminPackageCard agentPackage) {
        BigDecimal discountRate = (agentPackage != null && agentPackage.getDiscountRate() != null)
                ? agentPackage.getDiscountRate()
                : BigDecimal.ONE;

        BigDecimal totalCost = BigDecimal.ZERO;
        for (AdminCardSecret card : cards) {
            BigDecimal unitPrice = getCardUnitPrice(card);
            if (unitPrice != null) {
                BigDecimal discounted = unitPrice.multiply(discountRate).setScale(2, RoundingMode.HALF_UP);
                totalCost = totalCost.add(discounted);
            }
        }
        return totalCost;
    }

    private BigDecimal getCardUnitPrice(AdminCardSecret card) {
        if (card.getCardType() != null && card.getCardType() == AdminCardSecret.CARD_TYPE_AGENT) {
            if (card.getAgentPackageId() != null) {
                AdminPackageCard pkg = adminPackageCardMapper.selectById(card.getAgentPackageId());
                return AgentPriceUtil.activityPriceOrZero(pkg);
            }
        } else {
            if (card.getPackageId() != null) {
                AdminPackage pkg = adminPackageMapper.selectById(card.getPackageId());
                return pkg != null ? pkg.getPrice() : null;
            }
        }
        return null;
    }

    /**
     * 执行赠送（免费/佣金支付路径）
     */
    private void doTransfer(Long agentUserId, Long targetUserId, List<AdminCardSecret> cards,
                            String orderNo, int paymentMethod, BigDecimal totalAmount, String remark) {
        BigDecimal perCardAmount = cards.size() > 0
                ? totalAmount.divide(BigDecimal.valueOf(cards.size()), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        for (AdminCardSecret card : cards) {
            // 创建赠送记录（含修正28：package_id/package_name）
            AgentCardTransfer transfer = new AgentCardTransfer();
            transfer.setOrderNo(orderNo);
            transfer.setAgentUserId(agentUserId);
            transfer.setTargetUserId(targetUserId);
            transfer.setCardSecretId(card.getId());
            transfer.setCardType(card.getCardType());
            transfer.setPaymentMethod(paymentMethod);
            transfer.setPaymentAmount(perCardAmount);
            transfer.setStatus(AgentCardTransfer.STATUS_COMPLETED);
            transfer.setRemark(remark);
            fillTransferPackageInfo(transfer, card);
            agentCardTransferMapper.insert(transfer);

            // 更新卡密所有权
            card.setCurrentOwnerId(targetUserId);
            card.setTransferStatus(1);
            card.setTransferToUserId(targetUserId);
            card.setTransferTime(LocalDateTime.now());
            adminCardSecretMapper.updateById(card);
        }

        log.info("赠送完成: orderNo={}, from={}, to={}, count={}, method={}",
                orderNo, agentUserId, targetUserId, cards.size(), paymentMethod);
    }

    /**
     * ★ 修正28：填充 package_id / package_name
     */
    private void fillTransferPackageInfo(AgentCardTransfer transfer, AdminCardSecret card) {
        if (card.getCardType() != null && card.getCardType() == AdminCardSecret.CARD_TYPE_AGENT) {
            transfer.setPackageId(card.getAgentPackageId());
            if (card.getAgentPackageId() != null) {
                AdminPackageCard pkg = adminPackageCardMapper.selectById(card.getAgentPackageId());
                transfer.setPackageName(pkg != null ? pkg.getPackageName() : null);
            }
        } else {
            transfer.setPackageId(card.getPackageId());
            if (card.getPackageId() != null) {
                AdminPackage pkg = adminPackageMapper.selectById(card.getPackageId());
                transfer.setPackageName(pkg != null ? pkg.getPackageName() : null);
            }
        }
    }

    /**
     * 锁定卡密（微信支付路径，修正21）
     */
    private void lockCards(List<AdminCardSecret> cards, String orderNo) {
        LocalDateTime lockExpire = LocalDateTime.now().plusMinutes(LOCK_EXPIRE_MINUTES);
        for (AdminCardSecret card : cards) {
            card.setTransferStatus(2);
            card.setLockOrderNo(orderNo);
            card.setLockExpireTime(lockExpire);
            adminCardSecretMapper.updateById(card);
        }
        log.info("锁定 {} 张卡密, orderNo={}, 过期时间={}", cards.size(), orderNo, lockExpire);
    }

    /**
     * 创建待支付赠送记录
     */
    private void createPendingTransferRecords(Long agentUserId, Long targetUserId,
                                              List<AdminCardSecret> cards, String orderNo,
                                              BigDecimal totalAmount, String remark) {
        BigDecimal perCardAmount = cards.size() > 0
                ? totalAmount.divide(BigDecimal.valueOf(cards.size()), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        for (AdminCardSecret card : cards) {
            AgentCardTransfer transfer = new AgentCardTransfer();
            transfer.setOrderNo(orderNo);
            transfer.setAgentUserId(agentUserId);
            transfer.setTargetUserId(targetUserId);
            transfer.setCardSecretId(card.getId());
            transfer.setCardType(card.getCardType());
            transfer.setPaymentMethod(AgentCardTransfer.PAY_WECHAT);
            transfer.setPaymentAmount(perCardAmount);
            transfer.setStatus(AgentCardTransfer.STATUS_PENDING);
            transfer.setRemark(remark);
            fillTransferPackageInfo(transfer, card);
            agentCardTransferMapper.insert(transfer);
        }
    }

    /**
     * 佣金扣减并记录消费明细
     */
    private void deductCommission(Long userId, BigDecimal amount, Long targetUserId, String orderNo, Long sourceId) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        CommissionAccount account = commissionAccountMapper.selectOne(
                new LambdaQueryWrapper<CommissionAccount>()
                        .eq(CommissionAccount::getUserId, userId));
        if (account == null || account.getAvailableBalance().compareTo(amount) < 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "佣金余额不足");
        }
        int result = commissionAccountMapper.decreaseBalance(userId, amount, account.getVersion());
        if (result == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "佣金扣减失败，请重试");
        }

        // 创建佣金消费记录
        CommissionRecord record = new CommissionRecord();
        record.setUserId(userId);
        record.setSourceUserId(targetUserId);
        record.setOrderNo(orderNo);
        record.setSourceType(CommissionSourceType.CARD_TRANSFER_PAYMENT.getCode());
        record.setSourceId(sourceId != null ? sourceId : 0L);
        record.setCommissionType(1);
        record.setCommissionLevel(0);
        record.setBaseAmount(amount);
        record.setCommissionRate(BigDecimal.ZERO);
        record.setCommissionAmount(amount);
        record.setStatus(CommissionStatus.SPENT.getCode());
        record.setRemark("佣金购买赠送卡密");
        commissionRecordMapper.insert(record);
        log.info("佣金消费记录已创建: 用户 {} 消费 {}, 订单 {}", userId, amount, orderNo);
    }

    /**
     * 创建微信支付订单
     */
    private PaymentResponseDTO createTransferPayment(Long userId, String orderNo,
                                                     BigDecimal totalAmount, int cardCount) {
        // 创建业务订单记录
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.CARD_TRANSFER.getCode());
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);
        orderInfo.setProductId(0L);
        orderInfo.setProductName("卡密赠送 x" + cardCount);
        orderInfo.setQuantity(cardCount);
        orderInfo.setUnitPrice(totalAmount);
        orderInfo.setTotalAmount(totalAmount);
        orderInfo.setOrderStatus(0);
        orderInfo.setPayStatus(0);
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);

        PlatformPaymentRequest request = PlatformPaymentRequest.builder()
                .userId(userId)
                .bizOrderNo(orderNo)
                .amount(totalAmount)
                .orderType("CARD_TRANSFER")
                .subject("卡密赠送 x" + cardCount)
                .build();

        return platformPaymentService.createPlatformPayment(request);
    }

    // ==================== 赠送购买 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TransferResultVO giftPurchase(Long userId, GiftPurchaseDTO dto, String code,
                                          javax.servlet.http.HttpServletRequest httpRequest) {
        log.info("代理商 {} 赠送购买卡密，目标: {}, 卡密类型: {}, 套餐: {}, 数量: {}, 支付方式: {}",
                userId, dto.getTargetUserId(), dto.getCardType(), dto.getPackageId(),
                dto.getQuantity(), dto.getPaymentMethod());

        AdminPackageCard agentPackage = checkBuyEnable(userId, dto);

        // 4. 查询套餐信息并计算价格
        BigDecimal unitPrice;
        String productName;
        if (dto.getCardType() == AdminCardSecret.CARD_TYPE_AGENT) {
            AdminPackageCard pkg = adminPackageCardMapper.selectById(dto.getPackageId().intValue());
            if (pkg == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
            }
            unitPrice = AgentPriceUtil.requireActivityPrice(pkg, "赠送代理商卡密");
            productName = pkg.getPackageName();
        } else {
            AdminPackage pkg = adminPackageMapper.selectById(dto.getPackageId().intValue());
            if (pkg == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "会员套餐不存在");
            }
            unitPrice = pkg.getPrice();
            productName = pkg.getPackageName();
        }

        // 应用购买者的批发折扣
        BigDecimal discountRate = BigDecimal.ONE;
        if (agentPackage != null && agentPackage.getDiscountRate() != null) {
            discountRate = agentPackage.getDiscountRate();
        }
        unitPrice = unitPrice.multiply(discountRate)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(dto.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);

        log.info("赠送卡密定价: userId={}, 折扣率={}, 折后单价={}, 数量={}, 总价={}",
                userId, discountRate, unitPrice, dto.getQuantity(), totalAmount);

        // 5. 生成订单号
        String orderNo = "GIFT_" + System.currentTimeMillis() + "_" + RandomUtil.randomNumbers(4);

        // 6. 根据支付方式处理
        TransferResultVO result = new TransferResultVO();
        result.setOrderNo(orderNo);
        result.setCardCount(dto.getQuantity());
        result.setTotalAmount(totalAmount);

        int paymentMethod = dto.getPaymentMethod();
        if (paymentMethod == AgentCardTransfer.PAY_COMMISSION) {
            // 佣金支付 — 扣减佣金后直接生成卡密
            deductCommission(userId, totalAmount, dto.getTargetUserId(), orderNo, dto.getPackageId().longValue());
            generateGiftCards(userId, dto.getTargetUserId(), dto, productName, orderNo, totalAmount);
            result.setNeedPay(false);
            result.setPaymentMethodText("佣金支付");
        } else if (paymentMethod == AgentCardTransfer.PAY_WECHAT) {
            // 微信支付 — 创建OrderInfo，调用平台支付
            OrderInfo orderInfo = new OrderInfo();
            orderInfo.setOrderNo(orderNo);
            orderInfo.setOrderType(OrderType.GIFT_PURCHASE.getCode());
            orderInfo.setUserId(userId);
            orderInfo.setSellerId(dto.getTargetUserId());  // 存储赠送目标用户ID
            orderInfo.setProductId(dto.getPackageId());
            orderInfo.setProductName("赠送购买-" + productName + " x" + dto.getQuantity());
            orderInfo.setQuantity(dto.getQuantity());
            orderInfo.setUnitPrice(unitPrice);
            orderInfo.setTotalAmount(totalAmount);
            orderInfo.setRemark(String.valueOf(dto.getCardType()));  // 存储卡密类型
            orderInfo.setOrderStatus(0);
            orderInfo.setPayStatus(0);
            orderInfo.setCreateTime(LocalDateTime.now());
            orderInfo.setUpdateTime(LocalDateTime.now());
            orderInfo.setDeleted(0);
            orderInfoMapper.insert(orderInfo);

            // 获取客户端IP
            String clientIp = null;
            if (httpRequest != null) {
                clientIp = httpRequest.getRemoteAddr();
            }

            PlatformPaymentRequest platformRequest = PlatformPaymentRequest.builder()
                    .userId(userId)
                    .bizOrderNo(orderNo)
                    .amount(totalAmount)
                    .orderType(OrderType.GIFT_PURCHASE.name())
                    .subject("赠送购买-" + productName + " x" + dto.getQuantity())
                    .clientIp(clientIp)
                    .payerWxCode(code)
                    .build();

            PaymentResponseDTO paymentResponse = platformPaymentService.createPlatformPayment(platformRequest);
            result.setNeedPay(true);
            result.setPaymentMethodText("微信支付");
            result.setPaymentParams(paymentResponse);
        } else {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的支付方式: " + paymentMethod);
        }

        return result;
    }

    /**
     * 校验赠送卡密是否可购买，返回代理商套餐信息
     * @param userId
     * @param dto
     * @return
     */
    private AdminPackageCard checkBuyEnable(Long userId, GiftPurchaseDTO dto) {
        // 1. 校验代理商身份
        if (!agentPurchaseService.isAgent(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅代理商可赠送卡密");
        }

        UserAgent agentInfo = userAgentMapper.selectOne(
                new LambdaQueryWrapper<UserAgent>()
                        .eq(UserAgent::getUserId, userId)
                        .eq(UserAgent::getStatus, UserAgent.STATUS_ENABLED));
        if (agentInfo == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "代理商信息不存在");
        }

        // 获取代理商等级
        AdminPackageCard agentPackage = adminPackageCardMapper.selectById(agentInfo.getAgentPackageId());
        int agentLevel = agentPackage != null && agentPackage.getAgentLevel() != null
                ? agentPackage.getAgentLevel() : 1;

        // 2. 校验目标用户
        if (userId.equals(dto.getTargetUserId())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能赠送给自己");
        }

        User targetUser = userMapper.selectById(dto.getTargetUserId());
        if (targetUser == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "目标用户不存在");
        }

        // 校验下级代理商关系（基于卡密来源，非推荐关系）
        UserAgent targetSubAgent = userAgentMapper.selectOne(
                new LambdaQueryWrapper<UserAgent>()
                        .eq(UserAgent::getUserId, dto.getTargetUserId())
                        .eq(UserAgent::getParentAgentUserId, userId)
                        .eq(UserAgent::getStatus, UserAgent.STATUS_ENABLED));
        if (targetSubAgent == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "目标用户不是您的下级代理商");
        }

        // 3. 代理商等级限制校验
        if (dto.getCardType() == AdminCardSecret.CARD_TYPE_AGENT) {
            if (agentLevel != 1) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "仅1级代理商可赠送代理商卡密");
            }
            // 目标用户如果已是1级代理商，不能赠送代理商卡密
            UserAgent targetAgent = userAgentMapper.selectOne(
                    new LambdaQueryWrapper<UserAgent>()
                            .eq(UserAgent::getUserId, dto.getTargetUserId())
                            .eq(UserAgent::getStatus, UserAgent.STATUS_ENABLED));
            if (targetAgent != null) {
                AdminPackageCard targetPkg = adminPackageCardMapper.selectById(targetAgent.getAgentPackageId());
                if (targetPkg != null && targetPkg.getAgentLevel() != null && targetPkg.getAgentLevel() == 1) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "目标用户已是1级代理商，无需赠送代理商卡密");
                }
            }
        }
        return agentPackage;
    }


    /**
     * 微信虚拟支付购买卡密赠送订单
     * 不考虑佣金支付的情况，佣金支付走agent/gift-purchase接口
     * @param userId
     * @param dto
     * @param userIp
     * @return
     */
    @Transactional
    public VirtualPayResponseDto purchaseCardTransferByWechatVirtualPay(Long userId, VirtualPayCreateOrderDto dto, String userIp) throws Exception {
        // 构建GiftPurchaseDto
        GiftPurchaseDTO giftPurchaseDTO = new GiftPurchaseDTO();
        giftPurchaseDTO.setTargetUserId(dto.getTargetUserId());
        giftPurchaseDTO.setPackageId(dto.getPackageId());
        giftPurchaseDTO.setCardType(dto.getCardType());
        giftPurchaseDTO.setQuantity(dto.getQuantity());
        giftPurchaseDTO.setPaymentMethod(AgentCardTransfer.PAY_WECHAT);

        log.info("代理商 {} 赠送购买卡密，目标: {}, 卡密类型: {}, 套餐: {}, 数量: {}, 支付方式: {}",
                userId, dto.getTargetUserId(), dto.getCardType(), dto.getPackageId(),
                dto.getQuantity(), giftPurchaseDTO.getPaymentMethod());

        AdminPackageCard agentPackage = checkBuyEnable(userId, giftPurchaseDTO);

        // 4. 查询套餐信息并计算价格
        BigDecimal originalUnitPrice;
        String productName;
        String mpProductId;
        if (dto.getCardType() == AdminCardSecret.CARD_TYPE_AGENT) {
            AdminPackageCard pkg = adminPackageCardMapper.selectById(dto.getPackageId().intValue());
            if (pkg == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
            }
            mpProductId = pkg.getMpProductId();
            originalUnitPrice = AgentPriceUtil.requireActivityPrice(pkg, "赠送代理商卡密");
            productName = pkg.getPackageName();
        } else {
            AdminPackage pkg = adminPackageMapper.selectById(dto.getPackageId().intValue());
            if (pkg == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "会员套餐不存在");
            }
            mpProductId = pkg.getMpProductId();
            originalUnitPrice = pkg.getPrice();
            productName = pkg.getPackageName();
        }

        // 应用购买者的批发折扣
        BigDecimal discountRate = BigDecimal.ONE;
        if (agentPackage != null && agentPackage.getDiscountRate() != null) {
            discountRate = agentPackage.getDiscountRate();
        }
        BigDecimal discountUnitPrice = originalUnitPrice.multiply(discountRate)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = discountUnitPrice.multiply(BigDecimal.valueOf(dto.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);

        log.info("赠送卡密定价: userId={}, 折扣率={}, 折后单价={}, 数量={}, 总价={}",
                userId, discountRate, originalUnitPrice, dto.getQuantity(), totalAmount);

        // 5. 生成订单号
        String orderNo = "GIFT_" + System.currentTimeMillis() + "_" + RandomUtil.randomNumbers(4);

        // 6. 根据支付方式处理
        TransferResultVO result = new TransferResultVO();
        result.setOrderNo(orderNo);
        result.setCardCount(dto.getQuantity());
        result.setTotalAmount(totalAmount);

        // 不考虑佣金支付，只处理微信支付
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.GIFT_PURCHASE.getCode());
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(dto.getTargetUserId());  // 存储赠送目标用户ID
        orderInfo.setProductId(dto.getPackageId());
        orderInfo.setProductName("赠送购买-" + productName + " x" + dto.getQuantity());
        orderInfo.setQuantity(dto.getQuantity());
        orderInfo.setUnitPrice(discountUnitPrice);
        orderInfo.setTotalAmount(totalAmount);
        orderInfo.setRemark(String.valueOf(dto.getCardType()));  // 存储卡密类型
        orderInfo.setOrderStatus(0);
        orderInfo.setPayStatus(0);
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);

        // 同步创建支付订单
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setBizOrderNo(orderInfo.getOrderNo());
        paymentOrder.setUserId(userId);
        paymentOrder.setPayMethod("WECHAT_VIRTUAL_PAY");
        paymentOrder.setPayType("WECHAT");
        paymentOrder.setPayScene("MINI_PROGRAM");
        // 格式化时间戳为LocalDateTime
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setPayStatus(PaymentStatus.PENDING.getCode());
        paymentOrder.setPaymentAmount(orderInfo.getTotalAmount());
        paymentOrder.setCurrency("CNY");
        paymentOrder.setClientIp(userIp);
        String payOrderNo = "PAY" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrderMapper.insert(paymentOrder);

        // 调用虚拟支付服务创建支付响应
        VirtualPayResponseDto payResponse = virtualPaymentService.createPayResponse(orderInfo.getOrderNo(),
                originalUnitPrice,
                discountUnitPrice,
                dto.getQuantity(),
                mpProductId, dto.getWxCode(), OrderType.CARD_TRANSFER.getName() + "_" + dto.getCardType());
        return payResponse;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeGiftPurchaseAfterPayment(OrderInfo orderInfo) {
        log.info("赠送购买支付成功，订单号: {}, 卡密类型: {}", orderInfo.getOrderNo(), orderInfo.getRemark());

        Long userId = orderInfo.getUserId();
        Long targetUserId = orderInfo.getSellerId();
        Long packageId = orderInfo.getProductId();
        Integer quantity = orderInfo.getQuantity() != null ? orderInfo.getQuantity() : 1;
        String cardTypeStr = orderInfo.getRemark();
        int cardType = "2".equals(cardTypeStr) ? AdminCardSecret.CARD_TYPE_AGENT : AdminCardSecret.CARD_TYPE_MEMBERSHIP;

        // 构建DTO用于复用生成逻辑
        GiftPurchaseDTO dto = new GiftPurchaseDTO();
        dto.setTargetUserId(targetUserId);
        dto.setPackageId(packageId);
        dto.setCardType(cardType);
        dto.setQuantity(quantity);
        dto.setPaymentMethod(AgentCardTransfer.PAY_WECHAT);

        // 查询套餐名称
        String productName;
        if (cardType == AdminCardSecret.CARD_TYPE_AGENT) {
            AdminPackageCard pkg = adminPackageCardMapper.selectById(packageId.intValue());
            productName = pkg != null ? pkg.getPackageName() : "代理商套餐";
        } else {
            AdminPackage pkg = adminPackageMapper.selectById(packageId.intValue());
            productName = pkg != null ? pkg.getPackageName() : "会员套餐";
        }

        generateGiftCards(userId, targetUserId, dto, productName, orderInfo.getOrderNo(), orderInfo.getTotalAmount());

        // 赠送购买为虚拟商品，支付完成后直接标记订单为已完成，跳过发货流程
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(orderInfo);
        log.info("赠送购买订单 {} 已标记为已完成（虚拟商品无需发货）", orderInfo.getOrderNo());
    }

    /**
     * 生成赠送卡密并记录赠送记录
     */
    private void generateGiftCards(Long userId, Long targetUserId, GiftPurchaseDTO dto,
                                    String productName, String orderNo, BigDecimal totalAmount) {
        int quantity = dto.getQuantity();
        BigDecimal perCardAmount = quantity > 0
                ? totalAmount.divide(BigDecimal.valueOf(quantity), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        for (int i = 0; i < quantity; i++) {
            AdminCardSecret cardSecret = new AdminCardSecret();
            cardSecret.setUserId(userId);
            cardSecret.setCurrentOwnerId(targetUserId);  // 直接归接收人
            cardSecret.setIsActivated(AdminCardSecret.ACTIVATED_NO);
            cardSecret.setDeleted(0);
            cardSecret.setCreateTime(LocalDateTime.now());
            cardSecret.setUpdateTime(LocalDateTime.now());

            if (dto.getCardType() == AdminCardSecret.CARD_TYPE_AGENT) {
                // 代理商卡密
                cardSecret.setCardType(AdminCardSecret.CARD_TYPE_AGENT);
                cardSecret.setAgentPackageId(dto.getPackageId());
                cardSecret.setAgentId(userId);
                cardSecret.setMemberId(userId);
                cardSecret.setCardAccount("wwy" + String.valueOf(System.currentTimeMillis()).substring(5)
                        + RandomUtil.randomNumbers(6));
            } else {
                // 会员卡密
                cardSecret.setCardType(AdminCardSecret.CARD_TYPE_MEMBERSHIP);
                cardSecret.setPackageId(dto.getPackageId());
                cardSecret.setMemberId(userId);
                cardSecret.setAgentId(0L);
                String timestamp = cn.hutool.core.date.DateUtil.format(
                        cn.hutool.core.date.DateUtil.date(), "yyyyMMddHHmmssSSS");
                String random = cn.hutool.core.util.StrUtil.fillBefore(
                        cn.hutool.core.util.StrUtil.toString(RandomUtil.randomInt(10000)), '0', 4);
                cardSecret.setCardAccount("KM" + timestamp + random);
            }
            cardSecret.setCardPassword(RandomUtil.randomNumbers(6));

            // 先保存卡密，拿到自增ID
            adminCardSecretMapper.insert(cardSecret);

            // 创建赠送记录（用实际的 card_secret_id）
            AgentCardTransfer transfer = new AgentCardTransfer();
            transfer.setOrderNo(orderNo);
            transfer.setAgentUserId(userId);
            transfer.setTargetUserId(targetUserId);
            transfer.setCardSecretId(cardSecret.getId() != null ? cardSecret.getId().intValue() : 0);
            transfer.setCardType(dto.getCardType());
            transfer.setPackageId(dto.getPackageId());
            transfer.setPackageName(productName);
            transfer.setPaymentMethod(dto.getPaymentMethod());
            transfer.setPaymentAmount(perCardAmount);
            transfer.setStatus(AgentCardTransfer.STATUS_COMPLETED);
            transfer.setRemark("赠送购买");
            agentCardTransferMapper.insert(transfer);
        }

        log.info("赠送购买完成: orderNo={}, from={}, to={}, quantity={}, cardType={}",
                orderNo, userId, targetUserId, quantity, dto.getCardType());
    }

    // ==================== 下级代理商查询 ====================

    @Override
    public PageResult<SubordinateVO> getSubordinates(Long userId, Integer page, Integer pageSize) {
        log.info("查询代理商 {} 的下级列表, page={}, pageSize={}", userId, page, pageSize);

        // 1. 校验代理商身份
        if (!agentPurchaseService.isAgent(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅代理商可查看下级列表");
        }

        // 2. 从 user_agent 表查询 parent_agent_user_id = userId 的下级代理商
        LambdaQueryWrapper<UserAgent> agentWrapper = new LambdaQueryWrapper<>();
        agentWrapper.eq(UserAgent::getParentAgentUserId, userId);
        agentWrapper.eq(UserAgent::getStatus, UserAgent.STATUS_ENABLED);
        agentWrapper.orderByDesc(UserAgent::getBecomeTime);
        List<UserAgent> allSubordinates = userAgentMapper.selectList(agentWrapper);

        if (allSubordinates.isEmpty()) {
            return new PageResult<>(new ArrayList<>(), 0L, (long) page, (long) pageSize);
        }

        // 3. 过滤掉已删除的用户
        Set<Long> agentUserIds = allSubordinates.stream()
                .map(UserAgent::getUserId)
                .collect(Collectors.toSet());
        Set<Long> existingUserIds = userMapper.selectBatchIds(agentUserIds).stream()
                .map(User::getId)
                .collect(Collectors.toSet());
        allSubordinates = allSubordinates.stream()
                .filter(agent -> existingUserIds.contains(agent.getUserId()))
                .collect(Collectors.toList());

        if (allSubordinates.isEmpty()) {
            return new PageResult<>(new ArrayList<>(), 0L, (long) page, (long) pageSize);
        }

        // 4. 手动分页
        long total = allSubordinates.size();
        int fromIndex = (page - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, allSubordinates.size());
        if (fromIndex >= allSubordinates.size()) {
            return new PageResult<>(new ArrayList<>(), total, (long) page, (long) pageSize);
        }
        List<UserAgent> pagedAgents = allSubordinates.subList(fromIndex, toIndex);

        // 5. 批量查询用户信息
        Set<Long> pagedUserIds = pagedAgents.stream()
                .map(UserAgent::getUserId)
                .collect(Collectors.toSet());
        Map<Long, User> userMap = userMapper.selectBatchIds(pagedUserIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        // 6. 批量查询代理商套餐名称
        Set<Long> packageIds = pagedAgents.stream()
                .map(UserAgent::getAgentPackageId)
                .collect(Collectors.toSet());
        Map<Long, AdminPackageCard> packageMap = adminPackageCardMapper.selectBatchIds(
                packageIds.stream().map(Long::intValue).collect(Collectors.toList())
        ).stream().collect(Collectors.toMap(p -> p.getId().longValue(), p -> p));

        // 7. 转换为VO
        List<SubordinateVO> voList = pagedAgents.stream().map(agent -> {
            SubordinateVO vo = new SubordinateVO();
            vo.setUserId(agent.getUserId());
            vo.setBecomeTime(agent.getBecomeTime());

            User user = userMap.get(agent.getUserId());
            if (user != null) {
                vo.setNickname(user.getNickname());
                vo.setAvatar(user.getAvatarName());
            }

            AdminPackageCard pkg = packageMap.get(agent.getAgentPackageId());
            if (pkg != null) {
                vo.setAgentLevel(pkg.getAgentLevel());
                vo.setPackageName(pkg.getPackageName());
            }

            vo.setBindTime(agent.getBecomeTime());
            return vo;
        }).collect(Collectors.toList());

        return new PageResult<>(voList, total, (long) page, (long) pageSize);
    }
}
