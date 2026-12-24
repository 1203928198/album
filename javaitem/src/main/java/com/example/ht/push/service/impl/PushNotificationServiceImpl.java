package com.example.ht.push.service.impl;

import com.example.ht.enums.OrderStatus;
import com.example.ht.inbox.service.InboxService;
import com.example.ht.push.config.WechatNotifyGate;
import com.example.ht.push.service.AppTradePushService;
import com.example.ht.push.service.NewProductSubscriptionService;
import com.example.ht.push.service.PushNotificationService;
import com.example.ht.push.service.WeChatShippingService;
import com.example.ht.user.service.WeChatService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.websocket.WebSocketService;
import com.example.ht.payment.config.PlatformPaymentConfigCache;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 消息推送服务实现
 * 
 * @author Sky
 * @since 2025-10-17 test
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PushNotificationServiceImpl implements PushNotificationService {

    private final WebSocketService webSocketService;
    private final InboxService inboxService;
    private final WeChatService weChatService;
    private final UserMapper userMapper;
    private final NewProductSubscriptionService subscriptionService;
    private final WeChatShippingService weChatShippingService;
    private final PlatformPaymentConfigCache paymentConfigCache;
    private final AppTradePushService appTradePushService;
    private final WechatNotifyGate wechatNotifyGate;

    @Value("${wechat.message.template.new-product:}")
    private String newProductTemplateId;

    @Override
    public boolean sendOrderNotification(Long userId, String orderNo, Integer status) {
        log.info("发送订单通知: userId={}, orderNo={}, status={}", userId, orderNo, status);

        try {
            // 1. WebSocket实时推送
            Map<String, Object> wsMessage = new HashMap<>();
            wsMessage.put("type", "ORDER_STATUS_UPDATE");
            wsMessage.put("orderNo", orderNo);
            wsMessage.put("status", status);
            wsMessage.put("message", OrderStatus.getMessageByCode(status));
            wsMessage.put("timestamp", System.currentTimeMillis());

            webSocketService.sendToUser(userId, "/queue/notifications", wsMessage);

            // 2. 保存到信箱
            String title = "订单" + OrderStatus.getMessageByCode(status);
            String content = String.format("您的订单 %s 状态更新为 %s", orderNo, OrderStatus.getMessageByCode(status));

            inboxService.createOrderMessage(userId, title, content, orderNo, 2);

            // 3. 小程序订阅消息（可选）
            // TODO: 调用微信订阅消息API

            return true;
        } catch (Exception e) {
            log.error("发送订单通知失败: userId={}, orderNo={}", userId, orderNo, e);
            return false;
        }
    }

    @Override
    public boolean sendVipExpireNotification(Long userId, Integer expireDays) {
        log.info("发送会员到期提醒: userId={}, expireDays={}", userId, expireDays);

        try {
            String content = String.format("您的VIP会员还有%d天到期，请及时续费", expireDays);

            // WebSocket推送
            Map<String, Object> wsMessage = new HashMap<>();
            wsMessage.put("type", "VIP_EXPIRE_REMIND");
            wsMessage.put("expireDays", expireDays);
            wsMessage.put("message", content);
            webSocketService.sendToUser(userId, "/queue/notifications", wsMessage);

            // 保存到信箱
            String title = "会员到期提醒";
            inboxService.createSystemNotification(userId, title, content, 2, "vip_expire");

            return true;
        } catch (Exception e) {
            log.error("发送会员到期提醒失败: userId={}", userId, e);
            return false;
        }
    }

    @Override
    public boolean sendCommissionNotification(Long userId, BigDecimal amount, String orderNo) {
        log.info("发送佣金到账通知: userId={}, amount={}, orderNo={}", userId, amount, orderNo);

        try {
            String content = String.format("您获得了%.2f元佣金（订单：%s）", amount, orderNo);

            // WebSocket推送
            Map<String, Object> wsMessage = new HashMap<>();
            wsMessage.put("type", "COMMISSION_RECEIVED");
            wsMessage.put("amount", amount);
            wsMessage.put("orderNo", orderNo);
            wsMessage.put("message", content);
            webSocketService.sendToUser(userId, "/queue/notifications", wsMessage);

            // 保存到信箱
            String title = "佣金到账通知";
            inboxService.createSystemNotification(userId, title, content, 2, "commission");

            // APP 极光：相册佣金收款
            try {
                appTradePushService.notifyCommissionIncome(userId, amount, orderNo);
            } catch (Exception ignore) {
                // 不影响主流程
            }

            return true;
        } catch (Exception e) {
            log.error("发送佣金到账通知失败: userId={}", userId, e);
            return false;
        }
    }

    @Override
    public boolean sendSystemNotification(Long userId, String title, String content) {
        log.info("发送系统通知: userId={}, title={}", userId, title);

        try {
            // WebSocket推送
            Map<String, Object> wsMessage = new HashMap<>();
            wsMessage.put("type", "SYSTEM_NOTIFICATION");
            wsMessage.put("title", title);
            wsMessage.put("content", content);
            webSocketService.sendToUser(userId, "/queue/notifications", wsMessage);

            // 保存到信箱
            inboxService.createSystemNotification(userId, title, content, 1);

            return true;
        } catch (Exception e) {
            log.error("发送系统通知失败: userId={}", userId, e);
            return false;
        }
    }

    @Override
    public boolean sendSubscribeMessage(Long userId, String templateId, Map<String, Object> data) {
        log.info("发送小程序订阅消息: userId={}, templateId={}", userId, templateId);

        try {
            // 1. 获取用户openid
            User user = userMapper.selectById(userId);
            if (user == null || StrUtil.isBlank(user.getOpenid())) {
                log.warn("用户不存在或无openid: userId={}", userId);
                return false;
            }

            // 2. 获取access_token（复用WeChatService）
            String accessToken = weChatService.getAccessToken();
            if (StrUtil.isBlank(accessToken)) {
                log.error("获取access_token失败");
                return false;
            }

            // 3. 构建请求
            String url = "https://api.weixin.qq.com/cgi-bin/message/subscribe/send?access_token=" + accessToken;

            Map<String, Object> request = new HashMap<>();
            request.put("touser", user.getOpenid());
            request.put("template_id", templateId);
            request.put("miniprogram_state", "formal");  // 正式版

            // 处理页面跳转
            if (data.containsKey("page")) {
                request.put("page", data.remove("page"));
            }

            // 处理模板数据格式（微信要求的格式：{key: {value: xxx}}）
            Map<String, Object> formattedData = new HashMap<>();
            for (Map.Entry<String, Object> entry : data.entrySet()) {
                Map<String, String> item = new HashMap<>();
                item.put("value", String.valueOf(entry.getValue()));
                formattedData.put(entry.getKey(), item);
            }
            request.put("data", formattedData);

            // 4. 发送请求
            String response = HttpUtil.post(url, JSONUtil.toJsonStr(request));
            log.info("订阅消息发送结果: userId={}, response={}", userId, response);

            JSONObject result = JSONUtil.parseObj(response);
            return result.getInt("errcode", -1) == 0;

        } catch (Exception e) {
            log.error("发送订阅消息失败: userId={}, templateId={}", userId, templateId, e);
            return false;
        }
    }

    /**
     * 发送实物订单通知（微信订阅消息 + 信箱）
     * 使用「下单成功提醒」模板：商品/支付方式/支付金额/收货信息/店铺名称
     */
    @Override
    public boolean sendShippingNotification(Long buyerId, String orderNo,
            String productName, String payAmount, String receiverInfo, String shopName) {
        log.info("发送实物订单通知: buyerId={}, orderNo={}", buyerId, orderNo);

        try {
            // 1. 保存到信箱
            String title = "订单发货通知";
            String content = String.format("您的订单 %s（%s）已发货，请注意查收", orderNo,
                    productName != null ? productName : "商品");
            inboxService.createOrderMessage(buyerId, title, content, orderNo, 2, "order_ship");

            // 2. 发送微信订阅消息
            if (!wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_SHIPPING)
                    || !wechatNotifyGate.userOn(buyerId, WechatNotifyGate.USER_SHIPPING)) {
                return true;
            }
            String shippingTemplateId = wechatNotifyGate.templateId("wechat_msg_template_shipping",
                    WechatNotifyGate.TPL_SHIPPING_ENABLED, WechatNotifyGate.PLATFORM_SHIPPING);
            if (StrUtil.isBlank(shippingTemplateId)) {
                log.warn("实物订单通知模板ID未配置，仅保存到信箱");
                return true;
            }

            Map<String, Object> data = new HashMap<>();
            data.put("page", "subpages/order/others/orderDetail?orderNo=" + orderNo);
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_product_field", "thing1"), truncate(productName, 20));
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_payway_field", "thing2"), "微信支付");
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_amount_field", "amount3"),
                    payAmount != null ? payAmount : "");
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_receiver_field", "thing4"),
                    truncate(receiverInfo, 20));
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_shop_field", "name7"), truncate(shopName, 10));

            return sendSubscribeMessage(buyerId, shippingTemplateId, data);
        } catch (Exception e) {
            log.error("发送实物订单通知失败: buyerId={}, orderNo={}", buyerId, orderNo, e);
            return false;
        }
    }

    /**
     * 发送权益开通通知（虚拟发货 + 信箱）
     * 通过微信「发货信息管理」接口完成虚拟发货（logistics_type=3）
     * 卡密激活时transactionId为null，仅保存到信箱
     */
    @Override
    public boolean sendBenefitNotification(Long userId, String transactionId, String itemDesc,
            String benefitName, String expireTime, String source) {
        log.info("发送权益开通通知: userId={}, benefitName={}, source={}, hasTransactionId={}",
                userId, benefitName, source, transactionId != null);

        try {
            // 1. 保存到信箱
            String title = "权益开通成功";
            String content = String.format("恭喜您成功开通「%s」，到期时间：%s（%s）",
                    benefitName, expireTime, source);
            inboxService.createSystemNotification(userId, title, content, 2, "benefit");

            // 2. 调用微信虚拟发货接口（仅微信支付订单，卡密激活跳过）
            if (StrUtil.isBlank(transactionId)) {
                log.info("无微信交易号（卡密激活），仅保存到信箱: userId={}", userId);
                return true;
            }

            // 获取用户openid
            User user = userMapper.selectById(userId);
            if (user == null || StrUtil.isBlank(user.getOpenid())) {
                log.warn("用户不存在或无openid，跳过虚拟发货: userId={}", userId);
                return true;
            }

            // 异步执行虚拟发货（延迟+重试），避免微信支付单未同步导致10060001
            String desc = truncate(itemDesc != null ? itemDesc : benefitName, 120);
            weChatShippingService.uploadVirtualShipping(userId, transactionId, desc, user.getOpenid());
            return true;

        } catch (Exception e) {
            log.error("发送权益开通通知失败: userId={}, benefitName={}", userId, benefitName, e);
            return false;
        }
    }

    @Override
    @Async("taskExecutor")
    public void sendNewProductNotification(Long shopUserId, String productName, int productCount, String shopName) {
        if (StrUtil.isBlank(newProductTemplateId)) {
            log.warn("[上新通知] 模板ID未配置，跳过发送");
            return;
        }

        try {
            List<Long> subscriberIds = subscriptionService.getActiveSubscriberIds(shopUserId);
            if (subscriberIds.isEmpty()) {
                log.info("[上新通知] 店铺{}无活跃订阅者", shopUserId);
                return;
            }

            log.info("[上新通知] 开始发送，店铺={}，订阅者数={}", shopUserId, subscriberIds.size());

            String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            String desc = productCount > 1
                    ? productName + " 等" + productCount + "件新品"
                    : productName;

            int successCount = 0;
            List<Long> failedIds = new ArrayList<>();

            for (Long subscriberId : subscriberIds) {
                try {
                    Map<String, Object> data = new HashMap<>();
                    data.put("page", "subpages/mailbox/pushDynamic?shopUserId=" + shopUserId);
                    data.put("thing1", truncate(shopName, 20));      // 店铺名称
                    data.put("thing2", truncate(desc, 20));          // 商品描述
                    data.put("time3", now);                          // 发布时间
                    data.put("thing4", "点击查看新品详情");          // 备注

                    boolean sent = sendSubscribeMessage(subscriberId, newProductTemplateId, data);
                    if (sent) {
                        subscriptionService.consumeSubscribeCount(subscriberId, shopUserId);
                        successCount++;
                    } else {
                        failedIds.add(subscriberId);
                    }
                } catch (Exception e) {
                    failedIds.add(subscriberId);
                    log.warn("[上新通知] 发送失败 subscriberId={}", subscriberId, e);
                }
            }

            // 对失败的订阅者进行一次重试
            if (!failedIds.isEmpty()) {
                log.info("[上新通知] 开始重试，失败数={}", failedIds.size());
                try {
                    Thread.sleep(2000); // 等待2秒再重试
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                for (Long subscriberId : failedIds) {
                    try {
                        Map<String, Object> data = new HashMap<>();
                        data.put("page", "subpages/mailbox/pushDynamic?shopUserId=" + shopUserId);
                        data.put("thing1", truncate(shopName, 20));
                        data.put("thing2", truncate(desc, 20));
                        data.put("time3", now);
                        data.put("thing4", "点击查看新品详情");

                        boolean sent = sendSubscribeMessage(subscriberId, newProductTemplateId, data);
                        if (sent) {
                            subscriptionService.consumeSubscribeCount(subscriberId, shopUserId);
                            successCount++;
                        }
                    } catch (Exception e) {
                        log.warn("[上新通知] 重试仍失败 subscriberId={}", subscriberId, e);
                    }
                }
            }

            log.info("[上新通知] 发送完成，店铺={}，成功={}/{}", shopUserId, successCount, subscriberIds.size());

        } catch (Exception e) {
            log.error("[上新通知] 发送异常，店铺={}", shopUserId, e);
        }
    }

    /**
     * 截断字符串（微信订阅消息字段有长度限制）
     */
    private String truncate(String str, int maxLen) {
        if (str == null) return "";
        return str.length() > maxLen ? str.substring(0, maxLen) : str;
    }

    // ======== 私有方法 ========

    /**
     * 获取订单状态对应的中文描述
     *
     * <p>注意：使用传统switch语句以保证Java 8兼容性
     * （switch表达式是Java 14+特性）</p>
     *
     * @param status 订单状态码
     * @return 状态描述文本
     */
    private String getOrderStatusMessage(String status) {
        if (status == null) {
            return "状态已更新";
        }

        switch (status) {
            case "WAIT_PAY":
                return "待支付";
            case "WAIT_SHIP":
                return "待发货";
            case "SHIPPED":
                return "已发货";
            case "COMPLETED":
                return "已完成";
            case "CANCELLED":
                return "已取消";
            default:
                return "状态已更新";
        }
    }

    /**
     * 支付成功后发送订阅消息通知买家（复用现有的发货模板）
     */
    @Override
    public boolean sendOrderPaidNotification(Long buyerId, String orderNo,
            String productName, String payAmount, String receiverInfo, String shopName) {
        log.info("发送下单成功通知: buyerId={}, orderNo={}", buyerId, orderNo);

        try {
            // 1. 保存到信箱
            String title = "下单成功通知";
            String content = String.format("您的订单 %s（%s）已支付成功，等待商家发货",
                    orderNo, productName != null ? productName : "商品");
            inboxService.createOrderMessage(buyerId, title, content, orderNo, 2, "order_paid");

            if (!wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_ORDER_PAID)
                    || !wechatNotifyGate.userOn(buyerId, WechatNotifyGate.USER_ORDER_PAID)) {
                return true;
            }
            String paidTemplateId = wechatNotifyGate.templateId("wechat_msg_template_order_paid",
                    WechatNotifyGate.TPL_ORDER_PAID_ENABLED, WechatNotifyGate.PLATFORM_ORDER_PAID);
            if (StrUtil.isBlank(paidTemplateId)) {
                paidTemplateId = wechatNotifyGate.templateId("wechat_msg_template_shipping",
                        WechatNotifyGate.TPL_SHIPPING_ENABLED, WechatNotifyGate.PLATFORM_SHIPPING);
            }
            if (StrUtil.isBlank(paidTemplateId)) {
                log.warn("订单通知模板ID未配置，仅保存到信箱");
                return true;
            }

            Map<String, Object> data = new HashMap<>();
            data.put("page", "subpages/order/others/orderDetail?orderNo=" + orderNo);
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_product_field", "thing1"), truncate(productName, 20));
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_payway_field", "thing2"), "微信支付");
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_amount_field", "amount3"),
                    payAmount != null ? payAmount : "");
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_receiver_field", "thing4"),
                    StrUtil.isNotBlank(receiverInfo) ? truncate(receiverInfo, 20) : "");
            data.put(wechatNotifyGate.fieldOr("wechat_msg_shipping_shop_field", "name7"),
                    StrUtil.isNotBlank(shopName) ? truncate(shopName, 10) : "微微云相册");

            return sendSubscribeMessage(buyerId, paidTemplateId, data);
        } catch (Exception e) {
            log.error("发送下单成功通知失败: buyerId={}, orderNo={}", buyerId, orderNo, e);
            return false;
        }
    }

    /**
     * 实物订单发货上报（微信发货信息管理接口 logistics_type=1 实物快递）
     * 卖家发货后调用，微信自动推送"已发货"服务通知给买家
     */
    @Override
    public boolean sendPhysicalShippingUpload(Long buyerId, String transactionId, String orderNo,
            String productName, String logisticsCompany, String trackingNo) {
        log.info("实物发货上报: buyerId={}, orderNo={}, transactionId={}", buyerId, orderNo, transactionId);

        try {
            // 1. 保存到信箱
            String title = "订单发货通知";
            String content = String.format("您的订单 %s（%s）已发货，快递：%s %s，请注意查收",
                    orderNo,
                    productName != null ? productName : "商品",
                    logisticsCompany != null ? logisticsCompany : "",
                    trackingNo != null ? trackingNo : "");
            inboxService.createOrderMessage(buyerId, title, content, orderNo, 2, "order_ship");
            sendLogisticsSubscribeNotification(buyerId, orderNo, productName, logisticsCompany, trackingNo);

            // 2. 调用微信发货信息管理接口
            if (StrUtil.isBlank(transactionId)) {
                log.warn("无微信交易号，仅保存到信箱: orderNo={}", orderNo);
                return true;
            }

            User user = userMapper.selectById(buyerId);
            if (user == null || StrUtil.isBlank(user.getOpenid())) {
                log.warn("用户不存在或无openid，跳过发货上报: buyerId={}", buyerId);
                return true;
            }

            String accessToken = weChatService.getAccessToken();
            if (StrUtil.isBlank(accessToken)) {
                log.error("获取access_token失败，跳过发货上报");
                return true;
            }

            String url = "https://api.weixin.qq.com/wxa/sec/order/upload_shipping_info?access_token=" + accessToken;

            Map<String, Object> orderKey = new HashMap<>();
            orderKey.put("order_number_type", 2);
            orderKey.put("transaction_id", transactionId);

            Map<String, Object> shippingItem = new HashMap<>();
            shippingItem.put("tracking_no", trackingNo != null ? trackingNo : "");
            shippingItem.put("express_company", logisticsCompany != null ? logisticsCompany : "");
            shippingItem.put("item_desc", truncate(productName != null ? productName : "商品", 120));

            List<Map<String, Object>> shippingList = new ArrayList<>();
            shippingList.add(shippingItem);

            Map<String, Object> payer = new HashMap<>();
            payer.put("openid", user.getOpenid());

            String uploadTime = OffsetDateTime.now(ZoneId.of("Asia/Shanghai"))
                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX"));

            Map<String, Object> request = new HashMap<>();
            request.put("order_key", orderKey);
            request.put("delivery_mode", 1);    // 统一发货
            request.put("logistics_type", 1);    // 实物快递
            request.put("shipping_list", shippingList);
            request.put("upload_time", uploadTime);
            request.put("payer", payer);

            String requestBody = JSONUtil.toJsonStr(request);
            log.info("实物发货上报请求: orderNo={}, body={}", orderNo, requestBody);
            String response = cn.hutool.http.HttpRequest.post(url)
                    .body(requestBody, "application/json")
                    .execute()
                    .body();
            log.info("实物发货上报结果: orderNo={}, response={}", orderNo, response);

            JSONObject result = JSONUtil.parseObj(response);
            int errcode = result.getInt("errcode", -1);
            if (errcode != 0) {
                log.warn("实物发货上报接口返回错误: errcode={}, errmsg={}", errcode, result.getStr("errmsg"));
            }
            return errcode == 0;

        } catch (Exception e) {
            log.error("实物发货上报失败: buyerId={}, orderNo={}", buyerId, orderNo, e);
            return false;
        }
    }

    @Override
    public boolean sendLogisticsSubscribeNotification(Long buyerId, String orderNo,
            String productName, String logisticsCompany, String trackingNo) {
        try {
            if (!wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_LOGISTICS)
                    || !wechatNotifyGate.userOn(buyerId, WechatNotifyGate.USER_LOGISTICS)) {
                return false;
            }
            String templateId = wechatNotifyGate.templateId("wechat_msg_template_logistics",
                    WechatNotifyGate.TPL_LOGISTICS_ENABLED, WechatNotifyGate.PLATFORM_LOGISTICS);
            if (StrUtil.isBlank(templateId)) {
                return false;
            }
            Map<String, Object> data = new HashMap<>();
            data.put("page", "subpages/order/others/logisticsDetail?orderNo=" + orderNo);
            data.put(wechatNotifyGate.fieldOr("wechat_msg_logistics_tracking_field", "character_string1"),
                    StrUtil.blankToDefault(trackingNo, ""));
            data.put(wechatNotifyGate.fieldOr("wechat_msg_logistics_company_field", "thing2"),
                    truncate(logisticsCompany, 20));
            data.put(wechatNotifyGate.fieldOr("wechat_msg_logistics_product_field", "thing3"),
                    truncate(productName, 20));
            data.put(wechatNotifyGate.fieldOr("wechat_msg_logistics_remark_field", "thing4"),
                    "已发货，点击查看物流轨迹");
            return sendSubscribeMessage(buyerId, templateId, data);
        } catch (Exception e) {
            log.warn("发送物流订阅消息失败: buyerId={}, orderNo={}", buyerId, orderNo, e);
            return false;
        }
    }

    @Override
    public boolean sendWithdrawSubscribeNotification(Long userId, String scene,
            BigDecimal amount, String withdrawNo, String statusText) {
        try {
            boolean commission = "commission".equalsIgnoreCase(scene);
            String configKey = commission
                    ? "wechat_msg_template_withdraw_commission"
                    : "wechat_msg_template_withdraw_self";
            String enabledKey = commission
                    ? WechatNotifyGate.TPL_WITHDRAW_COMMISSION_ENABLED
                    : WechatNotifyGate.TPL_WITHDRAW_SELF_ENABLED;
            String templateId = wechatNotifyGate.templateId(configKey, enabledKey, WechatNotifyGate.PLATFORM_WITHDRAW);
            if (!wechatNotifyGate.flagOn(WechatNotifyGate.PLATFORM_WITHDRAW)
                    || !wechatNotifyGate.userOn(userId, WechatNotifyGate.USER_WITHDRAW)) {
                templateId = null;
            }
            String amt = amount == null ? "0" : amount.stripTrailingZeros().toPlainString();
            String status = StrUtil.blankToDefault(statusText, "已提交");
            inboxService.createSystemNotification(userId,
                    "commission".equalsIgnoreCase(scene) ? "佣金提现" : "余额提现",
                    String.format("提现 %s 元（%s），单号 %s", amt, status, withdrawNo == null ? "" : withdrawNo),
                    2, "withdraw");
            try {
                appTradePushService.notifyWithdraw(userId, amount, withdrawNo, scene);
            } catch (Exception ignore) {
                // 不影响主流程
            }
            if (StrUtil.isBlank(templateId)) {
                return true;
            }
            Map<String, Object> data = new HashMap<>();
            data.put("page", "subpages/mywallet/withdraw");
            data.put(wechatNotifyGate.fieldOr("wechat_msg_withdraw_amount_field", "amount1"), amt + "元");
            data.put(wechatNotifyGate.fieldOr("wechat_msg_withdraw_status_field", "thing2"), truncate(status, 20));
            data.put(wechatNotifyGate.fieldOr("wechat_msg_withdraw_no_field", "character_string3"),
                    StrUtil.blankToDefault(withdrawNo, ""));
            return sendSubscribeMessage(userId, templateId, data);
        } catch (Exception e) {
            log.warn("发送提现订阅消息失败: userId={}, scene={}", userId, scene, e);
            return false;
        }
    }
}

