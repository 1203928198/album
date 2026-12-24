package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户访问统计实体
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
@TableName("user_visit_stats")
public class UserVisitStats implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 统计日期
     */
    @TableField("stat_date")
    private LocalDate statDate;

    /**
     * 访问人数（UV）
     */
    @TableField("visit_user_count")
    private Integer visitUserCount;

    /**
     * 访问次数（PV）
     */
    @TableField("visit_count")
    private Integer visitCount;

    /**
     * 新用户数
     */
    @TableField("new_user_count")
    private Integer newUserCount;

    /**
     * 平均访问时长（秒）
     */
    @TableField("avg_visit_duration")
    private Integer avgVisitDuration;

    /**
     * 跳出率
     */
    @TableField("bounce_rate")
    private BigDecimal bounceRate;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
