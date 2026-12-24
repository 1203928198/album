package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台用户信息DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminUserDTO {

    /**
     * 用户ID
     */
    private Long id;

    /**
     * 用户名
     */
    private String username;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 状态文本
     */
    private String statusText;

    /**
     * 性别：0-未知，1-男，2-女
     */
    private Integer gender;

    /**
     * 性别文本
     */
    private String genderText;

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

    /**
     * 头像URL
     */
    private String avatarUrl;

    /**
     * 微信openid
     */
    private String openid;

    /**
     * 创建时间
     */
    private String createTime;

    /**
     * 更新时间
     */
    private String updateTime;

    /**
     * 商品数量
     */
    private Long productCount;

    /**
     * 订单数量
     */
    private Long orderCount;

    /**
     * 认证状态：0-未认证，1-已认证，2-认证失败
     */
    private Integer authStatus;

    /**
     * 认证状态文本
     */
    private String authStatusText;

    /**
     * 店铺名称
     */
    private String shopName;

    /**
     * 店铺Logo
     */
    private String shopLogo;

    /**
     * 店铺ID。
     */
    private Long shopId;

    /**
     * 店铺单独配置基数；为空表示跟随全局。
     */
    private Integer baseVisitCount;

    private Integer effectiveBaseVisitCount;
    private Long realVisitCount;
    private Long currentPopularity;
    private Boolean followsGlobalBase;

    /**
     * 自营余额（分）
     */
    private Long selfBalance;

    /**
     * 佣金余额（分）
     */
    private Long commissionBalance;

    /**
     * 卡密数量
     */
    private Integer keyNum;

    private Integer SuperiorUserId;
    private String SuperiorUserName;


}
