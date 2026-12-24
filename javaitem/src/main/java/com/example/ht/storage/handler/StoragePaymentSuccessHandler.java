package com.example.ht.storage.handler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.storage.entity.StoragePackage;
import com.example.ht.storage.entity.UserStoragePurchase;
import com.example.ht.storage.mapper.StoragePackageMapper;
import com.example.ht.storage.mapper.UserStoragePurchaseMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 存储套餐支付成功处理器
 * 支付成功后增加用户的额外存储空间
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoragePaymentSuccessHandler implements PaymentSuccessHandler {

    private final StoragePackageMapper storagePackageMapper;
    private final UserMapper userMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final PushNotificationService pushNotificationService;
    private final UserStoragePurchaseMapper userStoragePurchaseMapper;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.STORAGE_PACKAGE;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        log.info("【存储套餐支付】开始处理, userId={}, packageId={}",
                orderInfo.getUserId(), orderInfo.getProductId());

        // 1. 查询套餐信息
        StoragePackage pkg = storagePackageMapper.selectById(orderInfo.getProductId());
        if (pkg == null) {
            log.error("存储套餐不存在: {}", orderInfo.getProductId());
            return;
        }

        // 2. 计算字节数和天数
        long addBytes = (long) pkg.getStorageGb() * 1024L * 1024L * 1024L;
        LocalDateTime now = LocalDateTime.now();
        int durationDays = (pkg.getDurationValue() != null && pkg.getDurationValue() > 0)
                ? pkg.getDurationValue() : 30;

        // 3. 判断是否续费：用户是否有该套餐的生效中记录（取最晚到期的那条）
        LambdaQueryWrapper<UserStoragePurchase> activeWrapper = new LambdaQueryWrapper<>();
        activeWrapper.eq(UserStoragePurchase::getUserId, orderInfo.getUserId())
                     .eq(UserStoragePurchase::getPackageId, pkg.getId())
                     .eq(UserStoragePurchase::getStatus, 1)
                     .gt(UserStoragePurchase::getExpireTime, now)
                     .orderByDesc(UserStoragePurchase::getExpireTime)
                     .last("LIMIT 1");
        UserStoragePurchase existingPurchase = userStoragePurchaseMapper.selectOne(activeWrapper);

        boolean isRenewal = existingPurchase != null;

        // 4. 计算到期时间
        LocalDateTime expireTime;
        if (isRenewal) {
            // 续费：从最晚到期记录的到期时间往后叠加
            expireTime = existingPurchase.getExpireTime().plusDays(durationDays);
        } else {
            // 新购：从当前时间算
            expireTime = now.plusDays(durationDays);
        }

        // 5. 插入购买记录（续费记录 storage_bytes=0，避免过期任务重复扣减）
        UserStoragePurchase purchase = new UserStoragePurchase();
        purchase.setUserId(orderInfo.getUserId());
        purchase.setPackageId(pkg.getId());
        purchase.setPackageName(pkg.getName());
        purchase.setStorageBytes(isRenewal ? 0L : addBytes);
        purchase.setOrderNo(orderInfo.getOrderNo());
        purchase.setPurchaseTime(now);
        purchase.setExpireTime(expireTime);
        purchase.setStatus(1);
        userStoragePurchaseMapper.insert(purchase);

        log.info("【存储套餐支付】购买记录已插入, purchaseId={}, isRenewal={}, expireTime={}",
                purchase.getId(), isRenewal, expireTime);

        // 6. 续费时同步更新原记录的到期时间
        if (isRenewal) {
            existingPurchase.setExpireTime(expireTime);
            userStoragePurchaseMapper.updateById(existingPurchase);
            log.info("【存储套餐支付】续费：原记录{}到期时间已更新为{}", existingPurchase.getId(), expireTime);
        }

        // 7. 仅新购时增加用户额外存储空间（续费不增加）
        if (!isRenewal) {
            User user = userMapper.selectById(orderInfo.getUserId());
            if (user == null) {
                log.error("用户不存在: {}", orderInfo.getUserId());
                return;
            }
            long currentExtra = user.getExtraStorageBytes() != null ? user.getExtraStorageBytes() : 0L;
            user.setExtraStorageBytes(currentExtra + addBytes);
            userMapper.updateById(user);
        }

        // 8. 调用微信虚拟发货接口
        try {
            pushNotificationService.sendBenefitNotification(
                    orderInfo.getUserId(),
                    paymentOrder.getChannelTradeNo(),
                    pkg.getName(),
                    pkg.getName() + " " + pkg.getStorageGb() + "GB",
                    "",
                    "微信支付");
        } catch (Exception e) {
            log.warn("【存储套餐支付】虚拟发货通知失败，不影响主流程", e);
        }

        // 9. 标记订单完成
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfoMapper.updateById(orderInfo);

        log.info("【存储套餐支付】完成, userId={}, {}{}GB, 有效期{}天, 到期时间={}",
                orderInfo.getUserId(), isRenewal ? "续费" : "新购", pkg.getStorageGb(), durationDays, expireTime);
    }
}
