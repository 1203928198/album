package com.example.ht.canal;

import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.shopstat.service.ShopStatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import top.javatool.canal.client.annotation.CanalTable;
import top.javatool.canal.client.handler.EntryHandler;

import java.util.concurrent.RejectedExecutionException;

/**
 * sys_product 表 Canal 监听器
 *
 * <p>监听 sys_product 表的 binlog 变更：
 * <ul>
 *     <li>insert：新增商品同步到 ES</li>
 *     <li>update：商品更新后重新同步到 ES；若被逻辑删除（deleted=1）则从 ES 移除</li>
 *     <li>delete：商品从 ES 移除</li>
 * </ul>
 *
 * <p>canal 客户端单线程顺序消费 binlog，handler 内任何耗时/重试都会阻塞后续事件。
 * 因此本类只做校验并立即提交到 {@link CanalEsSyncService} 异步执行：重试发生在异步
 * 线程，重试耗尽进入死信队列（Redis）由定时任务捞起重试，不再阻塞 canal 消费线程
 * （最终兜底可借助 /product/es-sync/* 全量/增量同步接口）。
 */
@Slf4j
@Component
@CanalTable("sys_product")
@ConditionalOnProperty(prefix = "feature.canal", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class ProductCanalHandler implements EntryHandler<CanalProduct> {

    private final CanalEsSyncService canalEsSyncService;
    private final CanalEsDeadLetterQueue deadLetterQueue;
    private final ElasticsearchConfig elasticsearchConfig;
    private final StringRedisTemplate redisTemplate;
    private final CanalEsSyncMetrics metrics;

    /** 店铺统计服务：required=false，避免统计模块被裁剪时影响商品 ES 同步链路。 */
    @Autowired(required = false)
    private ShopStatService shopStatService;

    @Override
    public void insert(CanalProduct product) {
        // sys_product 变更统计兜底：外部写入（独立同步进程 / 直接 SQL）不发统计事件，
        // 这里只把店主 userId 入 Redis 脏集合，由 ShopStatReconcileTask 去抖后精确重建。
        queueShopStatRebuild(product == null ? null : product.getCreateUserId());
        if (!esEnabled()) {
            return;
        }
        if (product == null || product.getId() == null) {
            log.warn("[Canal] 收到 sys_product insert 事件但缺少主键，忽略: {}", product);
            return;
        }
        log.info("[Canal] 商品新增事件: id={}", product.getId());
        submitOrDeadLetter(CanalEsOperation.PRODUCT_SYNC, product.getId(), product.getSourceType());
        // 清除该用户的供应商缓存
        clearSupplierCache(product.getCreateUserId());
    }

    @Override
    public void update(CanalProduct before, CanalProduct after) {
        queueShopStatRebuild(after != null ? after.getCreateUserId()
                : (before != null ? before.getCreateUserId() : null));
        if (!esEnabled()) {
            return;
        }
        if (after == null || after.getId() == null) {
            log.warn("[Canal] 收到 sys_product update 事件但缺少主键，忽略: before={}, after={}", before, after);
            return;
        }
        // 逻辑删除：从 ES 移除
        if (Integer.valueOf(1).equals(after.getDeleted())) {
            log.info("[Canal] 商品逻辑删除事件: id={}", after.getId());
            submitOrDeadLetter(CanalEsOperation.PRODUCT_DELETE, after.getId(), after.getSourceType() != null ? after.getSourceType() : before == null ? null : before.getSourceType());
            clearSupplierCache(after.getCreateUserId());
            return;
        }
        log.info("[Canal] 商品更新事件: id={}", after.getId());
        submitOrDeadLetter(CanalEsOperation.PRODUCT_SYNC, after.getId(), after.getSourceType() != null ? after.getSourceType() : before == null ? null : before.getSourceType());
        // 清除该用户的供应商缓存（sourceUserId可能变更）
        clearSupplierCache(after.getCreateUserId());
    }

    @Override
    public void delete(CanalProduct product) {
        queueShopStatRebuild(product == null ? null : product.getCreateUserId());
        if (!esEnabled()) {
            return;
        }
        if (product == null || product.getId() == null) {
            log.warn("[Canal] 收到 sys_product delete 事件但缺少主键，忽略: {}", product);
            return;
        }
        log.info("[Canal] 商品删除事件: id={}", product.getId());
        submitOrDeadLetter(CanalEsOperation.PRODUCT_DELETE, product.getId(), product.getSourceType());
        // 清除该用户的供应商缓存
        clearSupplierCache(product.getCreateUserId());
    }

    /**
     * 标记店主店铺统计待重建（只入 Redis 脏集合，去重合并）。异常不抛出，
     * 避免影响 canal 消费线程；真正的重建由 {@code ShopStatReconcileTask} 批量执行。
     */
    private void queueShopStatRebuild(Long userId) {
        if (userId == null || shopStatService == null) {
            return;
        }
        try {
            shopStatService.queueShopStatRebuildByUserId(userId);
        } catch (Exception e) {
            log.warn("[Canal] 标记店铺统计待重建失败，userId={}", userId, e);
        }
    }

    /**
     * ES 总开关（商品同步开关在 {@link com.example.ht.product.service.ProductEsService} 内部校验）
     */
    private boolean esEnabled() {
        return elasticsearchConfig.isEnabled();
    }

    /**
     * 提交异步同步任务；若执行器队列已满（拒绝策略抛异常），则直接入死信队列，
     * 避免 binlog 事件丢失。
     */
    private void submitOrDeadLetter(CanalEsOperation operation, Long id, Integer sourceType) {
        try {
            // 打点：只要业务表有变更就会推进，用于判断「Canal 到底有没有在采集」
            metrics.recordEventReceived();
            canalEsSyncService.submitProductEvent(operation, id, sourceType);
        } catch (RejectedExecutionException e) {
            log.error("[Canal] 执行器队列已满，事件直接入死信队列: operation={}, id={}", operation, id, e);
            deadLetterQueue.offer(CanalEsDeadLetterMessage.builder()
                    .operation(operation)
                    .sourceType(sourceType)
                    .id(id)
                    .submittedAt(System.currentTimeMillis())
                    .build());
        }
    }

    /**
     * 清除用户的供应商缓存
     */
    private void clearSupplierCache(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            String cacheKey = "product:suppliers:" + userId;
            redisTemplate.delete(cacheKey);
            log.debug("[Canal] 清除供应商缓存: userId={}", userId);
        } catch (Exception e) {
            log.warn("[Canal] 清除供应商缓存失败，不影响业务: userId={}", userId, e);
        }
    }
}
