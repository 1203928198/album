package com.example.ht.canal;

import com.example.ht.config.ElasticsearchConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import top.javatool.canal.client.annotation.CanalTable;
import top.javatool.canal.client.handler.EntryHandler;

import java.util.concurrent.RejectedExecutionException;

/**
 * product_category 表 Canal 监听器
 *
 * <p>监听 product_category 表的 binlog 变更：
 * <ul>
 *     <li>insert：新增分类同步到 ES</li>
 *     <li>update：分类更新后重新同步到 ES（status=0 禁用时原样同步，ES 查询按 status 过滤，禁用分类自然不可见）</li>
 *     <li>delete：物理删除时从 ES 移除</li>
 * </ul>
 *
 * <p>canal 客户端单线程顺序消费 binlog，handler 内任何耗时/重试都会阻塞后续事件。
 * 因此本类只做校验并立即提交到 {@link CanalEsSyncService} 异步执行：重试发生在异步
 * 线程，重试耗尽进入死信队列（Redis）由定时任务捞起重试，不再阻塞 canal 消费线程
 * （最终兜底可借助 /product/category/es-sync/* 全量/增量同步接口）。
 */
@Slf4j
@Component
@CanalTable("product_category")
@ConditionalOnProperty(prefix = "feature.canal", name = "enabled", havingValue = "true")
public class ProductCategoryCanalHandler implements EntryHandler<CanalProductCategory> {

    @Autowired(required = false)
    private CanalEsSyncService canalEsSyncService;

    @Autowired(required = false)
    private CanalEsDeadLetterQueue deadLetterQueue;

    @Autowired(required = false)
    private ElasticsearchConfig elasticsearchConfig;

    @Autowired(required = false)
    private CanalEsSyncMetrics metrics;

    @Override
    public void insert(CanalProductCategory category) {
        if (!esEnabled()) {
            return;
        }
        if (category == null || category.getId() == null) {
            log.warn("[Canal] 收到 product_category insert 事件但缺少主键，忽略: {}", category);
            return;
        }
        log.info("[Canal] 分类新增事件: id={}", category.getId());
        submitOrDeadLetter(CanalEsOperation.CATEGORY_SYNC, category.getId());
    }

    @Override
    public void update(CanalProductCategory before, CanalProductCategory after) {
        if (!esEnabled()) {
            return;
        }
        if (after == null || after.getId() == null) {
            log.warn("[Canal] 收到 product_category update 事件但缺少主键，忽略: before={}, after={}", before, after);
            return;
        }
        log.info("[Canal] 分类更新事件: id={}", after.getId());
        submitOrDeadLetter(CanalEsOperation.CATEGORY_SYNC, after.getId());
    }

    @Override
    public void delete(CanalProductCategory category) {
        if (!esEnabled()) {
            return;
        }
        if (category == null || category.getId() == null) {
            log.warn("[Canal] 收到 product_category delete 事件但缺少主键，忽略: {}", category);
            return;
        }
        log.info("[Canal] 分类删除事件: id={}", category.getId());
        submitOrDeadLetter(CanalEsOperation.CATEGORY_DELETE, category.getId());
    }

    /**
     * 提交异步同步任务；若执行器队列已满（拒绝策略抛异常），则直接入死信队列，
     * 避免 binlog 事件丢失。
     */
    private void submitOrDeadLetter(CanalEsOperation operation, Long id) {
        if (canalEsSyncService == null) {
            return;
        }
        try {
            // 打点：只要分类表有变更就会推进，用于判断「Canal 到底有没有在采集」
            if (metrics != null) {
                metrics.recordEventReceived();
            }
            switch (operation) {
                case CATEGORY_SYNC:
                    canalEsSyncService.asyncSyncCategory(id);
                    break;
                case CATEGORY_DELETE:
                    canalEsSyncService.asyncDeleteCategory(id);
                    break;
                default:
                    log.warn("[Canal] 未知的分类操作类型: operation={}", operation);
            }
        } catch (RejectedExecutionException e) {
            log.error("[Canal] 执行器队列已满，事件直接入死信队列: operation={}, id={}", operation, id, e);
            if (deadLetterQueue != null) {
                deadLetterQueue.offer(CanalEsDeadLetterMessage.builder()
                        .operation(operation)
                        .id(id)
                        .submittedAt(System.currentTimeMillis())
                        .build());
            }
        }
    }

    /**
     * ES 总开关（分类同步开关在 {@link com.example.ht.product.service.ProductCategoryEsService} 内部校验）
     */
    private boolean esEnabled() {
        return elasticsearchConfig != null
                && elasticsearchConfig.isEnabled()
                && canalEsSyncService != null;
    }
}
