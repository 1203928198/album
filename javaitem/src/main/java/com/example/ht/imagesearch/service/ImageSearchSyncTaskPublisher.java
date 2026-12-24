package com.example.ht.imagesearch.service;

import com.example.ht.config.ImageSearchClientConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Publishes product-image mutations into the durable MySQL task queue
 * ({@code image_search_sync_task} + {@code image-search.table-suffix}).
 *
 * <p>表名统一走 {@link ImageSearchClientConfig#syncTaskTableName()}：Java 发布的任务必须与
 * Python worker 消费的是同一张表；worker 侧按 {@code IMAGE_SEARCH_TABLE_SUFFIX} 加后缀，
 * 默认空后缀（生产）时表名与硬编码完全一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageSearchSyncTaskPublisher {

    private static final int PRODUCT_BATCH_SIZE = 500;

    private final JdbcTemplate jdbcTemplate;
    private final ImageSearchClientConfig config;

    public void enqueueByProductIds(Collection<Long> productIds) {
        enqueueCurrentIndexesByProductIds(productIds);
        enqueueEsIndexesByProductIds(productIds, "UPSERT");
    }

    public void enqueueBeforeProductIndexDelete(Collection<Long> productIds) {
        enqueueCurrentIndexesByProductIds(productIds);
        enqueueEsIndexesByProductIds(productIds, "DELETE");
    }

    public void enqueueBeforeDocDelete(Collection<Long> docIds) {
        enqueueCurrentIndexesByDocIds(docIds);
        enqueueEsIndexesByDocIds(docIds, "DELETE");
    }

    private void enqueueCurrentIndexesByProductIds(Collection<Long> productIds) {
        if (!Boolean.TRUE.equals(config.getSyncTaskPublishEnabled()) || productIds == null || productIds.isEmpty()) {
            return;
        }
        List<Long> ids = productIds.stream().filter(java.util.Objects::nonNull).distinct().collect(Collectors.toList());
        for (int from = 0; from < ids.size(); from += PRODUCT_BATCH_SIZE) {
            List<Long> batch = ids.subList(from, Math.min(ids.size(), from + PRODUCT_BATCH_SIZE));
            if (batch.isEmpty()) {
                continue;
            }
            String placeholders = batch.stream().map(id -> "?").collect(Collectors.joining(","));
            String sql = "INSERT INTO " + config.syncTaskTableName() + "(" +
                    "task_key, task_type, index_id, product_id, doc_id, status, next_retry_time) " +
                    "SELECT CONCAT('index:', pdi.id), " +
                    "'index', pdi.id, pdi.product_id, pdi.doc_id, 0, NOW() " +
                    "FROM sys_product_doc_index pdi " +
                    docExistenceJoin() +
                    " WHERE pdi.product_id IN (" + placeholders + ") " +
                    "ON DUPLICATE KEY UPDATE product_id=VALUES(product_id), doc_id=VALUES(doc_id), " +
                    generationAwareRepublishSql(config.syncTaskTableName());
            // This method is called from the product/index transaction. Do not
            // swallow failures: a committed business mutation without its
            // durable outbox task would be permanently absent from canonical
            // search while the heavy fallback scanner is disabled.
            jdbcTemplate.update(sql, batch.toArray());
        }
    }

    public void enqueueByDocIds(Collection<Long> docIds) {
        enqueueCurrentIndexesByDocIds(docIds);
        enqueueEsIndexesByDocIds(docIds, "UPSERT");
    }

    private void enqueueCurrentIndexesByDocIds(Collection<Long> docIds) {
        if (!Boolean.TRUE.equals(config.getSyncTaskPublishEnabled()) || docIds == null || docIds.isEmpty()) {
            return;
        }
        List<Long> ids = docIds.stream().filter(java.util.Objects::nonNull).distinct().collect(Collectors.toList());
        for (int from = 0; from < ids.size(); from += PRODUCT_BATCH_SIZE) {
            List<Long> batch = ids.subList(from, Math.min(ids.size(), from + PRODUCT_BATCH_SIZE));
            if (batch.isEmpty()) {
                continue;
            }
            String placeholders = batch.stream().map(id -> "?").collect(Collectors.joining(","));
            String sql = "INSERT INTO " + config.syncTaskTableName() + "(" +
                    "task_key, task_type, index_id, product_id, doc_id, status, next_retry_time) " +
                    "SELECT CONCAT('index:', pdi.id), " +
                    "'index', pdi.id, pdi.product_id, pdi.doc_id, 0, NOW() " +
                    "FROM sys_product_doc_index pdi " +
                    docExistenceJoin() +
                    " WHERE pdi.doc_id IN (" + placeholders + ") " +
                    "ON DUPLICATE KEY UPDATE product_id=VALUES(product_id), doc_id=VALUES(doc_id), " +
                    generationAwareRepublishSql(config.syncTaskTableName());
            jdbcTemplate.update(sql, batch.toArray());
        }
    }

    /**
     * {@code sys_doc} 存在性校验：doc 行已不存在时不再发布/重新激活任务。
     *
     * <p>为什么必须有：两条 INSERT 的 {@code ON DUPLICATE KEY UPDATE} 会把 status 重置为
     * {@code 0}（见 {@link #generationAwareRepublishSql(String)}），而 {@code task_key} 是
     * {@code CONCAT('index:', pdi.id)}。若 {@code sys_doc} 行已被物理删除而
     * {@code sys_product_doc_index} 行还在，每次业务侧再次触发发布都会把这条**永远跑不出
     * 结果**的任务从终态 reset 回 {@code status=0} —— worker 领了它、取不到 doc、
     * 只能标记完成，于是形成"死任务被反复重新激活"的活锁：白占队列、反复刷新队首、
     * 还把队列高水位顶住。</p>
     *
     * <p>口径与 Python 侧 {@code MySqlRepo.enqueue_pending_index_tasks} 逐字一致：
     * 只做 {@code JOIN sys_doc}（存在性），**不**过滤 {@code d.deleted} —— 软删的 doc
     * 仍要发布任务（worker 要据此把已删图片从索引里摘掉），过滤掉反而会让
     * fact 的 {@code doc_deleted} 永远停在 0（陈旧）。</p>
     *
     * <p>只影响 SELECT 端的**取数集合**（少了一部分行）：{@code event_version=event_version+1} 的自增语义、
     * 租约/重试字段的 CASE 分支、以及所有既有调用点（商品/索引/文档变更、文档删除前发布）的
     * 行为都不变。注意 {@code enqueueBeforeDocDelete} 是在**物理删除之前**调用，此时 {@code sys_doc}
     * 行仍在（哪怕已被软删成 {@code deleted=1} —— 本 JOIN 不过滤 {@code d.deleted}），所以删除前的
     * 下线任务照旧会被发布出来。</p>
     */
    private String docExistenceJoin() {
        return "JOIN sys_doc d ON d.id = pdi.doc_id";
    }

    /**
     * 发布任务的 {@code ON DUPLICATE KEY UPDATE} 赋值串（"代际感知"重新激活）。
     *
     * <p>⚠️ <b>{@code targetTable} 必须传，RHS 的列引用必须带表限定</b>（2026-09-24 修）：
     * 本串里所有 {@code status}/{@code claimed_version}/{@code lease_token}/{@code lease_until}/
     * {@code retry_count}/{@code next_retry_time}/{@code last_error} 的**读取**都是"旧值"判断。
     * 改动前两条 INSERT 的 SELECT 端只有 {@code sys_product_doc_index} 一张表，未限定的列名
     * 不会歧义；加上 {@code JOIN sys_doc}（doc 存在性校验）之后 SELECT 端变成多表，而
     * {@code sys_doc} 也有 {@code status} 列 —— 未限定的 {@code status} 会让整条语句直接
     * 报 {@code ERROR 1052 (23000): Column 'status' in field list is ambiguous}，
     * 发布器整体失效（业务变更不再入队，且该调用点故意不吞异常 → 事务回滚）。
     * 已在真实库上用 {@code BEGIN ... ROLLBACK} 复现过该报错，故这里统一加表限定。
     * 赋值的**左侧**保持未限定（{@code ON DUPLICATE KEY UPDATE} 的 LHS 不允许带别名）。
     *
     * @param targetTable 发布目标表名（{@link ImageSearchClientConfig#syncTaskTableName()}
     *                    或 {@link ImageSearchClientConfig#getElasticsearchTaskTable()}）
     */
    private String generationAwareRepublishSql(String targetTable) {
        String q = targetTable + ".";
        String activeLease = q + "status=1 AND " + q + "lease_until IS NOT NULL AND " + q + "lease_until>=NOW()";
        return "event_version=" + q + "event_version+1, " +
                "claimed_version=CASE WHEN " + activeLease + " THEN " + q + "claimed_version ELSE NULL END, " +
                "lease_token=CASE WHEN " + activeLease + " THEN " + q + "lease_token ELSE NULL END, " +
                "lease_until=CASE WHEN " + activeLease + " THEN " + q + "lease_until ELSE NULL END, " +
                "retry_count=CASE WHEN " + activeLease + " THEN " + q + "retry_count ELSE 0 END, " +
                "next_retry_time=CASE WHEN " + activeLease + " THEN " + q + "next_retry_time ELSE NOW() END, " +
                "last_error=CASE WHEN " + activeLease + " THEN " + q + "last_error ELSE NULL END, " +
                "status=CASE WHEN " + activeLease + " THEN 1 ELSE 0 END, update_time=NOW()";
    }

    private void enqueueEsIndexesByProductIds(Collection<Long> productIds, String operation) {
        if (!Boolean.TRUE.equals(config.getElasticsearchProjectionEnabled())
                || productIds == null || productIds.isEmpty()) {
            return;
        }
        List<Long> ids = productIds.stream().filter(java.util.Objects::nonNull)
                .distinct().collect(Collectors.toList());
        for (int from = 0; from < ids.size(); from += PRODUCT_BATCH_SIZE) {
            List<Long> batch = ids.subList(from, Math.min(ids.size(), from + PRODUCT_BATCH_SIZE));
            enqueueEsIndexes(
                    "pdi.product_id IN (" + placeholders(batch.size()) + ")",
                    batch,
                    operation
            );
        }
    }

    private void enqueueEsIndexesByDocIds(Collection<Long> docIds, String operation) {
        if (!Boolean.TRUE.equals(config.getElasticsearchProjectionEnabled())
                || docIds == null || docIds.isEmpty()) {
            return;
        }
        List<Long> ids = docIds.stream().filter(java.util.Objects::nonNull)
                .distinct().collect(Collectors.toList());
        for (int from = 0; from < ids.size(); from += PRODUCT_BATCH_SIZE) {
            List<Long> batch = ids.subList(from, Math.min(ids.size(), from + PRODUCT_BATCH_SIZE));
            enqueueEsIndexes(
                    "pdi.doc_id IN (" + placeholders(batch.size()) + ")",
                    batch,
                    operation
            );
        }
    }

    private void enqueueEsIndexes(String predicate, List<Long> ids, String operation) {
        if (ids.isEmpty()) {
            return;
        }
        String sql = "INSERT INTO " + config.getElasticsearchTaskTable() + "(" +
                "task_key, index_id, operation, status, next_retry_time) " +
                "SELECT CONCAT('index:', pdi.id), pdi.id, ?, 0, NOW() " +
                "FROM sys_product_doc_index pdi WHERE " + predicate + " " +
                "ON DUPLICATE KEY UPDATE index_id=VALUES(index_id), operation=VALUES(operation), " +
                generationAwareRepublishSql(config.getElasticsearchTaskTable());
        Object[] args = new Object[ids.size() + 1];
        args[0] = operation;
        for (int i = 0; i < ids.size(); i++) {
            args[i + 1] = ids.get(i);
        }
        try {
            jdbcTemplate.update(sql, args);
        } catch (RuntimeException e) {
            log.warn("ES 投影任务发布失败，原业务不受影响: operation={}, ids={}", operation, ids, e);
        }
    }

    private String placeholders(int size) {
        return java.util.stream.IntStream.range(0, size)
                .mapToObj(index -> "?")
                .collect(Collectors.joining(","));
    }
}
