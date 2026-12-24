package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 商品定时上下架任务（sys_product_schedule）
 *
 * <p>50.1-7 新增模型：商家端"批量设定定时上/下架"写入待执行记录，
 * 由 ProductScheduleScanTask 扫描到点执行（复用既有批量上/下架逻辑）。</p>
 *
 * <p>表结构由迁移脚本 V20260904__create_sys_product_schedule.sql 提供（人工执行）。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Data
@TableName("sys_product_schedule")
public class ProductSchedule implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 动作：定时上架 */
    public static final int ACTION_PUBLISH = 1;

    /** 动作：定时下架 */
    public static final int ACTION_UNPUBLISH = 2;
    /** Change access to public without changing published/unpublished status. */
    public static final int ACTION_MAKE_PUBLIC = 3;

    /** 状态：待执行 */
    public static final int STATUS_PENDING = 0;

    /** 状态：执行中（任务认领后置位，防多实例重复执行） */
    public static final int STATUS_RUNNING = 1;

    /** 状态：已执行（成功或已尽力执行，失败原因记 fail_reason） */
    public static final int STATUS_DONE = 2;

    /** 状态：已取消 */
    public static final int STATUS_CANCELED = 3;

    /** 主键 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 商品ID */
    @TableField("product_id")
    private Long productId;

    /** 操作商家ID（商品属主） */
    @TableField("user_id")
    private Long userId;

    /** 定时动作：1-上架，2-下架 */
    @TableField("action")
    private Integer action;

    /** 计划执行时间 */
    @TableField("execute_time")
    private LocalDateTime executeTime;

    /** 状态：0-待执行，1-执行中，2-已执行，3-已取消 */
    @TableField("status")
    private Integer status;

    /** 失败原因（尽力执行但失败时记录） */
    @TableField("fail_reason")
    private String failReason;

    /** 实际执行时间 */
    @TableField("executed_time")
    private LocalDateTime executedTime;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
