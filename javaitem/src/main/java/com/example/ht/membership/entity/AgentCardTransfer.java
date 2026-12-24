package com.example.ht.membership.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商卡密赠送记录
 */
@Data
@TableName("agent_card_transfer")
public class AgentCardTransfer implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_COMPLETED = 1;
    public static final int STATUS_CANCELLED = 2;

    public static final int PAY_WECHAT = 1;
    public static final int PAY_COMMISSION = 2;
    public static final int PAY_FREE = 3;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("order_no")
    private String orderNo;

    @TableField("agent_user_id")
    private Long agentUserId;

    @TableField("target_user_id")
    private Long targetUserId;

    @TableField("card_secret_id")
    private Integer cardSecretId;

    @TableField("card_type")
    private Integer cardType;

    @TableField("package_id")
    private Long packageId;

    @TableField("package_name")
    private String packageName;

    @TableField("payment_method")
    private Integer paymentMethod;

    @TableField("payment_amount")
    private BigDecimal paymentAmount;

    @TableField("status")
    private Integer status;

    @TableField("remark")
    private String remark;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
