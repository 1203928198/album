package com.example.ht.membership.handler;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.common.payment.PaymentSuccessHandler;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderType;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.push.service.AppTradePushService;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.service.WalletService;
import com.example.ht.service.impl.SelfIncomeDisplayFormatter;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.websocket.WebSocketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 实物商品订单支付成功处理器
 * 支付成功后发送订阅消息通知用户下单成功
 *
 * <p>需求50.1-10 交易喇叭通知：本处理器覆盖“商品订单(order_type=1) 买家支付成功/成交”这一可信回调点。
 * 所有支付成功入口（微信/支付宝/汇付等渠道回调、主动支付、余额支付、小程序虚拟支付推送等）都会经
 * {@link com.example.ht.common.payment.PaymentSuccessDispatcher} 汇聚并按订单类型分发到这里，
 * 因此在本处向卖家推送 TRADE_BEEP 成交提醒即可覆盖主路径，且天然不会对会员/卡密/存储等虚拟或平台订单
 * （order_type != 1，由其它 Handler 处理）发送喇叭。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductPaymentSuccessHandler implements PaymentSuccessHandler {

    private final PushNotificationService pushNotificationService;
    private final AppTradePushService appTradePushService;
    private final UserMapper userMapper;
    private final WebSocketService webSocketService;
    private final WalletService walletService;

    @Override
    public OrderType supportedOrderType() {
        return OrderType.PRODUCT;
    }

    @Override
    public void handlePaymentSuccess(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        log.info("处理实物商品订单支付成功回调，用户ID: {}, 订单号: {}",
            orderInfo.getUserId(), orderInfo.getOrderNo());

        String buyerName = null;
        try {
            User buyer = orderInfo.getUserId() == null ? null : userMapper.selectById(orderInfo.getUserId());
            if (buyer != null) {
                buyerName = StrUtil.isNotBlank(buyer.getNickname()) ? buyer.getNickname() : buyer.getUsername();
            }
        } catch (Exception e) {
            log.warn("查询买家展示名失败，收入仍按订单入账: orderNo={}", orderInfo.getOrderNo(), e);
        }
        walletService.processMerchantIncome(orderInfo.getSellerId(), paymentOrder.getPaymentAmount(),
                orderInfo.getOrderNo(), SelfIncomeDisplayFormatter.salesDescription(buyerName, orderInfo.getProductName()));

        try {
            String payAmount = "";
            if (paymentOrder.getPaymentAmount() != null) {
                payAmount = paymentOrder.getPaymentAmount().stripTrailingZeros().toPlainString() + "元";
            }

            // 提取收货信息（姓名 + 手机号脱敏）
            String receiverInfo = "";
            if (StrUtil.isNotBlank(orderInfo.getReceiverInfo())) {
                try {
                    JSONObject json = JSONUtil.parseObj(orderInfo.getReceiverInfo());
                    String name = json.getStr("name", "");
                    String phone = json.getStr("phone", "");
                    if (phone.length() >= 7) {
                        phone = phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
                    }
                    receiverInfo = name + " " + phone;
                } catch (Exception e) {
                    log.warn("解析收货信息失败: {}", e.getMessage());
                }
            }

            // 查询卖家店铺名称
            String shopName = "";
            if (orderInfo.getSellerId() != null) {
                User seller = userMapper.selectById(orderInfo.getSellerId());
                if (seller != null && StrUtil.isNotBlank(seller.getNickname())) {
                    shopName = seller.getNickname();
                }
            }

            pushNotificationService.sendOrderPaidNotification(
                    orderInfo.getUserId(),
                    orderInfo.getOrderNo(),
                    orderInfo.getProductName(),
                    payAmount,
                    receiverInfo,
                    shopName);

            // 需求50.1-10：商品成交（买家支付成功）时向卖家推送交易喇叭事件
            pushProductSoldBeepToSeller(orderInfo, paymentOrder);
            // APP 极光：相册商品收款
            if (orderInfo.getSellerId() != null && paymentOrder != null) {
                appTradePushService.notifyProductIncome(
                        orderInfo.getSellerId(), paymentOrder.getPaymentAmount(), orderInfo.getOrderNo());
            }
        } catch (Exception e) {
            log.warn("发送下单成功通知失败，不影响主流程: orderNo={}", orderInfo.getOrderNo(), e);
        }
    }

    /**
     * 需求50.1-10 交易喇叭通知：商品订单成交（买家支付成功）时，向卖家（店主）实时推送一个
     * TRADE_BEEP 事件，供小程序/App 端 WebSocket 收到后“响一声”。
     *
     * <p>推送内容（事件 payload）：
     * <pre>
     * {
     *   "type": "TRADE_BEEP",
     *   "subType": "product_sold",
     *   "sellerId": 卖家用户ID(=order.sellerId，即商品发布者/店铺店主),
     *   "orderNo": 订单号,
     *   "productName": 商品名称(可空),
     *   "amount": 实付金额，单位元(可空),
     *   "ts": 毫秒时间戳
     * }
     * </pre></p>
     *
     * <p>复用现成的单用户推送入口 {@link WebSocketService#sendToUser}：其原生通道
     * {@code sendToUserNative} 仅当该用户存在在线 WebSocket 会话时才真正发送，用户不在线则自动跳过
     * （离线提醒不在本需求范围，本需求只做在线实时喇叭）。</p>
     *
     * <p>说明：此方法只挂在“商品订单(order_type=1)支付成功”的处理器上，虚拟商品/会员卡密/存储套餐等
     * 平台或非商品订单不会经过这里，因此不会误发交易喇叭。失败不影响支付主流程。</p>
     */
    private void pushProductSoldBeepToSeller(OrderInfo orderInfo, PaymentOrder paymentOrder) {
        Long sellerId = orderInfo.getSellerId();
        if (sellerId == null || sellerId <= 0) {
            log.info("[交易喇叭] 订单无有效卖家(平台/未知), 跳过: orderNo={}, sellerId={}",
                    orderInfo.getOrderNo(), sellerId);
            return;
        }
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("type", "TRADE_BEEP");
            event.put("subType", "product_sold");
            event.put("sellerId", sellerId);
            event.put("orderNo", orderInfo.getOrderNo());
            event.put("productName", StrUtil.isBlank(orderInfo.getProductName())
                    ? null : orderInfo.getProductName());
            // amount：实付金额，单位元（paymentAmount 为元单位的 BigDecimal），无支付单时置空
            event.put("amount", paymentOrder == null ? null : paymentOrder.getPaymentAmount());
            event.put("ts", System.currentTimeMillis());

            // destination 为与小程序/App 前端约定的推送主题；前端对 payload.type == 'TRADE_BEEP'
            // 的事件触发响铃。
            webSocketService.sendToUser(sellerId, "/queue/trade-beep", event);
            log.info("[交易喇叭] 已向卖家推送成交提醒: sellerId={}, orderNo={}",
                    sellerId, orderInfo.getOrderNo());
        } catch (Exception e) {
            log.warn("[交易喇叭] 推送成交提醒失败，不影响主流程: orderNo={}, sellerId={}",
                    orderInfo.getOrderNo(), sellerId, e);
        }
    }
}
