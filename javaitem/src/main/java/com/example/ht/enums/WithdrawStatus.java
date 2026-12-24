package com.example.ht.enums;

/**
 * 提现状态枚举
 * - 对齐代码中的 WithdrawRecord.STATUS_* 取值
 */
public enum WithdrawStatus {
    PENDING(1),       // 申请中
    APPROVED(2),      // 审核通过
    REJECTED(3),      // 审核拒绝
    TRANSFERRING(4),  // 打款中
    COMPLETED(5),     // 已完成
    CANCELLED(6);     // 已取消

    private final int code;

    WithdrawStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }
}