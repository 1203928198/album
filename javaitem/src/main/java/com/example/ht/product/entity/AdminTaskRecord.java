package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * @ClassName AdminTaskRecord
 * @Description TODO
 * @Author xiaguqian
 * @Date 2026/4/6 12:19
 * @Version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("admin_task_record")
public class AdminTaskRecord {
    private static final long serialVersionUID = 1L;

    @TableField(value = "user_id")
    private Long userId;

    @TableField(value = "opr_date")
    private LocalDate oprDate;

    @TableField(value = "opr_type")
    private String oprType;

    @TableId(value = "task_id", type = IdType.ASSIGN_UUID)
    private String taskId;

    @TableField("task_url")
    private String taskUrl;

    @TableField("task_status")
    private String taskStatus;

    @TableField("album_id")
    private String albumId;

    @TableField("task_total")
    private Integer taskTotal;

    @TableField("processed_count")
    private Integer processedCount;

    @TableField("start_time")
    private LocalDateTime startTime;

    @TableField("end_time")
    private LocalDateTime endTime;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableField("latest_pro_date")
    private LocalDateTime latestProDate;
}
