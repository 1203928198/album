package com.example.ht.commission.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("commission_account_logs")
public class CommissionAccountLogs {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 下级用户ud
     */
    @TableField("xj_user_id")
    private Long XjUserId;

    /**
     * 下级购买的套餐id
     */
    @TableField("xj_package_id")
    private Long XjPackageId;

    /**
     * 下级购买的套餐名称
     */
    @TableField("xj_package_name")
    private String XjPackageName;

    /**
     * 分销的金额
     */
    @TableField("amount")
    private BigDecimal amount;

    /**
     * 乐观锁版本号
     */
    @Version
    @TableField("version")
    private Integer version;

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
