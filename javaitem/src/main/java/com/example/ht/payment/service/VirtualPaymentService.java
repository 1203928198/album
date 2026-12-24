package com.example.ht.payment.service;

import com.example.ht.entity.OrderInfo;
import com.example.ht.payment.dto.VirtualPayQueryOrderResponseDTO;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;

import java.math.BigDecimal;

/**
 * 微信小程序虚拟支付
 * https://developers.weixin.qq.com/miniprogram/dev/platform-capabilities/business-capabilities/virtual-payment.html
 */
public interface VirtualPaymentService {

    /**
     * 支付签名
     * @param uri wx.requestVirtualPayment固定填 requestVirtualPayment
     * @param signData 前端wx API的signData字段或后端http POST的数据包体
     * @param appKey 虚拟支付 -> 基本配置 -> 基础配置中的沙箱AppKey和现网AppKey。注意：记得根据env值选择不同AppKey，env = 0对应现网AppKey，env = 1对应沙箱AppKey
     * @return
     */
    public String calcPaySign(String uri, String signData, String appKey) throws Exception;

    /**
     * 用户态签名
     * @param signData 前端wx API的signData字段或后端http POST的数据包体
     * @param session 当前用户有效的session_key，参考auth.code2Session接口
     * @return
     */
    public String calcSignature(String signData, String session) throws Exception;

    /**
     * 查询订单
     * @param orderNo
     * @param openId
     * @param env 环境，0对应现网，1对应沙箱
     * @param appKey 虚拟支付 -> 基本配置 -> 基础配置中的沙箱AppKey和现网AppKey。注意：记得根据env值选择不同AppKey，env = 0对应现网AppKey，env = 1对应沙箱AppKey
     * @return
     */
    public VirtualPayQueryOrderResponseDTO queryOrder(String orderNo, String openId, Integer env, String appKey) throws Exception;

    /**
     * 查询虚拟支付订单状态，同步数据到payment_order表
     * @param orderNo
     * @param openId
     * @param userId
     * @return 支付订单信息
     * @throws Exception
     */
    public PaymentOrder syncOrderPayStatus(String orderNo, String openId, Long userId) throws Exception;

    /**
     * 通知已发货完成
     * @param orderNo
     * @throws Exception
     */
    public void notifyProvideGoods(String orderNo) throws Exception;

    /**
     * 根据订单信息创建支付订单，返回用于拉起虚拟支付的响应
     * @param orderNo 订单号
     * @param originalPrice 原价
     * @param discountPrice 优惠价
     * @param quantity 数量
     * @param mpProductId 微信小程序商品ID
     * @param wxCode 微信小程序code
     * @param orderType 订单类型, OrderType enum的name
     *     * @return
     * @throws Exception
     */
    public VirtualPayResponseDto createPayResponse(
            String orderNo,
            BigDecimal originalPrice,
            BigDecimal discountPrice,
            Integer quantity,
            String mpProductId,
            String wxCode,
            String orderType
    ) throws Exception;
}
