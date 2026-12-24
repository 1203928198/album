package com.example.ht.shopstat.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 店铺访问事件（RabbitMQ 消息体）。
 *
 * <p>请求路径只写 Redis 原子计数，本事件投递到 {@code shop.visit.queue}，
 * 由批量消费端将明细降频落库到 {@code user_visit_log}（保留管理后台/用户统计的数据源），
 * 同时削峰填谷、错峰写库。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShopVisitEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 店铺ID（shop_info.id） */
    private Long shopId;

    /** 店主用户ID（shop_info.user_id） */
    private Long shopUserId;

    /** 访问者用户ID（未登录为 null） */
    private Long visitorUserId;

    /** 访问页面URL */
    private String pageUrl;

    /** 来源URL */
    private String referrerUrl;

    /** 设备类型 */
    private String deviceType;

    /** User-Agent */
    private String userAgent;

    /** IP地址 */
    private String ipAddress;

    /** 访问时间 */
    private LocalDateTime visitTime;
}
