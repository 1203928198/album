package com.example.ht.enums;

/**
 * 充值状态枚举
 */
public enum RechargeStatus {
    PENDING(1),      // 待支付
    PROCESSING(2),   // 支付中
    SUCCESS(3),      // 支付成功
    FAILED(4),       // 支付失败
    CANCELLED(6);    // 已取消

    private final int code;

    RechargeStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }
}