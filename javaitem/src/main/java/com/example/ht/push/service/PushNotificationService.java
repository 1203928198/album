package com.example.ht.push.service;


import java.util.Map;

/**
 * 消息推送服务接口
 * 支持小程序订阅消息、WebSocket推送等
 *
 * @author Sky
 * @since 2025-10-17
 */
public interface PushNotificationService {

    /**
     * 发送订单状态通知（WebSocket + 信箱）
     */
    boolean sendOrderNotification(Long userId, String orderNo, Integer status);

    /**
     * 发送会员到期提醒
     */
    boolean sendVipExpireNotification(Long userId, Integer expireDays);

    /**
     * 发送佣金到账通知
     */
    boolean sendCommissionNotification(Long userId, java.math.BigDecimal amount, String orderNo);

    /**
     * 发送系统通知
     */
    boolean sendSystemNotification(Long userId, String title, String content);

    /**
     * 发送自定义推送（小程序订阅消息）
     */
    boolean sendSubscribeMessage(Long userId, String templateId, Map<String, Object> data);

    /**
     * 发送上新通知给订阅者
     *
     * @param shopUserId 店铺用户ID
     * @param productName 商品名称（取第一个商品）
     * @param productCount 商品数量
     * @param shopName 店铺名称
     */
    void sendNewProductNotification(Long shopUserId, String productName, int productCount, String shopName);

    /**
     * 发送实物订单通知（微信订阅消息 + 信箱）
     * 使用「下单成功提醒」模板，适用于发货时通知买家
     *
     * @param buyerId      买家ID
     * @param orderNo      订单号
     * @param productName  商品名称
     * @param payAmount    支付金额（如"99.00元"）
     * @param receiverInfo 收货信息（如"张三 138****1234 北京市..."）
     * @param shopName     店铺名称
     */
    boolean sendShippingNotification(Long buyerId, String orderNo,
            String productName, String payAmount, String receiverInfo, String shopName);

    /**
     * 发送权益开通通知（虚拟发货 + 信箱）
     * 通过微信「发货信息管理」接口完成虚拟发货（logistics_type=3）
     * 适用于：会员购买、代理商购买、卡密激活
     *
     * @param userId        用户ID
     * @param transactionId 微信支付交易号（卡密激活时传null，仅保存信箱）
     * @param itemDesc      商品描述（如套餐名）
     * @param benefitName   权益名称（用于信箱通知）
     * @param expireTime    到期时间
     * @param source        来源描述（如"微信支付"、"卡密激活"）
     */
    boolean sendBenefitNotification(Long userId, String transactionId, String itemDesc,
            String benefitName, String expireTime, String source);

    /**
     * 支付成功后发送订阅消息通知买家（下单成功提醒）
     *
     * @param buyerId      买家ID
     * @param orderNo      订单号
     * @param productName  商品名称
     * @param payAmount    支付金额（如"99.00元"）
     * @param receiverInfo 收货信息（如"张三 138****1234"）
     * @param shopName     店铺名称
     */
    boolean sendOrderPaidNotification(Long buyerId, String orderNo,
            String productName, String payAmount, String receiverInfo, String shopName);

    /**
     * 实物订单发货上报（微信发货信息管理接口 logistics_type=1）
     * 卖家发货后调用，微信自动推送"已发货"服务通知给买家，无需用户授权
     *
     * @param buyerId        买家ID
     * @param transactionId  微信支付交易号
     * @param orderNo        订单号
     * @param productName    商品名称
     * @param logisticsCompany 快递公司
     * @param trackingNo     快递单号
     */
    boolean sendPhysicalShippingUpload(Long buyerId, String transactionId, String orderNo,
            String productName, String logisticsCompany, String trackingNo);

    /**
     * 发货后发送物流轨迹订阅消息（需用户事先授权 logistics 模板）。
     */
    boolean sendLogisticsSubscribeNotification(Long buyerId, String orderNo,
            String productName, String logisticsCompany, String trackingNo);

    /**
     * 提现申请/结果订阅消息。scene: self | commission
     */
    boolean sendWithdrawSubscribeNotification(Long userId, String scene,
            java.math.BigDecimal amount, String withdrawNo, String statusText);
}
