package com.example.ht.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 支付KYC记录表（建议新建表 payment_kyc_record）
 */
@Data
@TableName("payment_kyc_record")
public class PaymentKycRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String outOrderId;
    private String name;
    private String certType;
    private String certNo;
    private String mobile;
    private String channel; // HUIPU
    private String channelTransNo;
    private Integer status; // 0-待处理 1-通过 2-拒绝
    private String reason; // 拒绝原因/补充说明
    private String rawRespJson;
    private Integer retryCount;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

