package com.example.ht.payment.retry;

/**
 * 线性退避：min(retryCount + minBackoff, maxBackoff)
 */
public class LinearBackoffStrategy implements BackoffStrategy {
    @Override
    public int computeWaitMinutes(Integer retryCount, int minBackoff, int maxBackoff) {
        int rc = retryCount == null || retryCount < 0 ? 0 : retryCount;
        int v = rc + minBackoff;
        return Math.min(v, maxBackoff);
    }

    @Override
    public String name() { return "linear"; }
}

