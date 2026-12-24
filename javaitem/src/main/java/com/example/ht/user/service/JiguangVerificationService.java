package com.example.ht.user.service;

import com.example.ht.user.dto.JiguangLoginDTO;
import com.example.ht.user.dto.JiguangLoginResponseDTO;

/**
 * 极光认证服务接口
 *
 * @author System
 * @date 2025-01-26
 */
public interface JiguangVerificationService {

    /**
     * 极光一键登录
     *
     * @param loginDTO 登录请求DTO（包含loginToken）
     * @return 登录响应（包含JWT token和用户信息）
     */
    JiguangLoginResponseDTO jiguangLogin(JiguangLoginDTO loginDTO);

    /**
     * 验证loginToken并获取手机号
     *
     * @param loginToken 极光返回的loginToken
     * @return 手机号
     */
    String verifyLoginToken(String loginToken);

    /**
     * 检查极光认证服务是否可用
     *
     * @return true=可用，false=不可用
     */
    boolean isServiceAvailable();
}
