package com.example.ht.user.service;

import com.example.ht.dto.Admin.AccountLoginRequest;
import com.example.ht.dto.WxLoginRequest;
import com.example.ht.dto.WxLoginResponse;
import org.springframework.transaction.annotation.Transactional;

/**
 * 微信登录服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface WxAuthService {
    
    /**
     * 微信登录
     * 
     * @param request 登录请求
     * @return 登录响应
     */
    WxLoginResponse wxLogin(WxLoginRequest request);
    
    /**
     * 微信APP登录
     *
     * @param request 登录请求
     * @return 登录响应
     */
    WxLoginResponse appWxLogin(WxLoginRequest request);

    /**
     * 微信服务号登录
     *
     * @param request 登录请求
     * @return 登录响应
     */
    WxLoginResponse serviceWxLogin(WxLoginRequest request);

    /**
     * 微信网站应用扫码登录
     *
     * @param request 登录请求（需传code）
     * @return 登录响应
     */
    WxLoginResponse webWxLogin(WxLoginRequest request);

    // ============ 手机号快捷登录相关方法 ============
    @Transactional
    WxLoginResponse phoneQuickLogin(String phone, String smsCode);

    /**
     * 验证token
     * 
     * @param token JWT token
     * @return 验证结果
     */
    boolean validateToken(String token);
    
    /**
     * 刷新token
     * 
     * @param token 当前token
     * @return 新的token
     */
    String refreshToken(String token);

    /**
     * 账号，密码登录
     * @param request
     * @return
     */
    WxLoginResponse accountLogin(AccountLoginRequest request);
    boolean validatePassword(String account, String password);

    /**
     * 微信手机号快捷登录
     * @param code 微信登录code
     * @param encryptedData 包括敏感数据在内的完整用户信息的加密数据
     * @param iv 加密算法的初始向量
     * @return 登录响应
     */
    WxLoginResponse wxPhoneQuickLogin(String code, String encryptedData, String iv);
}
