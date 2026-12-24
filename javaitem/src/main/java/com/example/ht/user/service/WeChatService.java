package com.example.ht.user.service;

import java.util.Map;

/**
 * 微信服务接口
 */
public interface WeChatService {

    /**
     * 生成小程序码（无数量限制）
     */
    byte[] generateWxaCodeUnlimited(String scene, String page, Integer width, Boolean autoColor, Map<String, Object> lineColor);

    /**
     * 获取小程序Access Token
     */
    String getAccessToken();

    /**
     * 获取小程序码的base64格式
     */
    String generateWxaCodeBase64(String scene, String page);



    /**
     * 获取用户手机号
     */
    String getUserPhoneNumber(String code);

    /**
     * 通过code获取用户openid（小程序 jscode2session）
     */
    Map<String, Object> getOpenIdByCode(String code);

    /**
     * 通过服务号网页授权 code 换取 openid（sns/oauth2/access_token）
     * 收款码 H5（T_JSAPI）必须用服务号 openid，不能走小程序 jscode2session。
     *
     * @param code 微信服务号 OAuth code
     * @return 含 openid（及可选 unionid）的 Map；失败返回 null
     */
    Map<String, Object> getServiceOpenIdByCode(String code);

    /**
     * 校验用户登录态
     */
    boolean checkSession(String openId, String sessionKey);

    /**
     * 清除Access Token缓存
     */
    void clearAccessTokenCache();

    /**
     * 生成小程序 URL Link（可在微信内外打开小程序）
     *
     * @param path  小程序页面路径，如 "pages/index/index"
     * @param query 页面参数，如 "fx_user_id=123"
     * @return URL Link 字符串，如 https://wxaurl.cn/xxx；失败返回 null
     */
    String generateUrlLink(String path, String query);

    /**
     * 生成小程序 URL Scheme（用于 H5 手机浏览器跳转微信小程序）
     * 调用微信接口: POST https://api.weixin.qq.com/wxa/generatescheme
     * <p>
     * 环境版本（develop / trial / release）从 Redis 配置 {@code wx:urlscheme:config} 读取，
     * 由管理端 {@code /admin/urlscheme-config} 接口控制。
     * </p>
     *
     * @param path  小程序页面路径，如 "pages/index/index"
     * @param query 页面参数，如 "fx_user_id=123"
     * @return URL Scheme 字符串，如 weixin://dl/business/?t=xxx；失败返回 null
     */
    String generateUrlScheme(String path, String query);
}