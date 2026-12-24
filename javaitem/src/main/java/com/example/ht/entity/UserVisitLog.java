package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户访问日志实体
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
@TableName("user_visit_log")
public class UserVisitLog implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID（未登录为NULL）
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 访问类型：1=浏览商品，2=浏览店铺，3=浏览动态
     */
    @TableField("visit_type")
    private Integer visitType;

    /**
     * 目标ID（商品ID、店铺ID、动态ID）
     */
    @TableField("target_id")
    private Long targetId;

    /**
     * 访问页面URL
     */
    @TableField("page_url")
    private String pageUrl;

    /**
     * 来源URL
     */
    @TableField("referrer_url")
    private String referrerUrl;

    /**
     * 设备类型
     */
    @TableField("device_type")
    private String deviceType;

    /**
     * IP地址
     */
    @TableField("ip_address")
    private String ipAddress;

    /**
     * 用户代理
     */
    @TableField("user_agent")
    private String userAgent;

    /**
     * 访问日期
     */
    @TableField("visit_date")
    private LocalDate visitDate;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;
}
