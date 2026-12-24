package com.example.ht.membership.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderType;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.membership.dto.*;
import com.example.ht.membership.entity.AgentPackageCardConfig;
import com.example.ht.membership.entity.AgentPurchaseRecord;
import com.example.ht.membership.entity.UserAgent;
import com.example.ht.membership.mapper.AgentPackageCardConfigMapper;
import com.example.ht.membership.mapper.AgentPurchaseRecordMapper;
import com.example.ht.membership.mapper.UserAgentMapper;
import com.example.ht.membership.service.AgentPackageService;
import com.example.ht.membership.service.AgentPurchaseService;
import com.example.ht.membership.util.AgentPriceUtil;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.entity.AdminMemberAgentCard;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.mapper.AdminCardSecretMapper;
import com.example.ht.newdata.mapper.AdminMemberAgentCardMapper;
import com.example.ht.newdata.mapper.AdminPackageCardMapper;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.PlatformPaymentRequest;
import com.example.ht.payment.service.PlatformPaymentService;
import com.example.ht.push.service.PushNotificationService;

import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 代理商购买与批发服务实现类
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentPurchaseServiceImpl implements AgentPurchaseService {

    private final AgentPackageService agentPackageService;
    private final UserAgentMapper userAgentMapper;
    private final AgentPurchaseRecordMapper agentPurchaseRecordMapper;
    private final AgentPackageCardConfigMapper agentPackageCardConfigMapper;
    private final AdminPackageCardMapper adminPackageCardMapper;
    private final AdminPackageMapper adminPackageMapper;
    private final AdminCardSecretMapper adminCardSecretMapper;
    private final PlatformPaymentService platformPaymentService;
    private final OrderInfoMapper orderInfoMapper;
    private final PushNotificationService pushNotificationService;
    private final AdminMemberAgentCardMapper adminMemberAgentCardMapper;
    private final UserMapper userMapper;
    private final SystemConfigService systemConfigService;

    @Autowired(required = false)
    private SysDocService sysDocService;

    // ==================== 代理商功能状态 ====================

    /**
     * 检查代理商功能是否启用
     *
     * @return 是否启用
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean isAgentEnabled() {
        return agentPackageService.isAgentEnabled();
    }

    /**
     * 获取代理商功能状态信息
     *
     * @return 状态信息VO
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public AgentStatusVO getAgentStatus() {
        boolean enabled = isAgentEnabled();
        String message = enabled ? "代理商功能已开放" : "代理商功能暂未开放";
        return new AgentStatusVO(enabled, message);
    }

    // ==================== 代理商资格购买 ====================

    /**
     * 检查用户是否为代理商
     *
     * @param userId 用户ID
     * @return 是否为代理商
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean isAgent(Long userId) {
        if (userId == null) {
            return false;
        }
        UserAgent agent = userAgentMapper.selectByUserId(userId);
        if (agent == null || agent.getStatus() != UserAgent.STATUS_ENABLED) {
            return false;
        }
        // ★ 修正27：校验代理商资格是否过期（expire_time 为 null 表示永久有效）
        if (agent.getExpireTime() != null && agent.getExpireTime().isBefore(LocalDateTime.now())) {
            log.info("代理商用户 {} 资格已过期: {}", userId, agent.getExpireTime());
            return false;
        }
        return true;
    }


    /**
     * 获取代理商信息
     *
     * @param userId 用户ID
     * @return 代理商信息VO，如果不是代理商返回null
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public AgentInfoVO getAgentInfo(Long userId) {
        if (userId == null) {
            return null;
        }
        
        UserAgent agent = userAgentMapper.selectByUserId(userId);
        if (agent == null) {
            return null;
        }
        
        AgentInfoVO vo = new AgentInfoVO();
        vo.setId(agent.getId());
        vo.setUserId(agent.getUserId());
        vo.setAgentPackageId(agent.getAgentPackageId());
        vo.setStatus(agent.getStatus());
        vo.setBecomeTime(agent.getBecomeTime());
        
        // 查询代理商套餐信息
        AdminPackageCard packageCard = adminPackageCardMapper.selectById(agent.getAgentPackageId());
        if (packageCard != null) {
            vo.setAgentPackageName(packageCard.getPackageName());
            vo.setDiscountRate(packageCard.getDiscountRate());
        }
        vo.setAgentLevel(agent.getAgentLevel());
        vo.setExpireTime(agent.getExpireTime());

        // ★ 修正22：统计卡密数量改用 current_owner_id
        LambdaQueryWrapper<AdminCardSecret> cardQuery = new LambdaQueryWrapper<>();
        cardQuery.eq(AdminCardSecret::getCurrentOwnerId, userId);
        cardQuery.eq(AdminCardSecret::getDeleted, 0);
        List<AdminCardSecret> cards = adminCardSecretMapper.selectList(cardQuery);
        
        int totalCount = cards.size();
        int activatedCount = (int) cards.stream()
                .filter(c -> c.getIsActivated() != null && c.getIsActivated() == AdminCardSecret.ACTIVATED_YES)
                .count();
        
        vo.setTotalCardCount(totalCount);
        vo.setActivatedCardCount(activatedCount);
        vo.setAvailableCardCount(totalCount - activatedCount);
        
        return vo;
    }

    /**
     * 购买代理商资格
     * 创建购买记录并发起支付
     *
     * @param userId 用户ID
     * @param agentPackageId 代理商套餐ID
     * @return 支付响应
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-01-14 改用PlatformPaymentService进行平台收款
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO purchaseAgentQualification(Long userId, Long agentPackageId) {
        log.info("用户 {} 购买代理商资格，套餐ID: {}", userId, agentPackageId);
        
        // 1. 检查代理商功能是否启用
        if (!isAgentEnabled()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "代理商功能暂未开放");
        }
        
        // 2. 检查用户是否已是代理商
        if (isAgent(userId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "您已是代理商，无需重复购买");
        }
        
        // 3. 查询代理商套餐
        AdminPackageCard packageCard = adminPackageCardMapper.selectById(agentPackageId);
        if (packageCard == null || packageCard.getStatus() != AdminPackageCard.STATUS_ENABLED) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在或已禁用");
        }
        
        // 4. 统一以 activityPrice 为准（忽略活动时间）
        BigDecimal actualAmount = AgentPriceUtil.requireActivityPrice(packageCard, "代理商套餐购买");

        // 5. 创建购买记录
        String orderNo = generateOrderNo("AGENT");
        AgentPurchaseRecord record = new AgentPurchaseRecord();
        record.setOrderNo(orderNo);
        record.setUserId(userId);
        record.setPurchaseType(AgentPurchaseRecord.PURCHASE_TYPE_AGENT);
        record.setAgentPackageId(agentPackageId);
        record.setQuantity(1);
        record.setUnitPrice(actualAmount);
        record.setTotalAmount(actualAmount);
        record.setPayStatus(AgentPurchaseRecord.PAY_STATUS_PENDING);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());

        agentPurchaseRecordMapper.insert(record);
        log.info("创建代理商购买记录成功，订单号: {}", orderNo);

        // 6. 创建业务订单记录（PaymentSuccessDispatcher需要从order_info表查询订单）
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.AGENT.getCode());  // 3=代理商订单
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);  // 平台订单，无卖家
        orderInfo.setProductId(agentPackageId);  // 代理商套餐ID
        orderInfo.setProductName(packageCard.getPackageName());
        orderInfo.setProductImage(packageCard.getPackageImage());  // 代理商套餐图片
        orderInfo.setQuantity(1);
        orderInfo.setUnitPrice(actualAmount);
        orderInfo.setTotalAmount(actualAmount);
        orderInfo.setOrderStatus(0);  // 待付款
        orderInfo.setPayStatus(0);    // 未支付
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);
        log.info("创建代理商购买订单记录成功: orderNo={}, packageId={}, price={}",
                orderNo, agentPackageId, actualAmount);

        // 7. 发起平台支付
        PlatformPaymentRequest platformRequest = PlatformPaymentRequest.builder()
                .userId(userId)
                .bizOrderNo(orderNo)
                .amount(actualAmount)
                .orderType("AGENT_PURCHASE")
                .subject("代理商资格购买-" + packageCard.getPackageName())
                .build();
        
        return platformPaymentService.createPlatformPayment(platformRequest);
    }

    /**
     * 处理代理商资格购买成功
     * 创建代理商记录并生成卡密
     *
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleAgentPurchaseSuccess(String orderNo) {
        log.info("处理代理商资格购买成功，订单号: {}", orderNo);
        
        // 1. 查询购买记录
        AgentPurchaseRecord record = agentPurchaseRecordMapper.selectByOrderNo(orderNo);
        if (record == null) {
            log.warn("购买记录不存在，订单号: {}", orderNo);
            return;
        }
        
        // 2. 检查是否已处理
        if (record.getPayStatus() == AgentPurchaseRecord.PAY_STATUS_PAID) {
            log.info("订单已处理，跳过，订单号: {}", orderNo);
            return;
        }
        
        // 3. 更新购买记录状态
        record.setPayStatus(AgentPurchaseRecord.PAY_STATUS_PAID);
        record.setPayTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        agentPurchaseRecordMapper.updateById(record);
        
        // 4. 创建代理商记录
        UserAgent agent = new UserAgent();
        agent.setUserId(record.getUserId());
        agent.setAgentPackageId(record.getAgentPackageId());
        agent.setStatus(UserAgent.STATUS_ENABLED);
        agent.setBecomeTime(LocalDateTime.now());
        // 根据套餐时长计算到期时间
        AdminPackageCard packageCard = adminPackageCardMapper.selectById(record.getAgentPackageId());
        if (packageCard != null && packageCard.getDurationType() != null && packageCard.getDurationValue() != null) {
            agent.setExpireTime(calculateExpireTime(LocalDateTime.now(), packageCard.getDurationType(), packageCard.getDurationValue()));
            log.info("代理商到期时间: {}", agent.getExpireTime());
        }
        agent.setCreateTime(LocalDateTime.now());
        agent.setUpdateTime(LocalDateTime.now());
        userAgentMapper.insert(agent);
        log.info("创建代理商记录成功，用户ID: {}", record.getUserId());
        
        // 5. 根据套餐配置生成卡密
        generateCardsForAgent(record.getUserId(), record.getAgentPackageId(), orderNo);
        
        log.info("代理商资格购买处理完成，订单号: {}", orderNo);
    }


    // ==================== 代理商卡密激活 ====================

    /**
     * 验证代理商卡密
     *
     * @param cardAccount 卡号
     * @return 错误信息，null表示验证通过
     * @author BlackJack
     * @date 2026-02-15
     */
    @Override
    public String validateAgentCard(String cardAccount) {
        AdminCardSecret card = adminCardSecretMapper.findByCardAccountAndType(
                cardAccount, AdminCardSecret.CARD_TYPE_AGENT);
        if (card == null) {
            // 检查是否为会员卡密
            AdminCardSecret memberCard = adminCardSecretMapper.findByCardAccountAndType(
                    cardAccount, AdminCardSecret.CARD_TYPE_MEMBERSHIP);
            if (memberCard != null) {
                return "该卡密为会员卡密，不能用于激活代理商";
            }
            return "卡密不存在或卡号输入有误";
        }
        if (card.getIsActivated() == AdminCardSecret.ACTIVATED_YES) {
            return "该卡密已被使用";
        }
        if (card.getExpireTime() != null && card.getExpireTime().isBefore(LocalDateTime.now())) {
            return "该卡密已过期";
        }
        return null;
    }

    /**
     * 卡密激活代理商资格
     *
     * @param userId 用户ID
     * @param cardAccount 卡号
     * @param agentPackageId 用户选择的代理商套餐ID
     * @return 激活结果
     * @author BlackJack
     * @date 2026-02-15
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AgentCardActivateResultDTO activateAgentByCard(Long userId, String cardAccount, Long agentPackageId) {
        log.info("用户 {} 通过卡密激活代理商资格，卡号: {}, 选择套餐ID: {}", userId, cardAccount, agentPackageId);

        // 1. 验证卡密
        String error = validateAgentCard(cardAccount);
        if (error != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, error);
        }

        // 2. 检查代理商功能是否启用
        if (!isAgentEnabled()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "代理商功能暂未开放");
        }

        // 3. 查询卡密详情
        AdminCardSecret card = adminCardSecretMapper.findByCardAccountAndType(
                cardAccount, AdminCardSecret.CARD_TYPE_AGENT);

        // 4. 校验卡密是否与所选套餐匹配
        if (agentPackageId != null && card.getAgentPackageId() != null
                && !agentPackageId.equals(card.getAgentPackageId())) {
            AdminPackageCard selectedPkg = adminPackageCardMapper.selectById(agentPackageId);
            AdminPackageCard cardPkg = adminPackageCardMapper.selectById(card.getAgentPackageId());
            String selectedName = selectedPkg != null ? selectedPkg.getPackageName() : "所选套餐";
            String cardName = cardPkg != null ? cardPkg.getPackageName() : "其他套餐";
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该卡密适用于「" + cardName + "」，与您选择的「" + selectedName + "」不匹配");
        }

        // 5. 查询代理商套餐信息
        AdminPackageCard agentPackage = adminPackageCardMapper.selectById(card.getAgentPackageId());
        if (agentPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "关联的代理商套餐不存在");
        }

        // 6. 降级校验：先比等级，同级比价格
        LambdaQueryWrapper<UserAgent> agentWrapper = new LambdaQueryWrapper<>();
        agentWrapper.eq(UserAgent::getUserId, userId)
                    .eq(UserAgent::getStatus, UserAgent.STATUS_ENABLED);
        UserAgent existingAgent = userAgentMapper.selectOne(agentWrapper);
        if (existingAgent != null) {
            // 检查代理商资格是否未过期
            boolean notExpired = existingAgent.getExpireTime() == null
                || existingAgent.getExpireTime().isAfter(LocalDateTime.now());
            if (notExpired) {
                AdminPackageCard currentPkg = adminPackageCardMapper.selectById(existingAgent.getAgentPackageId());
                if (currentPkg != null) {
                    int currentLevel = currentPkg.getAgentLevel() != null ? currentPkg.getAgentLevel() : 99;
                    int targetLevel = agentPackage.getAgentLevel() != null ? agentPackage.getAgentLevel() : 99;
                    if (targetLevel > currentLevel) {
                        // 等级降级（数字大=等级低）
                        throw new BusinessException(ErrorCode.BAD_REQUEST,
                                "不能购买低于当前等级套餐，请于套餐过期后购买");
                    } else if (targetLevel == currentLevel) {
                        // 同级比价格
                        BigDecimal targetPrice = AgentPriceUtil.activityPriceOrZero(agentPackage);
                        BigDecimal currentPrice = AgentPriceUtil.activityPriceOrZero(currentPkg);
                        if (targetPrice.compareTo(currentPrice) < 0) {
                            throw new BusinessException(ErrorCode.BAD_REQUEST,
                                    "不能购买低于当前等级套餐，请于套餐过期后购买");
                        }
                    }
                    // targetLevel < currentLevel: 升级，允许
                }
            }
        }

        // 6. 标记卡密为已使用
        card.setIsActivated(AdminCardSecret.ACTIVATED_YES);
        card.setUserId(userId);
        card.setUsedTime(LocalDateTime.now());
        card.setUpdateTime(LocalDateTime.now());
        adminCardSecretMapper.updateById(card);

        // 7. 创建或更新 UserAgent 记录
        Integer newAgentLevel = agentPackage.getAgentLevel() != null ? agentPackage.getAgentLevel() : 1;
        Long cardOwnerId = card.getCurrentOwnerId();
        UserAgent agent;

        if (existingAgent == null) {
            // 首次成为代理商 — 创建记录
            agent = new UserAgent();
            agent.setUserId(userId);
            agent.setAgentPackageId(card.getAgentPackageId());
            agent.setAgentLevel(newAgentLevel);
            agent.setStatus(UserAgent.STATUS_ENABLED);
            agent.setBecomeTime(LocalDateTime.now());
            if (cardOwnerId != null && !cardOwnerId.equals(userId)) {
                agent.setParentAgentUserId(cardOwnerId);
            }
            if (agentPackage.getDurationType() != null && agentPackage.getDurationValue() != null) {
                agent.setExpireTime(calculateExpireTime(LocalDateTime.now(), agentPackage.getDurationType(), agentPackage.getDurationValue()));
            }
            agent.setCreateTime(LocalDateTime.now());
            agent.setUpdateTime(LocalDateTime.now());
            userAgentMapper.insert(agent);
            log.info("卡密激活：为用户 {} 创建 user_agent 记录，等级: {}", userId, newAgentLevel);
        } else {
            // 已有记录 — 更新套餐、等级、延长有效期
            agent = existingAgent;
            agent.setAgentPackageId(card.getAgentPackageId());
            agent.setAgentLevel(newAgentLevel);
            agent.setStatus(UserAgent.STATUS_ENABLED);
            if (agent.getParentAgentUserId() == null && cardOwnerId != null && !cardOwnerId.equals(userId)) {
                agent.setParentAgentUserId(cardOwnerId);
            }
            // 计算延长后的过期时间（从现有过期时间叠加）
            if (agentPackage.getDurationType() != null && agentPackage.getDurationValue() != null) {
                LocalDateTime baseTime = (agent.getExpireTime() != null && agent.getExpireTime().isAfter(LocalDateTime.now()))
                        ? agent.getExpireTime() : LocalDateTime.now();
                agent.setExpireTime(calculateExpireTime(baseTime, agentPackage.getDurationType(), agentPackage.getDurationValue()));
            }
            agent.setUpdateTime(LocalDateTime.now());
            userAgentMapper.updateById(agent);
            log.info("卡密激活：用户 {} 升级/续费为{}级代理商，到期时间: {}", userId, newAgentLevel, agent.getExpireTime());
        }

        // 同步更新 sys_user 标志位
        User userRecord = userMapper.selectById(userId);
        if (userRecord != null) {
            boolean needUpdate = false;
            if (userRecord.getIsAgent() == null || userRecord.getIsAgent() != 1) {
                userRecord.setIsAgent(1);
                userRecord.setAgentLevel(newAgentLevel);
                userRecord.setAgentUpgradeTime(LocalDateTime.now());
                needUpdate = true;
            } else if (newAgentLevel < (userRecord.getAgentLevel() != null ? userRecord.getAgentLevel() : 99)) {
                userRecord.setAgentLevel(newAgentLevel);
                userRecord.setAgentUpgradeTime(LocalDateTime.now());
                needUpdate = true;
            }
            if (needUpdate) {
                userMapper.updateById(userRecord);
            }
        }

        // 7.1 插入购买关联记录（admin_member_agent_card），与支付购买流程保持一致
        AdminMemberAgentCard adminMemberAgentCard = new AdminMemberAgentCard();
        adminMemberAgentCard.setMemberId(userId);
        adminMemberAgentCard.setAgentId(card.getAgentPackageId());
        adminMemberAgentCard.setCardCount(agentPackage.getCardCount() != null ? agentPackage.getCardCount() : 0);
        adminMemberAgentCard.setCreateTime(LocalDateTime.now());
        adminMemberAgentCard.setUpdateTime(LocalDateTime.now());
        adminMemberAgentCardMapper.insert(adminMemberAgentCard);
        log.info("卡密激活插入购买关联记录: userId={}, agentPackageId={}, cardCount={}",
                userId, card.getAgentPackageId(), adminMemberAgentCard.getCardCount());

        // 8. 根据代理商套餐配置生成会员卡密（复用现有方法）
        String orderNo = generateOrderNo("CARD_ACTIVATE");
        generateCardsForAgent(userId, card.getAgentPackageId(), orderNo);

        log.info("代理商卡密激活完成，用户ID: {}, 套餐: {}", userId, agentPackage.getPackageName());

        // 9. 发送权益开通通知（卡密激活无微信交易号，仅保存信箱）
        try {
            String expireTimeStr = agent.getExpireTime() != null
                    ? agent.getExpireTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    : "永久有效";
            pushNotificationService.sendBenefitNotification(
                    userId,
                    null,                              // 卡密激活无微信交易号
                    agentPackage.getPackageName(),      // 商品描述
                    agentPackage.getPackageName(),      // 权益名称
                    expireTimeStr,
                    "卡密激活");
        } catch (Exception e) {
            log.warn("发送代理商权益开通通知失败，不影响主流程: userId={}", userId, e);
        }

        // 10. 返回激活结果
        return new AgentCardActivateResultDTO(
                agentPackage.getPackageName(),
                agentPackage.getCardCount(),
                agentPackage.getDiscountRate()
        );
    }

    // ==================== 批发购买卡密 ====================

    /**
     * 计算批发价格
     *
     * @param userId 用户ID（代理商）
     * @param membershipPackageId 会员套餐ID
     * @param quantity 购买数量
     * @return 批发价格信息
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public WholesalePriceVO calculateWholesalePrice(Long userId, Long membershipPackageId, Integer quantity) {
        log.info("计算批发价格，用户ID: {}, 会员套餐ID: {}, 数量: {}", userId, membershipPackageId, quantity);
        
        // 1. 检查用户是否为代理商
        if (!isAgent(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅代理商可批发购买卡密");
        }
        
        // 2. 获取代理商信息
        UserAgent agent = userAgentMapper.selectByUserId(userId);
        AdminPackageCard agentPackage = adminPackageCardMapper.selectById(agent.getAgentPackageId());
        if (agentPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐信息不存在");
        }
        
        // 3. 获取会员套餐价格
        AdminPackage membershipPackage = adminPackageMapper.selectById(membershipPackageId);
        if (membershipPackage == null || membershipPackage.getStatus() != AdminPackage.STATUS_ENABLED) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "会员套餐不存在或已禁用");
        }
        
        // 4. 计算批发价格
        BigDecimal unitPrice = membershipPackage.getPrice();
        BigDecimal discountRate = agentPackage.getDiscountRate();
        if (discountRate == null) {
            discountRate = BigDecimal.ONE; // 默认无折扣
        }
        
        // 折后单价 = 原价 × 折扣率
        BigDecimal discountedUnitPrice = unitPrice.multiply(discountRate).setScale(2, RoundingMode.HALF_UP);
        // 总金额 = 折后单价 × 数量
        BigDecimal totalPrice = discountedUnitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        // 节省金额 = (原价 - 折后单价) × 数量
        BigDecimal savedAmount = unitPrice.subtract(discountedUnitPrice).multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        
        WholesalePriceVO vo = new WholesalePriceVO();
        vo.setUnitPrice(unitPrice);
        vo.setDiscountRate(discountRate);
        vo.setDiscountedUnitPrice(discountedUnitPrice);
        vo.setQuantity(quantity);
        vo.setTotalPrice(totalPrice);
        vo.setSavedAmount(savedAmount);
        
        return vo;
    }

    /**
     * 批发购买卡密
     *
     * @param userId 用户ID（代理商）
     * @param membershipPackageId 会员套餐ID
     * @param quantity 购买数量
     * @return 支付响应
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-01-14 改用PlatformPaymentService进行平台收款
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO wholesalePurchase(Long userId, Long membershipPackageId, Integer quantity) {
        log.info("代理商批发购买卡密，用户ID: {}, 会员套餐ID: {}, 数量: {}", userId, membershipPackageId, quantity);
        
        // 1. 检查代理商功能是否启用
        if (!isAgentEnabled()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "代理商功能暂未开放");
        }
        
        // 2. 计算批发价格（内部会校验代理商身份）
        WholesalePriceVO priceVO = calculateWholesalePrice(userId, membershipPackageId, quantity);
        
        // 3. 获取代理商信息
        UserAgent agent = userAgentMapper.selectByUserId(userId);
        
        // 4. 创建购买记录
        String orderNo = generateOrderNo("WHOLESALE");
        AgentPurchaseRecord record = new AgentPurchaseRecord();
        record.setOrderNo(orderNo);
        record.setUserId(userId);
        record.setPurchaseType(AgentPurchaseRecord.PURCHASE_TYPE_WHOLESALE);
        record.setAgentPackageId(agent.getAgentPackageId());
        record.setMembershipPackageId(membershipPackageId);
        record.setQuantity(quantity);
        record.setUnitPrice(priceVO.getDiscountedUnitPrice());
        record.setTotalAmount(priceVO.getTotalPrice());
        record.setDiscountRate(priceVO.getDiscountRate());
        record.setPayStatus(AgentPurchaseRecord.PAY_STATUS_PENDING);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        
        agentPurchaseRecordMapper.insert(record);
        log.info("创建批发购买记录成功，订单号: {}", orderNo);
        
        // 5. 获取会员套餐名称
        AdminPackage membershipPackage = adminPackageMapper.selectById(membershipPackageId);
        String packageName = membershipPackage != null ? membershipPackage.getPackageName() : "会员套餐";
        
        // 6. 创建业务订单记录（PaymentSuccessDispatcher需要从order_info表查询订单）
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.CARD_PURCHASE.getCode());  // 4=卡密购买订单
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);  // 平台订单，无卖家
        orderInfo.setProductId(membershipPackageId);  // 会员套餐ID
        orderInfo.setProductName(packageName);
        orderInfo.setProductImage(resolvePackageIconUrl(membershipPackage != null ? membershipPackage.getIconDocId() : null));  // 解析套餐图标URL
        orderInfo.setQuantity(quantity);
        orderInfo.setUnitPrice(priceVO.getDiscountedUnitPrice());
        orderInfo.setTotalAmount(priceVO.getTotalPrice());
        orderInfo.setOrderStatus(0);  // 待付款
        orderInfo.setPayStatus(0);    // 未支付
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);
        log.info("创建卡密批发购买订单记录成功: orderNo={}, packageId={}, quantity={}, price={}", 
                orderNo, membershipPackageId, quantity, priceVO.getTotalPrice());
        
        // 7. 发起平台支付
        PlatformPaymentRequest platformRequest = PlatformPaymentRequest.builder()
                .userId(userId)
                .bizOrderNo(orderNo)
                .amount(priceVO.getTotalPrice())
                .orderType("CARD_PURCHASE")
                .subject("卡密批发购买-" + packageName + " x" + quantity)
                .build();
        
        return platformPaymentService.createPlatformPayment(platformRequest);
    }

    /**
     * 处理批发购买成功
     * 生成卡密
     *
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleWholesalePurchaseSuccess(String orderNo) {
        log.info("处理批发购买成功，订单号: {}", orderNo);
        
        // 1. 查询购买记录
        AgentPurchaseRecord record = agentPurchaseRecordMapper.selectByOrderNo(orderNo);
        if (record == null) {
            log.warn("购买记录不存在，订单号: {}", orderNo);
            return;
        }
        
        // 2. 检查是否已处理
        if (record.getPayStatus() == AgentPurchaseRecord.PAY_STATUS_PAID) {
            log.info("订单已处理，跳过，订单号: {}", orderNo);
            return;
        }
        
        // 3. 更新购买记录状态
        record.setPayStatus(AgentPurchaseRecord.PAY_STATUS_PAID);
        record.setPayTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        agentPurchaseRecordMapper.updateById(record);
        
        // 4. 生成卡密
        generateCardsForWholesale(record.getUserId(), record.getMembershipPackageId(), record.getQuantity(), orderNo);
        
        log.info("批发购买处理完成，订单号: {}", orderNo);
    }


    // ==================== 代理商卡密查询 ====================

    /**
     * 获取代理商卡密列表（分页）
     *
     * @param userId 代理商用户ID
     * @param packageId 会员套餐ID（可选）
     * @param status 激活状态（可选）
     * @param page 页码
     * @param pageSize 每页数量
     * @return 卡密分页结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public PageResult<AgentCardVO> getAgentCards(Long userId, Long packageId, Integer status, Integer cardType, Integer transferStatus, Integer page, Integer pageSize) {
        log.info("获取代理商卡密列表，用户ID: {}, 套餐ID: {}, 状态: {}, 卡密类型: {}, 赠送状态: {}", userId, packageId, status, cardType, transferStatus);

        // 检查用户是否为代理商
        if (!isAgent(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅代理商可查看卡密列表");
        }

        // ★ 修正22：构建查询条件改用 current_owner_id
        LambdaQueryWrapper<AdminCardSecret> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminCardSecret::getCurrentOwnerId, userId);
        wrapper.eq(AdminCardSecret::getDeleted, 0);

        if (packageId != null) {
            wrapper.eq(AdminCardSecret::getPackageId, packageId);
        }
        if (status != null) {
            wrapper.eq(AdminCardSecret::getIsActivated, status);
        }
        if (cardType != null) {
            wrapper.eq(AdminCardSecret::getCardType, cardType);
        }
        if (transferStatus != null) {
            wrapper.eq(AdminCardSecret::getTransferStatus, transferStatus);
        }

        wrapper.orderByDesc(AdminCardSecret::getCreateTime);
        
        // 分页查询
        IPage<AdminCardSecret> pageResult = adminCardSecretMapper.selectPage(
                new Page<>(page, pageSize), wrapper);
        
        // 获取所有会员套餐名称
        Set<Long> packageIds = pageResult.getRecords().stream()
                .map(AdminCardSecret::getPackageId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        
        Map<Long, String> packageNameMap = new HashMap<>();
        if (!packageIds.isEmpty()) {
            List<AdminPackage> packages = adminPackageMapper.selectBatchIds(
                    packageIds.stream().map(Long::intValue).collect(Collectors.toList()));
            packageNameMap = packages.stream()
                    .collect(Collectors.toMap(p -> p.getId().longValue(), AdminPackage::getPackageName));
        }
        
        // 转换为VO
        Map<Long, String> finalPackageNameMap = packageNameMap;

        // 批量获取已激活卡密的激活人信息
        Set<Long> activatedUserIds = pageResult.getRecords().stream()
                .filter(card -> card.getIsActivated() != null && card.getIsActivated() == AdminCardSecret.ACTIVATED_YES)
                .map(AdminCardSecret::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, User> activatedUserMap = new HashMap<>();
        if (!activatedUserIds.isEmpty()) {
            List<User> users = userMapper.selectBatchIds(activatedUserIds);
            activatedUserMap = users.stream()
                    .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
        }

        Map<Long, User> finalActivatedUserMap = activatedUserMap;
        List<AgentCardVO> voList = pageResult.getRecords().stream()
                .map(card -> convertToAgentCardVO(card, finalPackageNameMap, finalActivatedUserMap))
                .collect(Collectors.toList());
        
        return new PageResult<>(voList, pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    /**
     * 获取代理商卡密统计（按套餐分类）
     *
     * @param userId 代理商用户ID
     * @return 卡密统计列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public List<CardSummaryVO> getCardSummary(Long userId) {
        log.info("获取代理商卡密统计，用户ID: {}", userId);
        
        // 检查用户是否为代理商
        if (!isAgent(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅代理商可查看卡密统计");
        }
        
        // ★ 修正22：查询所有卡密改用 current_owner_id
        LambdaQueryWrapper<AdminCardSecret> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminCardSecret::getCurrentOwnerId, userId);
        wrapper.eq(AdminCardSecret::getDeleted, 0);
        List<AdminCardSecret> cards = adminCardSecretMapper.selectList(wrapper);

        // 按套餐分组统计
        Map<Long, List<AdminCardSecret>> groupedCards = cards.stream()
                .filter(c -> c.getPackageId() != null)
                .collect(Collectors.groupingBy(AdminCardSecret::getPackageId));
        
        // 获取所有会员套餐名称
        Set<Long> packageIds = groupedCards.keySet();
        Map<Long, String> packageNameMap = new HashMap<>();
        if (!packageIds.isEmpty()) {
            List<AdminPackage> packages = adminPackageMapper.selectBatchIds(
                    packageIds.stream().map(Long::intValue).collect(Collectors.toList()));
            packageNameMap = packages.stream()
                    .collect(Collectors.toMap(p -> p.getId().longValue(), AdminPackage::getPackageName));
        }
        
        // 构建统计结果
        List<CardSummaryVO> summaryList = new ArrayList<>();
        for (Map.Entry<Long, List<AdminCardSecret>> entry : groupedCards.entrySet()) {
            Long pkgId = entry.getKey();
            List<AdminCardSecret> pkgCards = entry.getValue();
            
            CardSummaryVO summary = new CardSummaryVO();
            summary.setPackageId(pkgId);
            summary.setPackageName(packageNameMap.getOrDefault(pkgId, "未知套餐"));
            summary.setTotalCount(pkgCards.size());
            summary.setActivatedCount((int) pkgCards.stream()
                    .filter(c -> c.getIsActivated() != null && c.getIsActivated() == AdminCardSecret.ACTIVATED_YES)
                    .count());
            summary.setAvailableCount(summary.getTotalCount() - summary.getActivatedCount());
            
            summaryList.add(summary);
        }
        
        return summaryList;
    }

    /**
     * 获取单个卡密详情（用于复制分发）
     *
     * @param userId 代理商用户ID
     * @param cardId 卡密ID
     * @return 卡密详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public CardDetailVO getCardDetail(Long userId, Integer cardId) {
        log.info("获取卡密详情，用户ID: {}, 卡密ID: {}", userId, cardId);
        
        // 检查用户是否为代理商
        if (!isAgent(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅代理商可查看卡密详情");
        }
        
        // 查询卡密
        AdminCardSecret card = adminCardSecretMapper.selectById(cardId);
        if (card == null || card.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "卡密不存在");
        }
        
        // ★ 修正22：验证卡密所有权改用 current_owner_id
        if (!userId.equals(card.getCurrentOwnerId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权查看此卡密");
        }
        
        // 获取套餐名称
        String packageName = null;
        if (card.getPackageId() != null) {
            AdminPackage pkg = adminPackageMapper.selectById(card.getPackageId().intValue());
            if (pkg != null) {
                packageName = pkg.getPackageName();
            }
        }
        
        // 转换为VO
        CardDetailVO vo = new CardDetailVO();
        vo.setId(card.getId());
        vo.setCardAccount(card.getCardAccount());
        vo.setPackageId(card.getPackageId());
        vo.setPackageName(packageName);
        vo.setIsActivated(card.getIsActivated());
        vo.setExpireTime(card.getExpireTime());
        vo.setCreateTime(card.getCreateTime());
        
        return vo;
    }

    /**
     * 批量获取卡密（用于批量复制）
     *
     * @param userId 代理商用户ID
     * @param packageId 会员套餐ID
     * @param count 获取数量
     * @return 卡号列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public List<String> batchGetCardAccounts(Long userId, Long packageId, Integer count) {
        log.info("批量获取卡密，用户ID: {}, 套餐ID: {}, 数量: {}", userId, packageId, count);
        
        // 检查用户是否为代理商
        if (!isAgent(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅代理商可批量获取卡密");
        }
        
        // ★ 修正22：查询未激活的卡密改用 current_owner_id
        LambdaQueryWrapper<AdminCardSecret> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminCardSecret::getCurrentOwnerId, userId);
        wrapper.eq(AdminCardSecret::getPackageId, packageId);
        wrapper.eq(AdminCardSecret::getIsActivated, AdminCardSecret.ACTIVATED_NO);
        wrapper.eq(AdminCardSecret::getDeleted, 0);
        wrapper.orderByAsc(AdminCardSecret::getCreateTime);
        wrapper.last("LIMIT " + count);
        
        List<AdminCardSecret> cards = adminCardSecretMapper.selectList(wrapper);
        
        return cards.stream()
                .map(AdminCardSecret::getCardAccount)
                .collect(Collectors.toList());
    }


    // ==================== 私有方法 ====================

    /**
     * 根据代理商套餐配置生成卡密
     *
     * @param agentUserId 代理商用户ID
     * @param agentPackageId 代理商套餐ID
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    private void generateCardsForAgent(Long agentUserId, Long agentPackageId, String orderNo) {
        log.info("根据代理商套餐配置生成卡密，用户ID: {}, 套餐ID: {}", agentUserId, agentPackageId);

        // 查询套餐卡密配置
        List<AgentPackageCardConfig> configs = agentPackageCardConfigMapper.selectByAgentPackageId(agentPackageId);
        if (CollectionUtils.isEmpty(configs)) {
            log.warn("代理商套餐无卡密配置，套餐ID: {}", agentPackageId);
            return;
        }

        String batchNo = generateBatchNo();

        for (AgentPackageCardConfig config : configs) {
            int cardType = config.getCardType() != null ? config.getCardType() : 1;

            if (cardType == 1) {
                // 会员卡密（原有逻辑）
                generateCards(agentUserId, config.getMembershipPackageId(), config.getCardCount(), batchNo, orderNo);
            } else if (cardType == 2) {
                // ★ 代理商卡密（与 AgentPaymentSuccessHandler 保持一致）
                generateAgentTypeCards(agentUserId, config.getTargetAgentPackageId(), config.getCardCount(), batchNo);
            }
        }

        log.info("代理商卡密生成完成，用户ID: {}, 批次号: {}", agentUserId, batchNo);
    }

    /**
     * 生成代理商卡密（cardType=2）
     * 与 AgentPaymentSuccessHandler 中 cardType=2 分支逻辑一致
     *
     * @param agentUserId 代理商用户ID（持有人）
     * @param targetAgentPackageId 目标代理商套餐ID
     * @param count 数量
     * @param batchNo 批次号
     */
    private void generateAgentTypeCards(Long agentUserId, Long targetAgentPackageId, int count, String batchNo) {
        log.info("生成代理商卡密，用户: {}, 目标套餐: {}, 数量: {}", agentUserId, targetAgentPackageId, count);

        Set<String> existingAccounts = new HashSet<>();
        for (int i = 0; i < count; i++) {
            AdminCardSecret card = new AdminCardSecret();
            card.setCardType(AdminCardSecret.CARD_TYPE_AGENT);
            card.setAgentPackageId(targetAgentPackageId);
            card.setMemberId(agentUserId);
            card.setAgentId(agentUserId);
            card.setCurrentOwnerId(agentUserId);
            card.setCardAccount(generateUniqueAgentCardAccount(existingAccounts));
            card.setCardPassword(RandomUtil.randomNumbers(6));
            card.setBatchNo(batchNo);
            card.setIsActivated(AdminCardSecret.ACTIVATED_NO);
            card.setTransferStatus(0);
            card.setDeleted(0);
            card.setCreateTime(LocalDateTime.now());
            card.setUpdateTime(LocalDateTime.now());
            adminCardSecretMapper.insert(card);
        }

        log.info("代理商卡密生成完成，数量: {}", count);
    }

    /**
     * 生成唯一的代理商卡号（AGENT前缀）
     */
    private String generateUniqueAgentCardAccount(Set<String> existingAccounts) {
        String cardAccount;
        do {
            cardAccount = "wwy" + String.valueOf(System.currentTimeMillis()).substring(5)
                    + RandomUtil.randomNumbers(6);
        } while (existingAccounts.contains(cardAccount));
        existingAccounts.add(cardAccount);
        return cardAccount;
    }

    /**
     * 批发购买生成卡密
     *
     * @param agentUserId 代理商用户ID
     * @param membershipPackageId 会员套餐ID
     * @param quantity 数量
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    private void generateCardsForWholesale(Long agentUserId, Long membershipPackageId, Integer quantity, String orderNo) {
        log.info("批发购买生成卡密，用户ID: {}, 套餐ID: {}, 数量: {}", agentUserId, membershipPackageId, quantity);
        
        String batchNo = generateBatchNo();
        generateCards(agentUserId, membershipPackageId, quantity, batchNo, orderNo);
        
        log.info("批发卡密生成完成，用户ID: {}, 批次号: {}", agentUserId, batchNo);
    }

    /**
     * 生成卡密
     *
     * @param agentUserId 代理商用户ID
     * @param membershipPackageId 会员套餐ID
     * @param count 数量
     * @param batchNo 批次号
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    private void generateCards(Long agentUserId, Long membershipPackageId, Integer count, String batchNo, String orderNo) {
        log.info("生成卡密，代理商: {}, 套餐: {}, 数量: {}", agentUserId, membershipPackageId, count);
        
        Set<String> existingCardAccounts = new HashSet<>();
        List<AdminCardSecret> cards = new ArrayList<>();
        
        for (int i = 0; i < count; i++) {
            AdminCardSecret card = new AdminCardSecret();
            card.setAgentId(agentUserId);
            card.setPackageId(membershipPackageId);
            card.setMemberId(membershipPackageId); // 兼容旧字段
            card.setCurrentOwnerId(agentUserId); // ★ 修正22
            card.setCardType(AdminCardSecret.CARD_TYPE_MEMBERSHIP);
            card.setBatchNo(batchNo);
            card.setCardAccount(generateUniqueCardAccount(existingCardAccounts));
            card.setCardPassword(RandomUtil.randomNumbers(6));
            card.setIsActivated(AdminCardSecret.ACTIVATED_NO);
            card.setDeleted(0);
            card.setCreateTime(LocalDateTime.now());
            card.setUpdateTime(LocalDateTime.now());
            
            cards.add(card);
        }
        
        // 批量插入
        for (AdminCardSecret card : cards) {
            adminCardSecretMapper.insert(card);
        }
        
        log.info("卡密生成完成，数量: {}", cards.size());
    }

    /**
     * 生成唯一卡号
     *
     * @param existingAccounts 已存在的卡号集合
     * @return 唯一卡号
     * @author BlackJack
     * @date 2026-01-12
     */
    private String generateUniqueCardAccount(Set<String> existingAccounts) {
        String cardAccount;
        do {
            // 生成卡号：KM + 时间戳后8位 + 6位随机数
            cardAccount = "KM" + String.valueOf(System.currentTimeMillis()).substring(5) + RandomUtil.randomNumbers(6);
        } while (existingAccounts.contains(cardAccount));
        
        existingAccounts.add(cardAccount);
        return cardAccount;
    }

    /**
     * 生成订单号
     *
     * @param prefix 前缀
     * @return 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    private String generateOrderNo(String prefix) {
        return prefix + "_" + System.currentTimeMillis() + "_" + RandomUtil.randomNumbers(4);
    }

    /**
     * 生成批次号
     *
     * @return 批次号
     * @author BlackJack
     * @date 2026-01-12
     */
    private String generateBatchNo() {
        return "BATCH_" + System.currentTimeMillis() + "_" + RandomUtil.randomNumbers(4);
    }

    /**
     * 根据时长类型和数值计算到期时间
     *
     * @param startTime 开始时间
     * @param durationType 时长类型：1=天，2=月，3=年
     * @param durationValue 时长数值
     * @return 到期时间，无法计算时返回null（表示永久）
     */
    private LocalDateTime calculateExpireTime(LocalDateTime startTime, Integer durationType, Integer durationValue) {
        if (durationType == null || durationValue == null || durationValue <= 0) {
            return null;
        }
        switch (durationType) {
            case 1: return startTime.plusDays(durationValue);
            case 2: return startTime.plusMonths(durationValue);
            case 3: return startTime.plusYears(durationValue);
            default: return null;
        }
    }

    /**
     * 转换为代理商卡密VO
     *
     * @param card 卡密实体
     * @param packageNameMap 套餐名称映射
     * @return 卡密VO
     * @author BlackJack
     * @date 2026-01-12
     */
    private AgentCardVO convertToAgentCardVO(AdminCardSecret card, Map<Long, String> packageNameMap, Map<Long, User> activatedUserMap) {
        AgentCardVO vo = new AgentCardVO();
        vo.setId(card.getId());
        vo.setCardAccount(card.getCardAccount());
        vo.setPackageId(card.getPackageId());
        vo.setPackageName(packageNameMap.getOrDefault(card.getPackageId(), "未知套餐"));
        vo.setIsActivated(card.getIsActivated());
        vo.setActivatedText(card.getIsActivated() == AdminCardSecret.ACTIVATED_YES ? "已激活" : "未激活");
        vo.setUserId(card.getUserId());
        vo.setUsedTime(card.getUsedTime());
        vo.setExpireTime(card.getExpireTime());
        vo.setCreateTime(card.getCreateTime());
        // 设置卡密类型
        Integer ct = card.getCardType();
        vo.setCardType(ct);
        if (ct != null && ct == AdminCardSecret.CARD_TYPE_AGENT) {
            vo.setCardTypeText("代理商卡密");
        } else {
            vo.setCardTypeText("会员卡密");
        }
        // 设置激活人信息
        if (card.getIsActivated() != null && card.getIsActivated() == AdminCardSecret.ACTIVATED_YES
                && card.getUserId() != null && activatedUserMap != null) {
            User activatedUser = activatedUserMap.get(card.getUserId());
            if (activatedUser != null) {
                vo.setActivatedUserId(activatedUser.getId());
                vo.setActivatedNickname(activatedUser.getNickname());
                vo.setActivatedAvatar(resolveActivatedAvatarUrl(activatedUser));
            }
        }
        return vo;
    }

    private String resolveActivatedAvatarUrl(User activatedUser) {
        if (activatedUser == null) return null;
        String avatarUrl = activatedUser.getAvatarUrl();
        if (StringUtils.hasText(avatarUrl)) {
            return normalizeAvatarUrl(avatarUrl);
        }
        String avatarName = activatedUser.getAvatarName();
        if (!StringUtils.hasText(avatarName)) return null;
        return normalizeAvatarUrl(avatarName);
    }

    private String normalizeAvatarUrl(String value) {
        if (!StringUtils.hasText(value)) return null;
        String v = value.trim();
        if (v.startsWith("http://") || v.startsWith("https://")) return v;

        String baseDomain = systemConfigService != null ? systemConfigService.getBaseDomain() : "";
        String fileBaseUrl = systemConfigService != null ? systemConfigService.getFileBaseUrl() : "";

        String clean = v.replaceFirst("^/uploads/", "");
        if (clean.startsWith("/api/files/") || clean.startsWith("/files/") || clean.startsWith("/file/")) {
            if (StringUtils.hasText(baseDomain)) {
                return baseDomain + clean;
            }
            return clean;
        }
        if (StringUtils.hasText(fileBaseUrl)) {
            return fileBaseUrl.endsWith("/") ? fileBaseUrl + clean : fileBaseUrl + "/" + clean;
        }
        return clean;
    }

    /**
     * 解析套餐图标URL
     * 通过iconDocId从SysDoc中获取图片访问地址
     */
    private String resolvePackageIconUrl(Long iconDocId) {
        if (iconDocId == null || sysDocService == null) {
            return null;
        }
        try {
            SysDoc doc = sysDocService.getById(iconDocId);
            if (doc != null) {
                return sysDocService.resolveAccessUrl(doc);
            }
        } catch (Exception e) {
            log.warn("解析套餐图标URL失败, iconDocId={}: {}", iconDocId, e.getMessage());
        }
        return null;
    }
}
