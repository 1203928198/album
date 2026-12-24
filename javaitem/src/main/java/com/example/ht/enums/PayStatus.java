package com.example.ht.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PayStatus {

    // 1-待支付，2-支付成功，3-支付失败，4-已退款，5-退款失败
    WAIT_PAY(1, "待支付"),
    PAY_SUCCESS(2, "支付成功"),
    PAY_FAIL(3, "支付失败"),
    REFUND(4, "已退款"),
    REFUND_FAIL(5, "退款失败")
    ;

    private final Integer code;
    private final String message;

}
