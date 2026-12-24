package com.example.ht.consumer;

import com.example.ht.config.RabbitMQConfig;
import com.example.ht.shopstat.event.ShopStatIncrementMessage;
import com.example.ht.shopstat.service.ShopStatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 店铺统计增量消费端（商品增删改/迁移 → AFTER_COMMIT 投递 MQ → 本端更新统计）。
 *
 * <p>监听 {@code shop.stat.inc.queue}，按 {@code messageId} 幂等去重（Redis SETNX），
 * 防止 MQ 重投导致增量重复累加；消费失败抛出异常，由 {@code statIncContainerFactory}
 * reject 进 DLQ 告警，不无限 requeue。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShopStatIncrementConsumer {

    private static final String INC_DONE_PREFIX = "shop:stat:inc:done:";
    /** 幂等去重窗口：同 messageId 的重投 1 小时内不重复应用。 */
    private static final long INC_DEDUP_TTL_MINUTES = 60L;

    private final ShopStatService shopStatService;
    private final StringRedisTemplate stringRedisTemplate;

    @RabbitListener(queues = RabbitMQConfig.STAT_INC_QUEUE, containerFactory = "statIncContainerFactory")
    public void handleIncrement(ShopStatIncrementMessage message) {
        if (message == null || message.getUserId() == null) {
            log.warn("忽略无效增量消息: {}", message);
            return;
        }
        if (!tryAcquire(message.getMessageId())) {
            log.debug("增量消息重复消费已跳过，messageId={}", message.getMessageId());
            return;
        }
        try {
            if (message.isBatch()) {
                shopStatService.applyProductBatchDeltaByUserId(
                        message.getUserId(),
                        message.getProductDelta(),
                        message.getOnSaleDelta(),
                        message.getProductIds(),
                        message.isDynamicActive());
            } else {
                shopStatService.applyProductDeltaByUserId(
                        message.getUserId(),
                        message.getProductDelta(),
                        message.getOnSaleDelta(),
                        message.getProductId(),
                        message.isDynamicActive());
            }
        } catch (Exception e) {
            // 抛出异常 → reject 进 DLQ 告警；小时校验/每日兜底对账可兜底
            log.error("店铺统计增量消费失败，userId={}, productId={}, messageId={}",
                    message.getUserId(), message.getProductId(), message.getMessageId(), e);
            throw e;
        }
    }

    private boolean tryAcquire(String messageId) {
        if (messageId == null || messageId.isEmpty()) {
            return true;
        }
        try {
            Boolean ok = stringRedisTemplate.opsForValue()
                    .setIfAbsent(INC_DONE_PREFIX + messageId, "1",
                            Duration.ofMinutes(INC_DEDUP_TTL_MINUTES));
            return Boolean.TRUE.equals(ok);
        } catch (Exception e) {
            log.warn("增量幂等键写入失败，放行处理，messageId={}", messageId, e);
            return true;
        }
    }
}
