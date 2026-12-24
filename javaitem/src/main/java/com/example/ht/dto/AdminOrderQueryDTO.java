package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台订单查询DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminOrderQueryDTO {

    /**
     * 关键词搜索（订单号、商品名称、买家昵称、卖家昵称）
     */
    private String keyword;

    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 买家ID
     */
    private Long buyerId;

    /**
     * 卖家ID
     */
    private Long sellerId;

    /**
     * 商品ID
     */
    private Long productId;

    /**
     * 订单状态：0-待付款，1-待发货，2-待收货，3-已完成，4-已取消
     */
    private Integer orderStatus;

    /**
     * 支付状态：0-未支付，1-已支付，2-已退款
     */
    private Integer payStatus;

    /**
     * 金额范围-最低金额
     */
    private String minAmount;

    /**
     * 金额范围-最高金额
     */
    private String maxAmount;

    /**
     * 创建开始时间
     */
    private String startTime;

    /**
     * 创建结束时间
     */
    private String endTime;

    /**
     * 页码
     */
    private Integer page = 1;

    /**
     * 每页大小
     */
    private Integer size = 20;

    /**
     * 排序字段
     */
    private String sortField = "create_time";

    /**
     * 排序方向：asc, desc
     */
    private String sortDirection = "desc";
}