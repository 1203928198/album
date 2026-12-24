package com.example.ht.enums;

import lombok.Getter;

/**
 * 订单状态枚举
 * 参考业界主流电商平台（闲鱼、淘宝等）的订单状态设计
 *
 * @author ysg
 * @date 2025-11-30
 */
@Getter
public enum OrderStatus {

    // ========== 基础流程 ==========
    /**
     * 0 - 待付款：订单已创建，等待买家付款
     */
    PENDING_PAYMENT(0, "待付款", "等待买家付款"),

    /**
     * 1 - 待发货：买家已付款，等待卖家发货
     */
    PENDING_SHIPMENT(1, "待发货", "等待卖家发货"),

    /**
     * 2 - 待收货：卖家已发货，等待买家确认收货
     */
    PENDING_RECEIPT(2, "待收货", "等待买家确认收货"),

    /**
     * 3 - 已完成：交易成功，订单完成
     */
    COMPLETED(3, "已完成", "交易成功"),

    /**
     * 4 - 已取消：订单已取消（买家主动取消或超时自动取消）
     */
    CANCELLED(4, "已取消", "订单已取消"),

    // ========== 售后流程 ==========
    /**
     * 5 - 退款申请中：买家申请退款，等待卖家处理
     */
    REFUND_REQUESTED(5, "退款申请中", "买家申请退款，等待卖家处理"),

    /**
     * 6 - 退款中：卖家同意退款，退款处理中
     */
    REFUNDING(6, "退款中", "卖家同意退款，退款处理中"),

    /**
     * 7 - 已退款：退款成功
     */
    REFUNDED(7, "已退款", "退款成功"),

    /**
     * 8 - 退货申请中：买家申请退货，等待卖家处理
     */
    RETURN_REQUESTED(8, "退货申请中", "买家申请退货，等待卖家处理"),

    /**
     * 9 - 退货中：卖家同意退货，等待买家退货
     */
    RETURNING(9, "退货中", "卖家同意退货，等待买家退货"),

    /**
     * 10 - 退货退款中：卖家确认收货，退款处理中
     */
    RETURN_REFUNDING(10, "退货退款中", "卖家确认收货，退款处理中"),

    /**
     * 11 - 退货完成：退货退款成功
     */
    RETURN_COMPLETED(11, "退货完成", "退货退款成功"),

    // ========== 平台介入 ==========
    /**
     * 12 - 平台介入中：平台客服介入处理纠纷
     */
    PLATFORM_INTERVENTION(12, "平台介入中", "平台客服介入处理"),

    /**
     * 13 - 平台判决中：平台正在判决
     */
    PLATFORM_JUDGING(13, "平台判决中", "平台正在判决"),

    /**
     * 14 - 平台判决完成：平台已做出判决
     */
    PLATFORM_JUDGED(14, "平台判决完成", "平台已做出判决"),

    // ========== 异常状态 ==========
    /**
     * 15 - 交易关闭：交易异常关闭（平台强制关闭等）
     */
    CLOSED(15, "交易关闭", "交易异常关闭"),

    /**
     * 16 - 超时取消：超时自动取消
     */
    TIMEOUT_CANCELLED(16, "超时取消", "超时自动取消"),

    /**
     * 17 - 部分退款：部分退款完成，买家可继续申请售后
     */
    PARTIAL_REFUNDED(17, "部分退款", "部分退款完成"),

    // ========== 向后兼容别名（废弃但保留） ==========
    /**
     * @deprecated 使用 PENDING_PAYMENT 替代
     */
    @Deprecated
    WAIT_PAY(0, "待付款", "等待买家付款"),

    /**
     * @deprecated 使用 PENDING_SHIPMENT 替代
     */
    @Deprecated
    WAIT_SHIP(1, "待发货", "等待卖家发货"),

    /**
     * @deprecated 使用 PENDING_RECEIPT 替代
     */
    @Deprecated
    WAIT_RECEIVE(2, "待收货", "等待买家确认收货"),

    /**
     * @deprecated 使用 RETURNING 替代
     */
    @Deprecated
    WAIT_BUYER_RETURN(9, "退货中", "卖家同意退货，等待买家退货"),

    /**
     * @deprecated 使用 CANCELLED 替代
     */
    @Deprecated
    CANCELED(4, "已取消", "订单已取消"),

    /**
     * @deprecated 使用 PENDING_SHIPMENT 替代
     */
    @Deprecated
    PAYED(1, "待发货", "等待卖家发货"),

    /**
     * @deprecated 使用 CANCELLED 替代
     */
    @Deprecated
    PAY_FAIL(4, "已取消", "订单已取消"),

    /**
     * @deprecated 使用 RETURN_REQUESTED 替代
     */
    @Deprecated
    WAIT_SELLER_CONFIRM(8, "退货申请中", "买家申请退货，等待卖家处理");

    /**
     * 状态码
     */
    private final int code;

    /**
     * 状态名称
     */
    private final String name;

    /**
     * 状态描述
     */
    private final String description;

    OrderStatus(int code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }

    /**
     * 根据状态码获取枚举
     *
     * @param code 状态码
     * @return OrderStatus枚举，未找到返回null
     */
    public static OrderStatus fromCode(int code) {
        for (OrderStatus status : OrderStatus.values()) {
            if (status.code == code) {
                return status;
            }
        }
        return null;
    }

    /**
     * 根据状态码获取状态描述信息
     *
     * @param code 状态码
     * @return 状态描述，未找到返回"未知状态"
     */
    public static String getMessageByCode(Integer code) {
        if (code == null) {
            return "未知状态";
        }
        OrderStatus status = fromCode(code);
        return status != null ? status.getName() : "未知状态";
    }

    /**
     * 判断是否是售后相关状态
     *
     * @return true-售后状态, false-非售后状态
     */
    public boolean isAfterSalesStatus() {
        return code >= REFUND_REQUESTED.code && code <= RETURN_COMPLETED.code;
    }

    /**
     * 判断是否是平台介入相关状态
     *
     * @return true-平台介入状态, false-非平台介入状态
     */
    public boolean isInterventionStatus() {
        return code >= PLATFORM_INTERVENTION.code && code <= PLATFORM_JUDGED.code;
    }

    /**
     * 判断是否是终态（不可再流转）
     *
     * @return true-终态, false-非终态
     */
    public boolean isFinalStatus() {
        return this == COMPLETED ||
               this == CANCELLED ||
               this == REFUNDED ||
               this == RETURN_COMPLETED ||
               this == PLATFORM_JUDGED ||
               this == CLOSED ||
               this == TIMEOUT_CANCELLED;
    }
}
