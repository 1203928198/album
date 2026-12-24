package com.example.ht.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 退款查询条件DTO
 *
 * @author system
 * @date 2026-02-09
 */
@Data
public class RefundQueryDTO {

    /**
     * 页码
     */
    private Integer page = 1;

    /**
     * 每页大小
     */
    private Integer pageSize = 10;

    /**
     * 退款单号
     */
    private String refundNo;

    /**
     * 业务订单号
     */
    private String bizOrderNo;

    /**
     * 买家ID
     */
    private Long userId;

    /**
     * 卖家ID
     */
    private Long sellerId;

    /**
     * 退款状态: 1-申请中, 2-退款中, 3-退款成功, 4-退款失败, 5-已关闭
     */
    private Integer refundStatus;

    /**
     * 退款类型: 1-仅退款, 2-退货退款
     */
    private Integer refundType;

    /**
     * 开始时间
     */
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;
}
