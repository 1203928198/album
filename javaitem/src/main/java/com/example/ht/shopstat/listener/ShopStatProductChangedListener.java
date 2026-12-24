package com.example.ht.shopstat.listener;

import com.example.ht.config.RabbitMQConfig;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.shopstat.event.ShopReconcileMessage;
import com.example.ht.shopstat.event.ShopStatIncrementMessage;
import com.example.ht.shopstat.event.ShopStatProductBatchChangedEvent;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.example.ht.shopstat.event.ShopStatUserRebuildEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 商品主事务成功后把统计增量投递 MQ（削峰），消费端异步更新统计，避免业务回滚时污染统计。
 *
 * <p>主路径所有商品写点仍以 Spring 事件发布（{@code publishShopStatChange} 等），
 * 本监听器统一在 AFTER_COMMIT 后转投 RabbitMQ：增量消息走 {@code shop.stat.inc.queue}
 * （独立消费工厂，失败进 DLQ），重建消息走 {@code shop.reconcile.queue}（严格限流 + DLQ）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShopStatProductChangedListener {

    private final RabbitTemplate rabbitTemplate;
    /** MQ 不可用时降级直跑（与 reconcileDrift 的降级策略一致），避免统计增量静默丢失。 */
    private final ShopStatService shopStatService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handle(ShopStatProductChangedEvent event) {
        try {
            ShopStatIncrementMessage message = ShopStatIncrementMessage.builder()
                    .messageId(UUID.randomUUID().toString())
                    .userId(event.getUserId())
                    .batch(false)
                    .productId(event.getProductId())
                    .productDelta(event.getProductDelta())
                    .onSaleDelta(event.getOnSaleDelta())
                    .dynamicActive(event.isDynamicActive())
                    .build();
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.STAT_INC_EXCHANGE, RabbitMQConfig.STAT_INC_ROUTING_KEY, message);
        } catch (Exception e) {
            // 商品主流程已经成功，不阻断主流程。原先只记日志、等「小时校验/每日兜底」补回，
            // 但该兜底 reconcileDrift 在无从库时开头直接 return（整体跳过），消息一丢就永久丢失。
            // 因此这里降级为同步直跑（与 reconcileDrift 的降级策略一致），保证统计最终被更新。
            log.error("商品统计增量消息投递失败，userId={}, productId={}，降级为同步直跑",
                    event.getUserId(), event.getProductId(), e);
            try {
                shopStatService.applyProductDeltaByUserId(event.getUserId(), event.getProductDelta(),
                        event.getOnSaleDelta(), event.getProductId(), event.isDynamicActive());
            } catch (Exception ex) {
                log.error("统计增量同步直跑兜底失败，userId={}（将由每日对账/重建修复）", event.getUserId(), ex);
            }
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleBatch(ShopStatProductBatchChangedEvent event) {
        try {
            ShopStatIncrementMessage message = ShopStatIncrementMessage.builder()
                    .messageId(UUID.randomUUID().toString())
                    .userId(event.getUserId())
                    .batch(true)
                    .productIds(event.getProductIds())
                    .productDelta(event.getProductDelta())
                    .onSaleDelta(event.getOnSaleDelta())
                    .dynamicActive(event.isDynamicActive())
                    .build();
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.STAT_INC_EXCHANGE, RabbitMQConfig.STAT_INC_ROUTING_KEY, message);
        } catch (Exception e) {
            log.error("批量商品统计增量消息投递失败，userId={}, productCount={}，降级为同步直跑",
                    event.getUserId(),
                    event.getProductIds() == null ? 0 : event.getProductIds().size(),
                    e);
            try {
                shopStatService.applyProductBatchDeltaByUserId(event.getUserId(), event.getProductDelta(),
                        event.getOnSaleDelta(), event.getProductIds(), event.isDynamicActive());
            } catch (Exception ex) {
                log.error("批量统计增量同步直跑兜底失败，userId={}（将由每日对账/重建修复）", event.getUserId(), ex);
            }
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleUserRebuild(ShopStatUserRebuildEvent event) {
        try {
            ShopReconcileMessage message = ShopReconcileMessage.builder()
                    .bizType(ShopReconcileMessage.BIZ_SHOP_STAT_REBUILD)
                    .idempotencyKey("shop-stat-rebuild:" + event.getUserId() + ":" + UUID.randomUUID().toString())
                    .userId(event.getUserId())
                    .runAt(LocalDateTime.now())
                    .build();
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.RECONCILE_EXCHANGE, RabbitMQConfig.RECONCILE_ROUTING_KEY, message);
        } catch (Exception e) {
            log.error("店铺统计重建消息投递失败，userId={}，降级为同步直跑", event.getUserId(), e);
            try {
                shopStatService.rebuildByUserId(event.getUserId());
            } catch (Exception ex) {
                log.error("店铺统计重建同步直跑兜底失败，userId={}（将由每日对账修复）", event.getUserId(), ex);
            }
        }
    }
}
