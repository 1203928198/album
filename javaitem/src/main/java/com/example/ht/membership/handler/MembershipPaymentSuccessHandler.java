package com.example.ht.membership.handler;

import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.membership.dto.LevelCheckResult;
import com.example.ht.membership.service.MembershipLevelValidator;
import com.example.ht.membership.service.MembershipService;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.service.PayService;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 会员订单支付成功处理器
 * 处理会员套餐购买成功后的业务逻辑
 *
 * @author BlackJack
 * @date 2026-01-13
 * @update BlackJack 2026-01-15 改为调用MembershipService.activateMembershipAfterPayment方法
 * @update BlackJack 2026-01-15 增加支付回调时的等级二次校验，防止并发升级导致状态不一致
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MembershipPaymentSuccessHandler implements PaymentSuccessHandler {

    private final MembershipService membershipService;
    private final MembershipLevelValidator membershipLevelValidator;
    private final PayService payService;
    private final PushNotificationService pushNotificationService;
    private final AdminPackageMapper adminPackageMapper;
    private final UserMapper userMapper;
    private final OrderInfoMapper orderInfoMapper;

    /**
     * 获取支持的订单类型
     *
     * @return OrderType.MEMBERSHIP
     * @author BlackJack
     * @date 2026-01-13
     */
    @Override
    public OrderType supportedOrderType() {
        return OrderType.MEMBERSHIP;
    }

    /**
     * 处理会员订单支付成功回调
     * 调用MembershipService.activateMembershipAfterPayment完成会员开通
     * 包含：更新用户VIP状态、时长叠加、创建user_membership记录
     * 
     * 注意：在激活前会进行等级二次校验，防止并发升级导致状态不一致
     * 如果校验失败（用户在支付期间已升级到更高等级），则跳过激活但仍返回成功
     *
     * @param orderInfo 业务订单信息
     * @param paymentOrder 支付订单信息
     * @author BlackJack
     * @date 2026-01-13
     * @update BlackJack 2026-01-15 改为调用MembershipService方法，确保创建user_membership记录
     * @update BlackJack 2026-01-15 增加等级二次校验，防止并发升级导致降级
     * @update BlackJack 2026-01-15 增加详细日志便于调试
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        log.info("【会员支付处理器】开始处理会员订单支付成功回调，用户ID: {}, 套餐ID: {}, 订单号: {}", 
            orderInfo.getUserId(), orderInfo.getProductId(), orderInfo.getOrderNo());
        
        // 等级二次校验：防止用户在支付期间已升级到更高等级
        log.info("【会员支付处理器】执行等级二次校验");
        LevelCheckResult levelCheck = membershipLevelValidator.checkPurchaseLevel(
            orderInfo.getUserId(), 
            orderInfo.getProductId()
        );
        
        if (!levelCheck.isAllowed()) {
            // 校验失败（可能是并发升级导致），记录警告日志并跳过激活
            // 仍然返回成功给支付网关，防止重试循环
            log.warn("【会员支付处理器】支付回调等级校验失败，跳过会员激活。用户ID: {}, 套餐ID: {}, 订单号: {}, " +
                    "当前等级: {}, 目标等级: {}, 原因: {}",
                orderInfo.getUserId(),
                orderInfo.getProductId(),
                orderInfo.getOrderNo(),
                levelCheck.getCurrentLevel(),
                levelCheck.getTargetLevel(),
                levelCheck.getMessage());

            // 虽然跳过激活，但订单仍需标记为已完成（钱已付，不能卡在待发货）
            orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
            orderInfo.setUpdateTime(LocalDateTime.now());
            orderInfoMapper.updateById(orderInfo);
            log.info("【会员支付处理器】等级校验失败但订单 {} 仍标记为已完成（用户已支付）", orderInfo.getOrderNo());

            // 不抛出异常，让支付回调正常完成
            // 用户已支付的金额需要通过其他方式处理（如退款或客服介入）
            return;
        }
        
        log.info("【会员支付处理器】支付回调等级校验通过，购买类型: {}, 当前等级: {}, 目标等级: {}", 
            levelCheck.getPurchaseType(), 
            levelCheck.getCurrentLevel(), 
            levelCheck.getTargetLevel());
        
        // 调用MembershipService完成会员开通（包含时长叠加、创建user_membership记录）
        log.info("【会员支付处理器】调用MembershipService.activateMembershipAfterPayment");
        membershipService.activateMembershipAfterPayment(
            orderInfo.getUserId(), 
            orderInfo.getProductId(), 
            orderInfo.getOrderNo()
        );
        
        // 计算佣金
        log.info("【会员支付处理器】计算佣金");
        payService.calculateCommission(orderInfo);

        // 发送权益开通通知（含虚拟发货）
        try {
            User user = userMapper.selectById(orderInfo.getUserId());
            AdminPackage pkg = adminPackageMapper.selectById(orderInfo.getProductId().intValue());
            if (user != null && pkg != null && user.getVipExpireTime() != null) {
                String expireTime = user.getVipExpireTime()
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                pushNotificationService.sendBenefitNotification(
                        orderInfo.getUserId(),
                        paymentOrder.getChannelTradeNo(),  // 微信支付交易号
                        pkg.getPackageName(),              // 商品描述
                        pkg.getPackageName(),              // 权益名称
                        expireTime,
                        "微信支付");
            }
        } catch (Exception e) {
            log.warn("【会员支付处理器】发送权益开通通知失败，不影响主流程", e);
        }

        // 会员套餐为虚拟商品，支付完成后直接标记订单为已完成，跳过发货流程
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfoMapper.updateById(orderInfo);
        log.info("【会员支付处理器】会员订单 {} 已标记为已完成（虚拟商品无需发货）", orderInfo.getOrderNo());

        log.info("【会员支付处理器】会员订单支付成功处理完成，用户ID: {}", orderInfo.getUserId());
    }
}
