package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商订单实体
 *
 * @author ht
 * @since 2025-12-01
 */
@Data
@TableName("agent_order")
public class AgentOrder implements Serializable {
    private static final long serialVersionUID = 1L;

    // 订单状态常量
    public static final int STATUS_PENDING_PAYMENT = 0;
    public static final int STATUS_COMPLETED = 1;
    public static final int STATUS_CANCELLED = 2;

    // 支付状态常量
    public static final int PAYMENT_STATUS_PENDING = 0;
    public static final int PAYMENT_STATUS_PAID = 1;
    public static final int PAYMENT_STATUS_CANCELLED = 2;

    // 支付方式常量
    public static final int PAYMENT_METHOD_WECHAT = 1;
    public static final int PAYMENT_METHOD_ALIPAY = 2;
    public static final int PAYMENT_METHOD_BALANCE = 3;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 订单号
     */
    @TableField("order_no")
    private String orderNo;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 代理商套餐ID
     */
    @TableField("package_id")
    private Long packageId;

    /**
     * 套餐名称
     */
    @TableField("package_name")
    private String packageName;

    /**
     * 订单金额
     */
    @TableField("order_amount")
    private BigDecimal orderAmount;

    /**
     * 折扣金额
     */
    @TableField("discount_amount")
    private BigDecimal discountAmount;

    /**
     * 实付金额
     */
    @TableField("actual_amount")
    private BigDecimal actualAmount;

    /**
     * 支付方式：1=微信，2=支付宝，3=余额
     */
    @TableField("payment_method")
    private Integer paymentMethod;

    /**
     * 支付状态：0=待支付，1=已支付，2=已取消
     */
    @TableField("payment_status")
    private Integer paymentStatus;

    /**
     * 支付时间
     */
    @TableField("payment_time")
    private LocalDateTime paymentTime;

    /**
     * 订单状态：0=待支付，1=已完成，2=已取消
     */
    @TableField("order_status")
    private Integer orderStatus;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 逻辑删除：0=未删除，1=已删除
     */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
