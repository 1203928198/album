package com.example.ht.membership.handler;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.service.AdminCardSecretService;
import com.example.ht.newdata.service.AdminPackageService;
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
 * 会员卡密购买订单支付成功处理器
 * 只处理会员卡密购买（OrderType=4, productId 指向 admin_package 表）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CardPurchasePaymentSuccessHandler implements PaymentSuccessHandler {

    private final UserService userService;
    private final AdminPackageService packageService;
    private final AdminCardSecretService cardSecretService;
    private final PushNotificationService pushNotificationService;
    private final OrderInfoMapper orderInfoMapper;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.CARD_PURCHASE;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        User user = userService.getById(orderInfo.getUserId());
        Long packageId = orderInfo.getProductId();
        Integer quantity = orderInfo.getQuantity() != null ? orderInfo.getQuantity() : 1;

        log.info("处理会员卡密购买成功回调，用户ID: {}, 套餐ID: {}, 购买数量: {}",
            user.getId(), packageId, quantity);

        AdminPackage adminPackage = packageService.getById(packageId);
        if (adminPackage == null) {
            log.error("会员套餐不存在，ID: {}", packageId);
            throw new RuntimeException("会员套餐不存在！");
        }

        // 生成卡密
        List<AdminCardSecret> cardSecretList = new ArrayList<>();
        for (int i = 0; i < quantity; i++) {
            AdminCardSecret cardSecret = new AdminCardSecret();
            cardSecret.setMemberId(user.getId());       // 修复：原代码错误地设为 packageId
            cardSecret.setAgentId(0L);
            cardSecret.setPackageId(packageId);
            cardSecret.setUserId(user.getId());
            cardSecret.setCurrentOwnerId(user.getId());
            cardSecret.setCardAccount(generateUniqueCardAccount(user.getId(), packageId));
            cardSecret.setCardPassword(RandomUtil.randomNumbers(6));
            cardSecret.setIsActivated(0);
            cardSecret.setDeleted(0);
            cardSecret.setCreateTime(LocalDateTime.now());
            cardSecret.setUpdateTime(LocalDateTime.now());

            cardSecretList.add(cardSecret);
        }

        log.info("共生成 {} 张会员卡密", cardSecretList.size());

        // 批量保存卡密
        if (!cardSecretList.isEmpty()) {
            boolean saveSuccess = cardSecretService.saveBatch(cardSecretList);
            if (!saveSuccess) {
                log.error("批量保存会员卡密失败");
                throw new RuntimeException("保存卡密数据失败！");
            }
            log.info("会员卡密购买成功，已为用户 {} 生成 {} 张卡密", user.getId(), cardSecretList.size());
        }

        log.info("卡密购买订单支付成功处理完成，用户ID: {}", orderInfo.getUserId());

        // 虚拟发货上报微信
        try {
            String itemDesc = adminPackage != null ? adminPackage.getPackageName() : "会员卡密";
            pushNotificationService.sendBenefitNotification(
                    orderInfo.getUserId(),
                    paymentOrder.getChannelTradeNo(),
                    itemDesc,
                    itemDesc + " x" + quantity,
                    "",
                    "微信支付");
        } catch (Exception e) {
            log.warn("卡密购买虚拟发货通知失败，不影响主流程", e);
        }

        // 虚拟商品，标记订单为已完成
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(orderInfo);
        log.info("卡密购买订单 {} 已标记为已完成", orderInfo.getOrderNo());
    }

    private String generateUniqueCardAccount(Long userId, Long memberId) {
        String timestamp = DateUtil.format(DateUtil.date(), "yyyyMMddHHmmssSSS");
        String random = StrUtil.fillBefore(StrUtil.toString(RandomUtil.randomInt(10000)), '0', 4);
        return "KM" + timestamp + random;
    }
}
