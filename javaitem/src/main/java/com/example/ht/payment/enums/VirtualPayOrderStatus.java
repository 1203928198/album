package com.example.ht.payment.enums;


public enum VirtualPayOrderStatus {
    INIT(0, "订单初始化"),
    CREATED(1, "订单已创建"),
    PAID(2, "订单已支付"),
    DELIVERING(3, "订单配送中"),
    DELIVERED(4, "订单已配送"),
    REFUNDED(5, "订单已退款"),
    CLOSED(6, "订单已关闭"),
    REFUND_FAILED(7, "订单退款失败"),
    USER_REFUNDED(8, "用户退款完成"),
    RECYCLED_AD(9, "回收广告完成"),
    RECYCLED_AD_FAILED(10, "分账回退完成");

    private final Integer code;
    private final String desc;

    VirtualPayOrderStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static VirtualPayOrderStatus fromCode(Integer code) {
        for (VirtualPayOrderStatus status : VirtualPayOrderStatus.values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }

}
