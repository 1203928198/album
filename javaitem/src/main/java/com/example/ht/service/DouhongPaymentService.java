package com.example.ht.service;

import com.example.ht.dto.DouhongRechargeRequestDTO;
import com.example.ht.dto.DouhongRechargeResponseDTO;

/**
 * 斗洪支付充值Service
 *
 * @author ht
 * @since 2025-12-02
 */
public interface DouhongPaymentService {

    /**
     * 创建斗洪支付充值订单
     *
     * @param userId 用户ID
     * @param requestDTO 充值请求
     * @return 充值响应（包含支付参数）
     */
    DouhongRechargeResponseDTO createRechargeOrder(Long userId, DouhongRechargeRequestDTO requestDTO);

    /**
     * 查询斗洪支付订单状态
     *
     * @param rechargeNo 充值订单号
     * @return 订单状态
     */
    DouhongRechargeResponseDTO queryOrderStatus(String rechargeNo);

    /**
     * 处理斗洪支付回调
     *
     * @param callbackData 回调数据
     * @return 是否处理成功
     */
    boolean handleDouhongCallback(String callbackData);

    /**
     * 验证斗洪支付签名
     *
     * @param data 数据
     * @param signature 签名
     * @return 是否验证通过
     */
    boolean verifySignature(String data, String signature);
}
