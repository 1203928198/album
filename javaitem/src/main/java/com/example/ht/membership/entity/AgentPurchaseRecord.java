package com.example.ht.membership.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商购买记录实体类
 * 记录代理商资格购买和批发购买卡密的订单
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@TableName("agent_purchase_record")
public class AgentPurchaseRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 购买类型：购买代理商资格 */
    public static final int PURCHASE_TYPE_AGENT = 1;
    /** 购买类型：批发购买卡密 */
    public static final int PURCHASE_TYPE_WHOLESALE = 2;

    /** 支付状态：待支付 */
    public static final int PAY_STATUS_PENDING = 0;
    /** 支付状态：已支付 */
    public static final int PAY_STATUS_PAID = 1;
    /** 支付状态：已取消 */
    public static final int PAY_STATUS_CANCELLED = 2;

    /**
     * 记录ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 订单号
     */
    @TableField("order_no")
    private String orderNo;

    /**
     * 用户ID（关联sys_user.id）
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 购买类型：1-购买代理商资格，2-批发购买卡密
     */
    @TableField("purchase_type")
    private Integer purchaseType;

    /**
     * 代理商套餐ID（购买代理商资格时使用，关联admin_package_card.id）
     */
    @TableField("agent_package_id")
    private Long agentPackageId;

    /**
     * 会员套餐ID（批发购买卡密时使用，关联admin_package.id）
     */
    @TableField("membership_package_id")
    private Long membershipPackageId;

    /**
     * 购买数量（批发购买卡密时使用）
     */
    @TableField("quantity")
    private Integer quantity;

    /**
     * 单价
     */
    @TableField("unit_price")
    private BigDecimal unitPrice;

    /**
     * 总金额
     */
    @TableField("total_amount")
    private BigDecimal totalAmount;

    /**
     * 折扣率（批发购买时使用，如0.85表示8.5折）
     */
    @TableField("discount_rate")
    private BigDecimal discountRate;

    /**
     * 支付状态：0-待支付，1-已支付，2-已取消
     */
    @TableField("pay_status")
    private Integer payStatus;

    /**
     * 支付时间
     */
    @TableField("pay_time")
    private LocalDateTime payTime;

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
}
