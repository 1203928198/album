package com.example.ht.payment.retry;

/**
 * 退避策略接口
 */
public interface BackoffStrategy {
    /**
     * 基于重试次数与配置，计算下一次最小等待分钟数的阈值
     * @param retryCount 已重试次数（可能为null/负数时按0处理）
     * @param minBackoff 最小退避分钟
     * @param maxBackoff 最大退避分钟
     * @return 建议的等待阈值（分钟）
     */
    int computeWaitMinutes(Integer retryCount, int minBackoff, int maxBackoff);

    /**
     * 策略名称（如：linear、exponential）
     */
    String name();
}

