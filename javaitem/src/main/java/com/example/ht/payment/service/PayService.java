package com.example.ht.payment.service;

import com.example.ht.entity.OrderInfo;
import com.example.ht.payment.dto.PaymentRequestDTO;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.RefundRequestDTO;
import com.example.ht.payment.dto.RefundResponseDTO;
import com.example.ht.payment.entity.PaymentOrder;

import java.util.Map;

/**
 * 支付服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface PayService {

    /**
     * 创建支付订单（预下单）
     * 
     * @param userId 用户ID
     * @param request 支付请求参数
     * @return 支付响应（包含调起支付所需参数）
     */
    PaymentResponseDTO createPayment(Long userId, PaymentRequestDTO request);

    /**
     * 查询支付订单状态
     * 
     * @param payOrderNo 支付订单号
     * @return 支付订单信息
     */
    PaymentResponseDTO queryPayment(String payOrderNo);

    /**
     * 根据业务订单号查询支付状态
     * 
     * @param orderNo 业务订单号
     * @return 支付订单信息
     */
    PaymentResponseDTO queryPaymentByOrderNo(String orderNo);

    /**
     * 汇付查单补偿（静默）：待支付且为汇付时主动查单并落库。
     * 无支付单 / 非汇付 / 查单失败时不抛错，供订单详情等入口调用。
     *
     * @param orderNo 业务订单号
     */
    void compensateHuifuPaymentIfPending(String orderNo);

    /**
     * 支付成功回调处理
     * 
     * @param channel 支付渠道
     * @param callbackData 回调数据
     * @return 处理结果
     */
    String handlePaymentCallback(String channel, Map<String, Object> callbackData);

    /**
     * 支付失败回调处理
     * 
     * @param channel 支付渠道
     * @param callbackData 回调数据
     * @return 处理结果
     */
    String handlePaymentFailure(String channel, Map<String, Object> callbackData);

    /**
     * 申请退款
     * 
     * @param userId 用户ID
     * @param request 退款请求参数
     * @return 退款响应
     */
    RefundResponseDTO createRefund(Long userId, RefundRequestDTO request);

    /**
     * 查询退款状态
     * 
     * @param userId 当前登录用户ID
     * @param refundNo 退款单号
     * @return 退款信息
     */
    RefundResponseDTO queryRefund(Long userId, String refundNo);

    /**
     * 退款成功回调处理
     * 
     * @param channel 支付渠道
     * @param callbackData 回调数据
     * @return 处理结果
     */
    String handleRefundCallback(String channel, Map<String, Object> callbackData);

    /**
     * 关闭过期支付订单
     * 
     * @param payOrderNo 支付订单号
     * @return 是否成功
     */
    boolean closeExpiredPayment(String payOrderNo);

    /**
     * 批量关闭过期订单（定时任务使用）
     * 
     * @return 关闭的订单数量
     */
    int closeExpiredPayments();

    /**
     * 验证支付回调签名
     * 
     * @param channel 支付渠道
     * @param callbackData 回调数据
     * @param signature 签名
     * @return 验证结果
     */
    boolean verifyCallbackSignature(String channel, Map<String, Object> callbackData, String signature);

    /**
     * 计算佣金
     * @param orderInfo
     */
    void calculateCommission(OrderInfo orderInfo);

    /**
     * 激活会员
     *
     * @param orderInfo 订单信息
     */
    void activateMembershipFromOrder(OrderInfo orderInfo);
}