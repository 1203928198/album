package com.example.ht.payment.enums;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 支付状态枚举
 * 
 * @author ht
 */
public enum PaymentStatus {
    
    PENDING(1, "待支付"),
    PROCESSING(2, "支付中"),
    SUCCESS(3, "支付成功"),
    FAILED(4, "支付失败"),
    CLOSED(5, "已关闭"),
    REFUNDED(6, "已退款"),
    REFUND_FAILED(7, "退款失败");
    
    private final int code;
    private final String description;
    
    PaymentStatus(int code, String description) {
        this.code = code;
        this.description = description;
    }
    
    public int getCode() {
        return code;
    }
    
    public String getDescription() {
        return description;
    }
    
    /**
     * 根据状态码获取枚举
     */
    public static PaymentStatus fromCode(int code) {
        for (PaymentStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("无效的支付状态码: " + code);
    }
    
    /**
     * 检查是否可以转换到目标状态
     */
    public boolean canTransitionTo(PaymentStatus targetStatus) {
        switch (this) {
            case PENDING:
                return targetStatus == PROCESSING || targetStatus == FAILED || targetStatus == CLOSED;
            case PROCESSING:
                return targetStatus == SUCCESS || targetStatus == FAILED || targetStatus == CLOSED;
            case SUCCESS:
                return targetStatus == REFUNDED;
            case FAILED:
            case CLOSED:
            case REFUNDED:
                return false; // 终态不能再转换
            default:
                return false;
        }
    }
    
    /**
     * 获取可转换的目标状态列表
     */
    public Set<PaymentStatus> getValidTransitions() {
        return Arrays.stream(values())
                .filter(this::canTransitionTo)
                .collect(Collectors.toSet());
    }
    
    /**
     * 是否为终态
     */
    public boolean isFinalStatus() {
        return this == SUCCESS || this == FAILED || this == CLOSED || this == REFUNDED;
    }
    
    /**
     * 是否可以发起退款
     */
    public boolean canRefund() {
        return this == SUCCESS;
    }
    
    /**
     * 是否可以关闭订单
     */
    public boolean canClose() {
        return this == PENDING || this == PROCESSING;
    }
}