package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 微信登录请求DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class WxLoginRequest {
    
    /**
     * 微信登录code（小程序必传，App可选）
     */
    private String code;

    /**
     * 微信openid（App端直接传时使用）
     */
    private String openid;

    /**
     * 微信unionid（可选）
     */
    private String unionid;

    /**
     * 分销用户id
     */
    private Integer FxUserId;

    /**
     * H5 登录回传标识（可选）
     * H5 浏览器跳转小程序登录时传入，后端将 token 缓存到 Redis，
     * H5 端通过 /wx/h5-status?state=xxx 拉取
     */
    private String h5State;
    
    /**
     * 用户信息（可选）
     */
    private WxUserInfo userInfo;
    
    @Data
    public static class WxUserInfo {
        /**
         * 用户昵称
         */
        private String nickName;
        
        /**
         * 用户头像
         */
        private String avatarUrl;
        
        /**
         * 性别 0-未知 1-男 2-女
         */
        private Integer gender;
        
        /**
         * 国家
         */
        private String country;
        
        /**
         * 省份
         */
        private String province;
        
        /**
         * 城市
         */
        private String city;
    }
}
