package com.example.ht.dto;

import lombok.Data;

/**
 * 订单列表查询DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class OrderListQueryDTO {

    /**
     * 页码（从1开始）
     */
    private Integer page = 1;

    /**
     * 每页大小
     */
    private Integer size = 10;

    /**
     * 订单状态（可选）：0-待付款，1-待发货，2-待收货，3-已完成，4-已取消，5-退款中，6-已退款
     */
    private Integer orderStatus;

    /**
     * 多个订单状态（可选），逗号分隔，如 "5,6,7,8,9,10,11,12,13,14"
     */
    private String orderStatusList;

    /**
     * 查询类型：buyer-买家订单，seller-卖家订单
     */
    private String queryType = "buyer";

    /**
     * 订单号（可选）
     */
    private String orderNo;

    /**
     * 是否查询有退款记录的订单（退款中页签使用）
     * 当为true时，通过关联refund_order表查询所有曾经有过退款的订单
     */
    private Boolean hasRefund;

    /**
     * 是否包含权益订单（待发货页签使用）
     * 当为true时，除了查询orderStatus筛选的商品订单外，还包含所有权益订单(orderType!=1)
     */
    private Boolean includeRightsOrders;

    /**
     * 已发货页签：额外包含「自提完成」订单（order_status=3 且 delivery_type=pickup）
     */
    private Boolean includePickupCompleted;

    /**
     * 商品名称（可选）
     */
    private String productName;

    /**
     * 开始时间（可选）
     */
    private String startTime;

    /**
     * 结束时间（可选）
     */
    private String endTime;
}