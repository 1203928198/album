package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台商家信息DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminMerchantDTO {

    /**
     * 进件ID
     */
    private Long id;

    /**
     * 申请单号
     */
    private String applyNo;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户昵称
     */
    private String userNickname;

    /**
     * 商户类型
     */
    private String merchantType;

    /**
     * 商户名称
     */
    private String merchantName;

    /**
     * 商户简称
     */
    private String shortName;

    /**
     * 商户类别码
     */
    private String mcc;

    /**
     * 省份
     */
    private String province;

    /**
     * 城市
     */
    private String city;

    /**
     * 区县
     */
    private String district;

    /**
     * 详细地址
     */
    private String address;

    /**
     * 完整地址
     */
    private String fullAddress;

    /**
     * 状态
     */
    private String status;

    /**
     * 状态文本
     */
    private String statusText;

    /**
     * 渠道掩码
     */
    private Integer channelMask;

    /**
     * 拒绝原因
     */
    private String rejectReason;

    /**
     * 创建时间
     */
    private String createTime;

    /**
     * 更新时间
     */
    private String updateTime;
}