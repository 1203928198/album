package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 代理商卡密库存实体
 *
 * @author ht
 * @since 2025-12-01
 */
@Data
@TableName("agent_card_inventory")
public class AgentCardInventory implements Serializable {
    private static final long serialVersionUID = 1L;

    // 状态常量
    public static final int STATUS_UNUSED = 0;
    public static final int STATUS_USED = 1;
    public static final int STATUS_GIFTED = 2;
    public static final int STATUS_EXPIRED = 3;

    // 来源类型常量
    public static final int SOURCE_TYPE_PACKAGE_GIFT = 1;
    public static final int SOURCE_TYPE_WHOLESALE = 2;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 代理商用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 会员套餐ID
     */
    @TableField("card_package_id")
    private Long cardPackageId;

    /**
     * 套餐名称
     */
    @TableField("package_name")
    private String packageName;

    /**
     * 卡密号
     */
    @TableField("card_no")
    private String cardNo;

    /**
     * 卡密密码
     */
    @TableField("card_password")
    private String cardPassword;

    /**
     * 来源类型：1=购买套餐赠送，2=批量购买
     */
    @TableField("source_type")
    private Integer sourceType;

    /**
     * 来源订单号
     */
    @TableField("source_order_no")
    private String sourceOrderNo;

    /**
     * 状态：0=未使用，1=已使用，2=已赠送，3=已过期
     */
    @TableField("status")
    private Integer status;

    /**
     * 批发折扣价
     */
    @TableField("discount_price")
    private BigDecimal discountPrice;

    /**
     * 原价
     */
    @TableField("original_price")
    private BigDecimal originalPrice;

    /**
     * 使用者用户ID
     */
    @TableField("used_by_user_id")
    private Long usedByUserId;

    /**
     * 使用时间
     */
    @TableField("used_time")
    private LocalDateTime usedTime;

    /**
     * 过期时间
     */
    @TableField("expire_time")
    private LocalDateTime expireTime;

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
