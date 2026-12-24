package com.example.ht.payment.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 支付回调重试相关配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "payment.callback.retry")
public class PaymentRetryProperties {
    /** 最大重试次数（达到阈值进入dead） */
    /** 最小退避分钟（基于 retry_count 的线性退避下限） */
    private int minBackoffMinutes = 1;
    /** 最大退避分钟（退避上限） */
    private int maxBackoffMinutes = 10;
    /** 退避策略：linear 或 exponential */
    private String strategy = "linear";

    private int maxTimes = 5;
    /** 每次任务重试的最大条数 */
    private int batchLimit = 50;
    /** 过期清理保留天数（dead=1或成功的回调超期清理） */
    private int cleanupRetentionDays = 7;
}

