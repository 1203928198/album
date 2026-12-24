package com.example.ht.consumer;

import com.example.ht.config.RabbitMQConfig;
import com.example.ht.shopstat.event.ShopReconcileMessage;
import com.example.ht.shopstat.service.ShopStatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 统计对账消费组（4.1/4.3/4.2）。
 *
 * <p>监听 {@code shop.reconcile.queue}，由受控并发容器拉取执行；默认 2 个消费者、
 * prefetch=8，均可通过 {@code shop-stat.reconcile.*} 配置调整。全量对账仅作兜底/补偿，
 * 低频错峰。消费端按 {@code idempotencyKey} 幂等去重（Redis SETNX），可重复消费；
 * 执行失败抛出异常使消息进 DLQ 告警。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShopStatReconcileConsumer {

    private static final String RECONCILE_DONE_PREFIX = "shop:reconcile:done:";
    /** 幂等去重窗口：同时间桶的对账消息 12 小时内不重复执行。 */
    private static final long RECONCILE_DEDUP_TTL_MINUTES = 12 * 60L;

    private final ShopStatService shopStatService;
    private final StringRedisTemplate stringRedisTemplate;

    @RabbitListener(queues = RabbitMQConfig.RECONCILE_QUEUE, containerFactory = "reconcileContainerFactory")
    public void handleReconcile(ShopReconcileMessage message) {
        if (message == null || message.getBizType() == null) {
            log.warn("忽略未知对账消息: {}", message);
            return;
        }
        if (!tryAcquire(message.getIdempotencyKey())) {
            log.debug("对账消息重复消费已跳过，idempotencyKey={}", message.getIdempotencyKey());
            return;
        }
        try {
            if (ShopReconcileMessage.BIZ_SHOP_STAT_REDIS.equals(message.getBizType())) {
                log.info("开始执行统计对账，idempotencyKey={}", message.getIdempotencyKey());
                shopStatService.syncAllToRedis();
                log.info("统计对账完成，idempotencyKey={}", message.getIdempotencyKey());
            } else if (ShopReconcileMessage.BIZ_SHOP_STAT_REBUILD.equals(message.getBizType())) {
                if (message.getUserId() == null) {
                    log.warn("重建消息缺少 userId，忽略: {}", message);
                    return;
                }
                log.info("开始单店铺统计重建，userId={}, idempotencyKey={}",
                        message.getUserId(), message.getIdempotencyKey());
                shopStatService.rebuildByUserId(message.getUserId());
                log.info("单店铺统计重建完成，userId={}", message.getUserId());
            } else {
                log.warn("忽略未知对账业务类型: {}", message.getBizType());
            }
        } catch (Exception e) {
            // 抛出异常进 DLQ 告警；由告警任务/运维处置
            log.error("对账消息消费失败，bizType={}, idempotencyKey={}",
                    message.getBizType(), message.getIdempotencyKey(), e);
            throw e;
        }
    }

    /**
     * 幂等去重：SETNX 幂等键，窗口内重复消息直接跳过；Redis 不可用时放行（对账幂等可重跑）。
     */
    private boolean tryAcquire(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isEmpty()) {
            return true;
        }
        try {
            Boolean ok = stringRedisTemplate.opsForValue()
                    .setIfAbsent(RECONCILE_DONE_PREFIX + idempotencyKey, "1",
                            Duration.ofMinutes(RECONCILE_DEDUP_TTL_MINUTES));
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            log.warn("对账幂等键写入失败，放行处理，key={}", idempotencyKey, e);
            return true;
        }
    }
}
