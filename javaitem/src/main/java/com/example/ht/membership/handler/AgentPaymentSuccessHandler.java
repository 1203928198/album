package com.example.ht.membership.handler;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.membership.entity.AgentPackageCardConfig;
import com.example.ht.membership.entity.UserAgent;
import com.example.ht.membership.mapper.AgentPackageCardConfigMapper;
import com.example.ht.membership.mapper.UserAgentMapper;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.entity.AdminMemberAgentCard;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.service.AdminCardSecretService;
import com.example.ht.newdata.service.AdminMemberAgentCardService;
import com.example.ht.newdata.service.AdminPackageCardService;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.service.PayService;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 代理商订单支付成功处理器
 * 处理代理商套餐购买成功后的业务逻辑：
 * 1. 从 agent_package_card_config 查询套餐包含的卡密配置
 * 2. 按配置生成会员卡密和代理商卡密（模块2）
 * 3. 插入 admin_member_agent_card 购买关联记录
 * 4. 自动升级用户为代理商（含等级、user_agent表写入）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentPaymentSuccessHandler implements PaymentSuccessHandler {

    private final UserService userService;
    private final AdminPackageCardService packageCardService;
    private final AdminMemberAgentCardService memberAgentCardService;
    private final AdminCardSecretService cardSecretService;
    private final PushNotificationService pushNotificationService;
    private final AgentPackageCardConfigMapper agentPackageCardConfigMapper;
    private final UserAgentMapper userAgentMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final ObjectProvider<PayService> payServiceProvider;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.AGENT;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        User user = userService.getById(orderInfo.getUserId());
        Long packageCardId = orderInfo.getProductId();
        Integer quantity = orderInfo.getQuantity() != null ? orderInfo.getQuantity() : 1;

        log.info("处理代理商套餐购买成功回调，用户ID: {}, 套餐ID: {}, 购买数量: {}",
            user.getId(), packageCardId, quantity);

        // 查询代理商套餐
        AdminPackageCard packageCard = packageCardService.getById(packageCardId);
        if (packageCard == null) {
            log.error("代理商套餐不存在，ID: {}", packageCardId);
            throw new RuntimeException("代理商套餐不存在！");
        }

        // 从 agent_package_card_config 查询套餐包含的卡密配置
        List<AgentPackageCardConfig> configs = agentPackageCardConfigMapper.selectByAgentPackageId(packageCardId);

        if (configs != null && !configs.isEmpty()) {
            List<AdminCardSecret> cardSecretList = new ArrayList<>();
            int totalCardCount = 0;
            Set<String> existingAccounts = new HashSet<>();

            for (AgentPackageCardConfig config : configs) {
                int cardCount = config.getCardCount() * quantity;
                totalCardCount += cardCount;

                Integer cardType = config.getCardType();
                if (cardType == null || cardType == 1) {
                    // 会员卡密（原有逻辑）
                    log.info("为会员套餐 {} 生成 {} 张会员卡密", config.getMembershipPackageId(), cardCount);
                    for (int i = 0; i < cardCount; i++) {
                        AdminCardSecret cardSecret = new AdminCardSecret();
                        cardSecret.setMemberId(user.getId());
                        cardSecret.setAgentId(packageCardId);
                        cardSecret.setPackageId(config.getMembershipPackageId());
                        cardSecret.setUserId(user.getId());
                        cardSecret.setCurrentOwnerId(user.getId());
                        cardSecret.setCardType(AdminCardSecret.CARD_TYPE_MEMBERSHIP);
                        cardSecret.setCardAccount(generateUniqueCardAccount(existingAccounts, 1));
                        cardSecret.setCardPassword(RandomUtil.randomNumbers(6));
                        cardSecret.setIsActivated(0);
                        cardSecret.setDeleted(0);
                        cardSecret.setCreateTime(LocalDateTime.now());
                        cardSecret.setUpdateTime(LocalDateTime.now());
                        cardSecretList.add(cardSecret);
                    }
                } else if (cardType == 2) {
                    // 代理商卡密（模块2新增）
                    log.info("为代理商套餐 {} 生成 {} 张代理商卡密", config.getTargetAgentPackageId(), cardCount);
                    for (int i = 0; i < cardCount; i++) {
                        AdminCardSecret cardSecret = new AdminCardSecret();
                        cardSecret.setCardType(AdminCardSecret.CARD_TYPE_AGENT);
                        cardSecret.setAgentPackageId(config.getTargetAgentPackageId());
                        cardSecret.setMemberId(user.getId());
                        cardSecret.setAgentId(user.getId());
                        cardSecret.setUserId(user.getId());
                        cardSecret.setCurrentOwnerId(user.getId());
                        cardSecret.setCardAccount(generateUniqueCardAccount(existingAccounts, 2));
                        cardSecret.setCardPassword(RandomUtil.randomNumbers(6));
                        cardSecret.setIsActivated(0);
                        cardSecret.setDeleted(0);
                        cardSecret.setCreateTime(LocalDateTime.now());
                        cardSecret.setUpdateTime(LocalDateTime.now());
                        cardSecretList.add(cardSecret);
                    }
                }
            }

            log.info("共生成 {} 张卡密", cardSecretList.size());

            if (!cardSecretList.isEmpty()) {
                boolean saveSuccess = cardSecretService.saveBatch(cardSecretList);
                if (!saveSuccess) {
                    log.error("批量保存卡密失败");
                    throw new RuntimeException("保存卡密数据失败！");
                }
                log.info("代理商套餐购买成功，已为用户 {} 生成 {} 张卡密", user.getId(), cardSecretList.size());
            }

            // 插入或更新购买关联记录（admin_member_agent_card）
            AdminMemberAgentCard existing = memberAgentCardService.lambdaQuery()
                    .eq(AdminMemberAgentCard::getMemberId, user.getId())
                    .eq(AdminMemberAgentCard::getAgentId, packageCardId)
                    .one();
            if (existing != null) {
                // 重复购买：累加卡密数量
                existing.setCardCount(existing.getCardCount() + totalCardCount);
                existing.setUpdateTime(LocalDateTime.now());
                memberAgentCardService.updateById(existing);
                log.info("更新购买关联记录: userId={}, agentPackageId={}, newCardCount={}",
                    user.getId(), packageCardId, existing.getCardCount());
            } else {
                // 首次购买：插入新记录
                AdminMemberAgentCard adminMemberAgentCard = new AdminMemberAgentCard();
                adminMemberAgentCard.setMemberId(user.getId());
                adminMemberAgentCard.setAgentId(packageCardId);
                adminMemberAgentCard.setCardCount(totalCardCount);
                adminMemberAgentCard.setCreateTime(LocalDateTime.now());
                adminMemberAgentCard.setUpdateTime(LocalDateTime.now());
                memberAgentCardService.save(adminMemberAgentCard);
                log.info("插入购买关联记录: userId={}, agentPackageId={}, cardCount={}",
                    user.getId(), packageCardId, totalCardCount);
            }

        } else {
            log.warn("代理商套餐未配置卡密，ID: {}", packageCardId);
        }

        // ★ 修正19+6：写 user_agent 表 + 等级升级逻辑
        Integer newAgentLevel = packageCard.getAgentLevel() != null ? packageCard.getAgentLevel() : 1;
        Integer currentLevelInt = user.getAgentLevel() != null ? user.getAgentLevel() : 0;

        UserAgent existingAgent = userAgentMapper.selectOne(
            new LambdaQueryWrapper<UserAgent>().eq(UserAgent::getUserId, user.getId())
        );

        if (existingAgent == null) {
            // 首次成为代理商 — 创建 user_agent 记录
            LocalDateTime expireTime = calculateExpireTime(packageCard, null);
            UserAgent agent = new UserAgent();
            agent.setUserId(user.getId());
            agent.setAgentPackageId(packageCardId);
            agent.setAgentLevel(newAgentLevel);
            agent.setStatus(UserAgent.STATUS_ENABLED);
            agent.setBecomeTime(LocalDateTime.now());
            agent.setExpireTime(expireTime);
            userAgentMapper.insert(agent);
            log.info("为用户 {} 创建 user_agent 记录，等级: {}", user.getId(), newAgentLevel);
        } else {
            // 已有记录 — 重复购买时延长有效期
            if (existingAgent.getStatus() != UserAgent.STATUS_ENABLED) {
                existingAgent.setStatus(UserAgent.STATUS_ENABLED);
            }
            // 计算延长后的过期时间（从现有过期时间开始叠加）
            LocalDateTime expireTime = calculateExpireTime(packageCard, existingAgent.getExpireTime());
            existingAgent.setExpireTime(expireTime);

            if (newAgentLevel < (existingAgent.getAgentLevel() != null ? existingAgent.getAgentLevel() : 99)) {
                // 升级（数字越小等级越高）
                existingAgent.setAgentPackageId(packageCardId);
                existingAgent.setAgentLevel(newAgentLevel);
                log.info("用户 {} 升级为{}级代理商，有效期延长至: {}", user.getId(), newAgentLevel, expireTime);
            } else {
                // 同级重复购买：更新 agentPackageId 指向最新套餐，有效期已在上面延长
                existingAgent.setAgentPackageId(packageCardId);
                log.info("用户 {} 重复购买{}级套餐，有效期延长至: {}",
                    user.getId(), newAgentLevel, expireTime);
            }
            userAgentMapper.updateById(existingAgent);
        }

        // 同步更新 sys_user 标志位
        if (user.getIsAgent() == null || user.getIsAgent() != 1) {
            user.setIsAgent(1);
            user.setAgentLevel(newAgentLevel);
            user.setAgentUpgradeTime(LocalDateTime.now());
            userService.updateById(user);
            log.info("用户 {} 自动升级为代理商", user.getId());
        } else if (newAgentLevel < currentLevelInt) {
            user.setAgentLevel(newAgentLevel);
            user.setAgentUpgradeTime(LocalDateTime.now());
            userService.updateById(user);
            log.info("用户 {} sys_user 等级从{}升级为{}", user.getId(), currentLevelInt, newAgentLevel);
        }

        // 发送权益开通通知
        try {
            String benefitName = packageCard.getPackageName() != null
                    ? packageCard.getPackageName() : "代理商资格";
            pushNotificationService.sendBenefitNotification(
                    orderInfo.getUserId(),
                    paymentOrder.getChannelTradeNo(),
                    benefitName,
                    benefitName,
                    "",
                    "微信支付");
        } catch (Exception e) {
            log.warn("发送代理商开通通知失败，不影响主流程", e);
        }

        // 计算佣金
        log.info("计算代理商订单佣金, orderNo: {}", orderInfo.getOrderNo());
        PayService payService = payServiceProvider.getObject();
        payService.calculateCommission(orderInfo);

        // 代理商套餐为虚拟商品，支付完成后直接标记订单为已完成，跳过发货流程
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(orderInfo);
        log.info("代理商订单 {} 已标记为已完成（虚拟商品无需发货）", orderInfo.getOrderNo());

        log.info("代理商订单支付成功处理完成，用户ID: {}", orderInfo.getUserId());
    }

    /**
     * 根据套餐时长计算过期时间（支持续期叠加）
     * - 首次购买（existingExpireTime 为 null）：从当前时间开始计算
     * - 重复购买：如果现有过期时间在未来，则从现有过期时间开始叠加；否则从当前时间开始
     *
     * @param packageCard 代理商套餐
     * @param existingExpireTime 现有过期时间（null 表示首次购买）
     * @return 新的过期时间
     */
    private LocalDateTime calculateExpireTime(AdminPackageCard packageCard, LocalDateTime existingExpireTime) {
        if (packageCard.getDurationValue() == null || packageCard.getDurationType() == null) {
            return null; // 永久有效
        }
        // 确定起算时间：如果现有过期时间在未来，则从其开始叠加；否则从当前时间开始
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime baseTime;
        if (existingExpireTime != null && existingExpireTime.isAfter(now)) {
            baseTime = existingExpireTime;
        } else {
            baseTime = now;
        }
        switch (packageCard.getDurationType()) {
            case 1: return baseTime.plusDays(packageCard.getDurationValue());
            case 2: return baseTime.plusMonths(packageCard.getDurationValue());
            case 3: return baseTime.plusYears(packageCard.getDurationValue());
            default: return null;
        }
    }

    private String generateUniqueCardAccount(Set<String> existingAccounts, int cardType) {
        String prefix = (cardType == 2) ? "wwy" : "KM";
        String cardAccount;
        do {
            String timestamp = DateUtil.format(DateUtil.date(), "yyyyMMddHHmmssSSS");
            String random = StrUtil.fillBefore(StrUtil.toString(RandomUtil.randomInt(10000)), '0', 4);
            cardAccount = prefix + timestamp + random;
        } while (existingAccounts.contains(cardAccount));
        existingAccounts.add(cardAccount);
        return cardAccount;
    }
}
