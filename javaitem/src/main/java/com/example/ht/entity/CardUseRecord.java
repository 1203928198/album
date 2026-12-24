package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 卡密使用记录实体
 *
 * @author ht
 * @since 2025-12-01
 */
@Data
@TableName("card_use_record")
public class CardUseRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    // 使用类型常量
    public static final int USE_TYPE_SELF = 1;
    public static final int USE_TYPE_AGENT_GIFT = 2;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 卡密ID
     */
    @TableField("card_id")
    private Long cardId;

    /**
     * 卡密号
     */
    @TableField("card_no")
    private String cardNo;

    /**
     * 代理商用户ID
     */
    @TableField("agent_user_id")
    private Long agentUserId;

    /**
     * 使用者用户ID
     */
    @TableField("use_user_id")
    private Long useUserId;

    /**
     * 套餐ID
     */
    @TableField("package_id")
    private Long packageId;

    /**
     * 套餐名称
     */
    @TableField("package_name")
    private String packageName;

    /**
     * 开通天数
     */
    @TableField("duration_days")
    private Integer durationDays;

    /**
     * 使用类型：1=自己使用，2=代理商赠送
     */
    @TableField("use_type")
    private Integer useType;

    /**
     * 使用时间
     */
    @TableField(value = "use_time", fill = FieldFill.INSERT)
    private LocalDateTime useTime;

    /**
     * 到期时间
     */
    @TableField("expire_time")
    private LocalDateTime expireTime;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;
}
