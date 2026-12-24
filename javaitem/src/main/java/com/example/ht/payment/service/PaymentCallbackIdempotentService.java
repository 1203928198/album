package com.example.ht.payment.service;

import com.example.ht.payment.entity.PaymentCallback;
import java.util.List;

import java.util.Map;

/**
 * 支付回调幂等处理服务接口
 *
 * @author ht
 * @since 2024-01-01
 */
public interface PaymentCallbackIdempotentService {

    /**
     * 记录回调数据
     *
     * @param payOrderNo 支付订单号
     * @param callbackType 回调类型
     * @param channel 支付渠道
     * @param callbackData 回调数据
     * @param signature 签名
     * @param clientIp 客户端IP
     * @param userAgent User-Agent
     * @return 回调记录ID
     */
    Long recordCallback(String payOrderNo, String callbackType, String channel,
                       Map<String, Object> callbackData, String signature,
                       String clientIp, String userAgent);

    /**
     * 检查是否为重复回调（幂等性检查）
     *
     * @param payOrderNo 支付订单号
     * @param callbackType 回调类型
     * @param thirdPayNo 第三方支付流水号
     * @return 是否重复
     */
    boolean isDuplicateCallback(String payOrderNo, String callbackType, String thirdPayNo);

    /**
     * 更新回调处理结果
     *
     * @param callbackId 回调记录ID
     * @param verifyResult 验签结果
     * @param processResult 处理结果
     * @param processMsg 处理消息
     */
    void updateCallbackResult(Long callbackId, Integer verifyResult,
                            Integer processResult, String processMsg);

    /**
     * 获取支付订单的最新成功回调
     *
     * @param payOrderNo 支付订单号
     * @return 回调记录
     */
    PaymentCallback getLatestSuccessCallback(String payOrderNo);

    /**
     * 重试失败的回调处理
     *
     * @param limit 处理数量限制
     * @return 重试成功的数量
     */
    int retryFailedCallbacks(int limit);

    /**
     * 清理过期的回调记录
     *
     * @param days 保留天数
     * @return 清理的记录数量
     */
    int cleanupExpiredCallbacks(int days);

    /**
     * 列出失败的回调记录（用于重试任务）
     * @param limit 数量限制
     * @return 失败回调列表
     */
    List<PaymentCallback> listFailedCallbacks(int limit);

    /**
     * 管理端分页查询
     */
    com.example.ht.common.PageResult<PaymentCallback> pageAdmin(
            com.example.ht.payment.dto.AdminCallbackQueryDTO queryDTO);

    /**
     * 运维：手动重试一次
     */
    boolean retryOnce(Long callbackId);

    /**
     * 运维：标记为死信
     */
    boolean markDead(Long callbackId);

    /**
     * 运维：恢复为可重试（dead=0, process_result=2）
     */
    boolean revive(Long callbackId);


    /**
     * 查询死信回调记录（dead=1）
     * @param limit 数量限制
     * @return 死信回调列表
     */
    List<PaymentCallback> listDeadCallbacks(int limit);
}
