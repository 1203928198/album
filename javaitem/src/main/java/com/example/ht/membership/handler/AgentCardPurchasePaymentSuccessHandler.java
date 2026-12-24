package com.example.ht.membership.handler;

import cn.hutool.core.util.RandomUtil;
import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.service.AdminCardSecretService;
import com.example.ht.newdata.service.AdminPackageCardService;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 代理商卡密购买订单支付成功处理器
 * 只处理代理商卡密购买（OrderType=5, productId 指向 admin_package_card 表）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentCardPurchasePaymentSuccessHandler implements PaymentSuccessHandler {

    private final UserService userService;
    private final AdminPackageCardService packageCardService;
    private final AdminCardSecretService cardSecretService;
    private final PushNotificationService pushNotificationService;
    private final OrderInfoMapper orderInfoMapper;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.AGENT_CARD_PURCHASE;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        User user = userService.getById(orderInfo.getUserId());
        Long agentPackageId = orderInfo.getProductId();
        Integer quantity = orderInfo.getQuantity() != null ? orderInfo.getQuantity() : 1;

        log.info("处理代理商卡密购买成功回调，用户ID: {}, 代理商套餐ID: {}, 购买数量: {}",
            user.getId(), agentPackageId, quantity);

        AdminPackageCard agentPackage = packageCardService.getById(agentPackageId);
        if (agentPackage == null) {
            log.error("代理商套餐不存在，ID: {}", agentPackageId);
            throw new RuntimeException("代理商套餐不存在！");
        }

        // 生成代理商卡密（cardType=2）
        List<AdminCardSecret> cardSecretList = new ArrayList<>();
        for (int i = 0; i < quantity; i++) {
            AdminCardSecret cardSecret = new AdminCardSecret();
            cardSecret.setAgentId(user.getId());
            cardSecret.setMemberId(user.getId());
            cardSecret.setCardType(AdminCardSecret.CARD_TYPE_AGENT);  // cardType=2
            cardSecret.setAgentPackageId(agentPackageId);
            cardSecret.setUserId(user.getId());
            cardSecret.setCurrentOwnerId(user.getId());
            cardSecret.setCardAccount(generateAgentCardAccount());
            cardSecret.setCardPassword(RandomUtil.randomNumbers(6));
            cardSecret.setIsActivated(AdminCardSecret.ACTIVATED_NO);
            cardSecret.setDeleted(0);
            cardSecret.setCreateTime(LocalDateTime.now());
            cardSecret.setUpdateTime(LocalDateTime.now());
            cardSecretList.add(cardSecret);
        }

        log.info("共生成 {} 张代理商卡密", cardSecretList.size());

        if (!cardSecretList.isEmpty()) {
            boolean saveSuccess = cardSecretService.saveBatch(cardSecretList);
            if (!saveSuccess) {
                log.error("批量保存代理商卡密失败");
                throw new RuntimeException("保存卡密数据失败！");
            }
            log.info("代理商卡密购买成功，已为用户 {} 生成 {} 张卡密", user.getId(), cardSecretList.size());
        }

        log.info("代理商卡密购买订单支付成功处理完成，用户ID: {}", orderInfo.getUserId());

        // 虚拟发货上报微信
        try {
            String itemDesc = agentPackage != null ? agentPackage.getPackageName() : "代理商卡密";
            pushNotificationService.sendBenefitNotification(
                    orderInfo.getUserId(),
                    paymentOrder.getChannelTradeNo(),
                    itemDesc,
                    itemDesc + " x" + quantity,
                    "",
                    "微信支付");
        } catch (Exception e) {
            log.warn("代理商卡密购买虚拟发货通知失败，不影响主流程", e);
        }

        // 虚拟商品，标记订单为已完成
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(orderInfo);
        log.info("代理商卡密购买订单 {} 已标记为已完成", orderInfo.getOrderNo());
    }

    /**
     * 生成代理商卡密卡号（AGENT前缀）
     */
    private String generateAgentCardAccount() {
        return "wwy" + String.valueOf(System.currentTimeMillis()).substring(5) + RandomUtil.randomNumbers(6);
    }
}
