package com.example.ht.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 支付回调记录实体类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@TableName("payment_callback")
public class PaymentCallback {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 支付订单号
     */
    private String payOrderNo;

    /**
     * 回调类型：PAY_SUCCESS,PAY_FAIL,REFUND_SUCCESS等
     */
    private String callbackType;

    /**
     * 支付渠道：WECHAT,ALIPAY等
     */
    private String channel;

    /**
     * 第三方支付流水号
     */
    private String thirdPayNo;

    /**
     * 回调原始数据
     */
    private String callbackData;

    /**
     * 回调签名
     */
    private String signature;

    /**
     * 验签结果：0-未验证，1-验证成功，2-验证失败
     */
    private Integer verifyResult;

    /**
     * 处理结果：0-未处理，1-处理成功，2-处理失败
     */
    private Integer processResult;

    /**
     * 处理结果消息
     */
    private String processMsg;

    /**
     * 回调来源IP
     */
    private String clientIp;

    /**
     * User-Agent
     */
    private String userAgent;

    /**
     * 重试次数
     */
    private Integer retryCount;

    /**
     * 最后重试时间
     */
    private LocalDateTime lastRetryTime;

    /**
     * 是否进入死信（不再重试）
     */
    private Integer dead;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}