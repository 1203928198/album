package com.example.ht.payment.retry;

/**
 * 指数退避：min(2^(max(retryCount-1,0)) * minBackoff, maxBackoff)
 */
public class ExponentialBackoffStrategy implements BackoffStrategy {
    @Override
    public int computeWaitMinutes(Integer retryCount, int minBackoff, int maxBackoff) {
        int rc = retryCount == null || retryCount < 0 ? 0 : retryCount;
        int pow = rc <= 0 ? 1 : (int) Math.pow(2, rc - 1);
        long v = (long) pow * (long) minBackoff;
        if (v > Integer.MAX_VALUE) {
            v = Integer.MAX_VALUE;
        }
        return (int) Math.min(v, maxBackoff);
    }

    @Override
    public String name() { return "exponential"; }
}

