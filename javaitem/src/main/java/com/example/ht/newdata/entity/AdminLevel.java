package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 等级规则表
 */
@Data
@TableName("admin_level")
public class AdminLevel implements Serializable {
    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 等级名称（如：铜牌代理、黄金会员） */
    @TableField("level_name")
    private String levelName;

    /** 佣金比例（百分比，如15.00=15%） */
    @TableField("commission_ratio")
    private BigDecimal commissionRatio;

    /** 最低销售额（达到此金额可升级/维持等级） */
    @TableField("min_sales")
    private BigDecimal minSales;

    /** 申请要求（文本描述，如资质、审核条件等） */
    @TableField("application_requirements")
    private String applicationRequirements;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}