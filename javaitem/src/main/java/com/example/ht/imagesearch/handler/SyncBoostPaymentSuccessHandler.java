package com.example.ht.imagesearch.handler;

import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.enums.OrderType;
import com.example.ht.imagesearch.entity.SyncBoostGrant;
import com.example.ht.imagesearch.entity.SyncBoostPackage;
import com.example.ht.imagesearch.mapper.SyncBoostPackageMapper;
import com.example.ht.imagesearch.service.SyncBoostPackageService;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.entity.PaymentOrder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 同步加速套餐支付成功处理器
 *
 * <p>实现 {@link PaymentSuccessHandler}，由 PaymentSuccessHandlerRegistry 按
 * OrderType.SYNC_BOOST(10) 自动注册；微信虚拟支付成功推送（/wechat/miniapp/msg/push
 * xpay_goods_deliver_notify）时会自动分发到本处理器。</p>
 *
 * <p>开通逻辑：直接复用 {@link SyncBoostPackageService#grant} —— grant 内部按套餐 days
 * 续期（未过期到期时间往后叠加，已过期从现在起算）并同步 Python 优先队列
 * （/sync/priority-users），因此本处理器不重复调用 Python。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SyncBoostPaymentSuccessHandler implements PaymentSuccessHandler {

    private final SyncBoostPackageMapper syncBoostPackageMapper;
    private final SyncBoostPackageService syncBoostPackageService;
    private final OrderInfoMapper orderInfoMapper;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.SYNC_BOOST;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        log.info("【同步加速支付】开始处理, userId={}, packageId={}",
                orderInfo.getUserId(), orderInfo.getProductId());

        // 1. 查询套餐（套餐被删除则放弃开通，与 storage 模板行为一致）
        SyncBoostPackage pkg = syncBoostPackageMapper.selectById(orderInfo.getProductId());
        if (pkg == null) {
            log.error("【同步加速支付】套餐不存在, packageId={}", orderInfo.getProductId());
            return;
        }

        // 2. 累计/新开加速权益：复用管理端 grant（grant 内含续期叠加 + Python 优先队列同步）
        //    grant(userId, packageId, null)：null 表示按套餐自身 days 续期
        SyncBoostGrant grant = syncBoostPackageService.grant(orderInfo.getUserId(), pkg.getId(), null);
        log.info("【同步加速支付】加速已开通/续期: userId={}, packageId={}, level={}, expireTime={}",
                orderInfo.getUserId(), pkg.getId(), grant.getLevel(), grant.getExpireTime());

        // 3. 标记业务订单完成
        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfoMapper.updateById(orderInfo);

        log.info("【同步加速支付】完成, userId={}, packageId={}, expireTime={}",
                orderInfo.getUserId(), pkg.getId(), grant.getExpireTime());
    }
}
