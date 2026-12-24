package com.example.ht.service;

import com.example.ht.dto.WechatWithdrawRequestDTO;
import com.example.ht.dto.WechatWithdrawResponseDTO;

/**
 * 微信零钱提现Service
 *
 * @author ht
 * @since 2025-12-02
 */
public interface WechatWithdrawService {

    /**
     * 申请微信零钱提现
     *
     * @param userId 用户ID
     * @param requestDTO 提现请求
     * @return 提现响应
     */
    WechatWithdrawResponseDTO applyWechatWithdraw(Long userId, WechatWithdrawRequestDTO requestDTO);

    /**
     * 查询微信零钱提现状态
     *
     * @param withdrawNo 提现单号
     * @return 提现状态
     */
    WechatWithdrawResponseDTO queryWithdrawStatus(String withdrawNo);

    /**
     * 处理微信零钱提现回调
     *
     * @param callbackData 回调数据
     * @return 是否处理成功
     */
    boolean handleWechatWithdrawCallback(String callbackData);

    /**
     * 检查用户是否绑定微信
     *
     * @param userId 用户ID
     * @return 是否绑定
     */
    boolean checkWechatBound(Long userId);

    /**
     * 获取用户微信openid
     *
     * @param userId 用户ID
     * @return openid
     */
    String getUserWechatOpenid(Long userId);
}
