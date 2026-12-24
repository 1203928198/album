package com.example.ht.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 支付渠道配置实体类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@TableName("payment_channel_config")
public class PaymentChannelConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 渠道编码：WECHAT_MP,ALIPAY_MP等
     */
    private String channelCode;

    /**
     * 渠道名称
     */
    private String channelName;

    /**
     * 商户号
     */
    private String merchantNo;

    /**
     * 应用ID
     */
    private String appId;

    /**
     * 服务号应用ID（用于微信服务号支付场景）
     * @author Claude
     * @since 2026-05-15
     */
    private String serviceAppId;

    /**
     * 应用密钥
     */
    private String appSecret;

    /**
     * 私钥
     */
    private String privateKey;

    /**
     * 公钥
     */
    private String publicKey;

    /**
     * 签名方式
     */
    private String signType;

    /**
     * 是否启用：0-禁用，1-启用
     */
    private Integer isEnabled;

    /**
     * 回调地址
     * @update BlackJack 2026-01-13 新增回调地址字段
     */
    private String notifyUrl;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 支持的支付方式，逗号分隔：wechat,alipay,unionpay,bankcard
     * @author Claude
     * @since 2026-01-31
     */
    private String supportedPayments;
}