package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商订单DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class AgentOrderDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 订单ID
     */
    private Long id;

    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 代理商套餐ID
     */
    private Long packageId;

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 订单金额
     */
    private BigDecimal orderAmount;

    /**
     * 折扣金额
     */
    private BigDecimal discountAmount;

    /**
     * 实付金额
     */
    private BigDecimal actualAmount;

    /**
     * 支付方式
     */
    private String paymentMethod;

    /**
     * 支付方式文本
     */
    private String paymentMethodText;

    /**
     * 支付状态：0=未支付，1=已支付，2=已取消
     */
    private Integer paymentStatus;

    /**
     * 支付状态文本
     */
    private String paymentStatusText;

    /**
     * 支付时间
     */
    private LocalDateTime paymentTime;

    /**
     * 订单状态：0=待支付，1=已完成，2=已取消
     */
    private Integer orderStatus;

    /**
     * 订单状态文本
     */
    private String orderStatusText;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
