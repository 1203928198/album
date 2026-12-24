package com.example.ht.canal;

import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.processor.ProductTransferProcessor;
import com.example.ht.product.service.ProductCategoryEsService;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.productsync.service.ProductSyncRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Canal 事件的异步 ES 同步服务。
 *
 * <p>Canal 客户端单线程顺序消费 binlog，若在 handler 内同步执行 ES 读写，
 * 单条事件失败时的重试 sleep 会阻塞后续所有事件。本服务把事件投递到
 * {@link CanalEsBatchBuffer} 批量缓冲处理器，由其聚合后批量回查 DB 并
 * 使用 ES Bulk API 写入，handler 只负责校验后立即提交：</p>
 * <ul>
 *     <li>批量回查替代单条：聚合一批 ID 后使用 {@code selectBatchIds} 回查，
 *         减少 DB round-trip</li>
 *     <li>ES Bulk 批量写入：底层调用 {@code saveAll}/{@code deleteAllById}，
 *         避免逐条 save</li>
 *     <li>处理失败的事件进入 {@link CanalEsDeadLetterQueue} 死信队列，
 *         由定时任务分批捞起重试</li>
 *     <li>死信内重试也超限的事件最终丢弃并记录 error 日志，可借助全量同步接口兜底</li>
 * </ul>
 *
 * <p>注意：{@code @Async} 依赖 Spring 代理，本类公开方法必须由外部 bean
 * （handler / 定时任务）调用才生效，同类内部调用不会异步执行。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CanalEsSyncService {

    /** 单次执行的失败重试次数（含首次，共 MAX_RETRY 次尝试） */
    private static final int MAX_RETRY = 3;

    private final ProductEsService productEsService;
    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final CanalEsDeadLetterQueue deadLetterQueue;
    private final CanalEsSyncMetrics metrics;
    private final CanalEsBatchBuffer batchBuffer;
    private final ProductTransferProcessor productTransferProcessor;
    private final ProductSyncRecordService productSyncRecordService;

    @Autowired(required = false)
    private ProductCategoryEsService categoryEsService;

    /** Canal读取线程只做有界队列分流，不先经过异步线程池而打乱入队顺序。 */
    public void submitProductEvent(CanalEsOperation operation, Long productId, Integer sourceType) {
        batchBuffer.submit(operation, productId, sourceType);
    }

    @Async("canalEsExecutor")
    public void asyncSyncProduct(Long productId) {
        batchBuffer.submit(CanalEsOperation.PRODUCT_SYNC, productId);
    }

    @Async("canalEsExecutor")
    public void asyncDeleteProduct(Long productId) {
        batchBuffer.submit(CanalEsOperation.PRODUCT_DELETE, productId);
    }

    @Async("canalEsExecutor")
    public void asyncSyncCategory(Long categoryId) {
        batchBuffer.submit(CanalEsOperation.CATEGORY_SYNC, categoryId);
    }

    @Async("canalEsExecutor")
    public void asyncDeleteCategory(Long categoryId) {
        batchBuffer.submit(CanalEsOperation.CATEGORY_DELETE, categoryId);
    }

    /**
     * 死信队列重试入口：把历史失败事件重新投递到异步线程执行。
     */
    public void asyncRetryFromDeadLetter(CanalEsDeadLetterMessage message) {
        message.setRetryDelivery(true);
        batchBuffer.submit(message);
    }

    /**
     * 带重试地执行单条同步操作，最终失败进入死信队列。
     */
    private void executeWithRetry(CanalEsDeadLetterMessage message) {
        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            try {
                execute(message);
                metrics.recordSync(true, System.currentTimeMillis() - message.getSubmittedAt());
                return;
            } catch (Exception e) {
                message.setLastErrorTime(System.currentTimeMillis());
                message.setLastError(truncate(String.valueOf(e.getMessage()), 500));
                log.error("[Canal] 同步到 ES 失败（第{}/{}次）: operation={}, id={}",
                        attempt, MAX_RETRY, message.getOperation(), message.getId(), e);
                if (attempt < MAX_RETRY) {
                    sleepQuietly(500L * attempt);
                }
            }
        }
        // 重试耗尽，记入失败累计后进入死信队列等待定时任务捞起重试
        metrics.recordSync(false, 0);
        message.setRetryCount(message.getRetryCount() + 1);
        // 同步明细埋点（异常不影响主流程）
        productSyncRecordService.recordProductSyncFailed(message.getOperation(), message.getId(), message.getLastError());
        deadLetterQueue.offer(message);
    }

    /**
     * 实际执行一次同步/删除操作。同步类操作回查 DB，记录已不存在则反向从 ES 移除。
     */
    private void execute(CanalEsDeadLetterMessage message) {
        Long id = message.getId();
        switch (message.getOperation()) {
            case PRODUCT_SYNC: {
                Product product = productMapper.selectById(id);
                if (product == null) {
                    productEsService.deleteProduct(id);
                    log.info("[Canal] 商品不存在，已从 ES 移除: id={}", id);
                    // 同步明细埋点（异常不影响主流程）
                    productSyncRecordService.recordProductRemoveSuccess(id);
                } else {
                    // 兜底补齐 sys_product_source_user 来源用户映射（幂等，失败不影响主流程）
                    productTransferProcessor.syncSourceUserMappingIfTransferred(product);
                    productEsService.syncProduct(product);
                    log.info("[Canal] 商品同步到 ES 成功: id={}", id);
                    // 同步明细埋点（异常不影响主流程）
                    productSyncRecordService.recordProductSyncSuccess(product);
                }
                break;
            }
            case PRODUCT_DELETE:
                productEsService.deleteProduct(id);
                log.info("[Canal] 商品已从 ES 删除: id={}", id);
                // 同步明细埋点（异常不影响主流程）
                productSyncRecordService.recordProductRemoveSuccess(id);
                break;
            case CATEGORY_SYNC: {
                if (!isCategoryEsAvailable()) {
                    log.debug("[Canal] 分类 ES 服务不可用，跳过同步: id={}", id);
                    return;
                }
                ProductCategory category = categoryMapper.selectById(id);
                if (category == null) {
                    categoryEsService.deleteCategory(id);
                    log.info("[Canal] 分类不存在，已从 ES 移除: id={}", id);
                } else {
                    categoryEsService.syncCategory(category);
                    log.info("[Canal] 分类同步到 ES 成功: id={}", id);
                }
                break;
            }
            case CATEGORY_DELETE:
                if (!isCategoryEsAvailable()) {
                    log.debug("[Canal] 分类 ES 服务不可用，跳过删除: id={}", id);
                    return;
                }
                categoryEsService.deleteCategory(id);
                log.info("[Canal] 分类已从 ES 删除: id={}", id);
                break;
            default:
                throw new IllegalStateException("未知操作: " + message.getOperation());
        }
    }

    /**
     * 检查分类 ES 服务是否可用
     */
    private boolean isCategoryEsAvailable() {
        return categoryEsService != null;
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return null;
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }
}
