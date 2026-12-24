package com.example.ht.shopstat.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 统计对账消息（RabbitMQ 消息体，4.1/4.3）。
 *
 * <p>对账不再由定时任务全量直跑 DB：定时扫描作为生产者投递本消息到
 * {@code shop.reconcile.queue}，消费组按可控速率执行对账；消费端以
 * {@code idempotencyKey} 幂等去重，失败进 DLQ 告警，消费进度可观测可重放。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShopReconcileMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 统计对账业务类型（当前仅 Redis↔shop_stat 全量校验兜底）。 */
    public static final String BIZ_SHOP_STAT_REDIS = "SHOP_STAT_REDIS";

    /** 单店铺统计精确重建（小时校验/每日兜底发现漂移后投递，消费端走从库分页重建）。 */
    public static final String BIZ_SHOP_STAT_REBUILD = "SHOP_STAT_REBUILD";

    /** 业务类型。 */
    private String bizType;

    /** 幂等键：业务类型 + 时间桶，同桶重复消费直接跳过。 */
    private String idempotencyKey;

    /** 重建目标店铺的 userId（BIZ_SHOP_STAT_REBUILD 必填）。 */
    private Long userId;

    /** 触发时间（用于日志与排障）。 */
    private LocalDateTime runAt;
}
