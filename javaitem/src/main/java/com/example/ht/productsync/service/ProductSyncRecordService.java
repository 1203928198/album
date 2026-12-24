package com.example.ht.productsync.service;

import com.example.ht.canal.CanalEsOperation;
import com.example.ht.product.entity.Product;
import com.example.ht.productsync.entity.ProductSyncBatch;
import com.example.ht.productsync.entity.ProductSyncRecord;
import com.example.ht.productsync.mapper.ProductSyncBatchMapper;
import com.example.ht.productsync.mapper.ProductSyncRecordMapper;
import com.example.ht.user.cache.UserInfoCacheService;
import com.example.ht.user.entity.User;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 产品同步记录埋点服务。
 *
 * <p>由 canal 增量同步 / 全量同步链路调用，把每次产品同步的明细写入
 * {@code product_sync_record}，同步任务写入 {@code product_sync_batch}，
 * 供管理后台「产品同步」页面统计展示。所有方法对异常完全免疫（try/catch），
 * 埋点失败只记日志，绝不影响主同步流程。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSyncRecordService {

    private static final long DEFAULT_SERVICE_ID = 0L;
    /** 创建时间距今小于该时长判定为「新增」同步 */
    private static final java.time.Duration CREATE_WINDOW = java.time.Duration.ofHours(1);

    private final ProductSyncRecordMapper recordMapper;
    private final ProductSyncBatchMapper batchMapper;
    private final UserInfoCacheService userInfoCacheService;

    // ==================== 明细记录（canal 批量路径） ====================

    /**
     * canal 批量同步商品成功。
     */
    public void recordProductSyncBatchSuccess(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return;
        }
        try {
            Map<Long, String> nicknames = loadNicknames(products.stream()
                    .map(Product::getCreateUserId).collect(Collectors.toList()));
            LocalDateTime now = LocalDateTime.now();
            List<ProductSyncRecord> records = new ArrayList<>(products.size());
            for (Product p : products) {
                records.add(buildRecord(p.getId(), p.getName(), p.getCreateUserId(),
                        nicknames.get(p.getCreateUserId()), resolveSyncType(p), ProductSyncRecord.STATUS_SUCCESS,
                        null, null, now));
            }
            batchInsert(records);
        } catch (Exception e) {
            log.error("记录产品同步明细（批量成功）失败", e);
        }
    }

    /**
     * canal 批量删除商品成功（商品可能已从 DB 删除，仅有 ID）。
     */
    public void recordProductRemoveBatchSuccess(Collection<Long> productIds) {
        recordRemoveInternal(productIds, null);
    }

    // ==================== 明细记录（死信重试路径） ====================

    /**
     * 死信重试同步单个商品成功。
     */
    public void recordProductSyncSuccess(Product product) {
        if (product == null) {
            return;
        }
        try {
            Map<Long, String> nicknames = loadNicknames(java.util.Collections.singletonList(product.getCreateUserId()));
            LocalDateTime now = LocalDateTime.now();
            ProductSyncRecord record = buildRecord(product.getId(), product.getName(), product.getCreateUserId(),
                    nicknames.get(product.getCreateUserId()), resolveSyncType(product), ProductSyncRecord.STATUS_SUCCESS,
                    null, null, now);
            recordMapper.insert(record);
        } catch (Exception e) {
            log.error("记录产品同步明细（单条成功）失败, productId={}", product.getId(), e);
        }
    }

    /**
     * 死信重试移除商品成功。
     */
    public void recordProductRemoveSuccess(Long productId) {
        recordRemoveInternal(java.util.Collections.singletonList(productId), null);
    }

    /**
     * 重试耗尽、最终失败进入死信队列。
     */
    public void recordProductSyncFailed(CanalEsOperation operation, Long productId, String errorMessage) {
        recordProductSyncFailed(operation, productId, "RETRY_EXHAUSTED", errorMessage);
    }

    /**
     * 单条同步失败明细（可指定失败类型）。
     *
     * @param errorType 失败类型：{@code RETRY_EXHAUSTED}=死信重试又连续失败、
     *                  {@code DLQ_DISCARDED}=死信重试次数超限被永久丢弃、
     *                  {@code BATCH_FAILED}=canal 批量整批失败
     */
    public void recordProductSyncFailed(CanalEsOperation operation, Long productId,
                                        String errorType, String errorMessage) {
        recordProductSyncBatchFailed(operation, java.util.Collections.singletonList(productId),
                errorType, errorMessage);
    }

    /**
     * 批量同步失败明细（批量插入，避免逐条写库）。
     *
     * <p><b>存在原因</b>：canal 批量路径整批失败时，原先只把事件丢进死信队列、<b>不写任何明细</b>，
     * 死信重试超限被丢弃时也只打日志 —— 于是「同步失败」在 {@code product_sync_record} 里根本没有
     * 对应行，管理端/小程序端的失败数会系统性偏低甚至恒为 0。本方法在失败路径补齐明细。</p>
     *
     * <p><b>性能</b>：只在失败（异常）路径调用，正常吞吐不受影响；写入走 {@link #batchInsert} 批量执行。
     * 重复失败会重复落行（与成功明细同一策略），而统计侧会剔除「当前已在 ES 里」的商品，
     * 因此被后续重试救回的商品不会计入失败数。</p>
     *
     * @param operation    失败的操作类型（决定 sync_type：删除 / 更新）
     * @param productIds   失败的商品 id，空集合直接返回
     * @param errorType    失败类型，见 {@link #recordProductSyncFailed(CanalEsOperation, Long, String, String)}
     * @param errorMessage 失败原因（截断后入库）
     */
    public void recordProductSyncBatchFailed(CanalEsOperation operation, Collection<Long> productIds,
                                             String errorType, String errorMessage) {
        if (productIds == null || productIds.isEmpty()) {
            return;
        }
        try {
            String type = (operation == CanalEsOperation.PRODUCT_DELETE)
                    ? ProductSyncRecord.TYPE_REMOVE : ProductSyncRecord.TYPE_UPDATE;
            LocalDateTime now = LocalDateTime.now();
            List<ProductSyncRecord> records = new ArrayList<>(productIds.size());
            for (Long productId : productIds) {
                if (productId == null) {
                    continue;
                }
                records.add(buildRecord(productId, null, null, null, type,
                        ProductSyncRecord.STATUS_FAILED, errorType,
                        truncate(errorMessage, 1000), now));
            }
            batchInsert(records);
        } catch (Exception e) {
            // 埋点失败绝不影响主同步流程
            log.error("记录产品同步明细（失败）失败, count={}", productIds.size(), e);
        }
    }

    // ==================== 任务批次（全量同步） ====================

    /**
     * 开始一个同步任务（批次）。
     *
     * @return 批次ID，失败返回 null
     */
    public Long startBatch(String batchType, int totalCount) {
        try {
            ProductSyncBatch batch = new ProductSyncBatch();
            batch.setServiceId(DEFAULT_SERVICE_ID);
            batch.setBatchType(batchType);
            batch.setBatchStatus(ProductSyncBatch.STATUS_RUNNING);
            batch.setTotalCount(totalCount);
            batch.setSuccessCount(0);
            batch.setFailedCount(0);
            batch.setStartTime(LocalDateTime.now());
            batchMapper.insert(batch);
            return batch.getId();
        } catch (Exception e) {
            log.error("创建产品同步任务失败", e);
            return null;
        }
    }

    /**
     * 更新同步任务进度。
     */
    public void updateBatchProgress(Long batchId, int successCount, int failedCount) {
        if (batchId == null) {
            return;
        }
        try {
            LambdaUpdateWrapper<ProductSyncBatch> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(ProductSyncBatch::getId, batchId)
                    .set(ProductSyncBatch::getSuccessCount, successCount)
                    .set(ProductSyncBatch::getFailedCount, failedCount);
            batchMapper.update(null, wrapper);
        } catch (Exception e) {
            log.error("更新产品同步任务进度失败, batchId={}", batchId, e);
        }
    }

    /**
     * 完成同步任务（成功或失败）。
     */
    public void completeBatch(Long batchId, String status, String errorMessage) {
        if (batchId == null) {
            return;
        }
        try {
            LambdaUpdateWrapper<ProductSyncBatch> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(ProductSyncBatch::getId, batchId)
                    .set(ProductSyncBatch::getBatchStatus, status)
                    .set(ProductSyncBatch::getEndTime, LocalDateTime.now())
                    .set(ProductSyncBatch::getErrorMessage, truncate(errorMessage, 1000));
            batchMapper.update(null, wrapper);
        } catch (Exception e) {
            log.error("完成产品同步任务失败, batchId={}", batchId, e);
        }
    }

    // ==================== 内部方法 ====================

    private void recordRemoveInternal(Collection<Long> productIds, String error) {
        if (productIds == null || productIds.isEmpty()) {
            return;
        }
        try {
            LocalDateTime now = LocalDateTime.now();
            List<ProductSyncRecord> records = new ArrayList<>(productIds.size());
            for (Long id : productIds) {
                records.add(buildRecord(id, null, null, null, ProductSyncRecord.TYPE_REMOVE,
                        ProductSyncRecord.STATUS_SUCCESS, null, truncate(error, 1000), now));
            }
            batchInsert(records);
        } catch (Exception e) {
            log.error("记录产品移除明细失败", e);
        }
    }

    private ProductSyncRecord buildRecord(Long productId, String productName, Long shopId, String shopName,
                                          String syncType, String syncStatus, String errorType,
                                          String errorMessage, LocalDateTime now) {
        ProductSyncRecord record = new ProductSyncRecord();
        record.setServiceId(DEFAULT_SERVICE_ID);
        record.setProductId(productId);
        record.setProductName(productName);
        record.setShopId(shopId);
        record.setShopName(shopName);
        record.setSyncType(syncType);
        record.setSyncStatus(syncStatus);
        record.setSyncTime(now);
        record.setErrorType(errorType);
        record.setErrorMessage(errorMessage);
        return record;
    }

    /**
     * 判断同步类型：创建时间在窗口内视为新增，否则更新。
     */
    private String resolveSyncType(Product product) {
        if (product != null && product.getCreateTime() != null
                && product.getCreateTime().isAfter(LocalDateTime.now().minus(CREATE_WINDOW))) {
            return ProductSyncRecord.TYPE_CREATE;
        }
        return ProductSyncRecord.TYPE_UPDATE;
    }

    /**
     * 批量加载卖家昵称（用于 shopName）。
     */
    private Map<Long, String> loadNicknames(List<Long> userIds) {
        Map<Long, String> result = new HashMap<>();
        List<Long> ids = userIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return result;
        }
        try {
            Map<Long, User> users = userInfoCacheService.batchGetUsers(ids);
            if (users != null) {
                users.forEach((id, u) -> {
                    if (u != null) {
                        result.put(id, u.getNickname());
                    }
                });
            }
        } catch (Exception e) {
            log.warn("加载卖家昵称失败", e);
        }
        return result;
    }

    private void batchInsert(List<ProductSyncRecord> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        // 使用 MyBatis-Plus 批量执行（每批 1000 走 JDBC Batch），替代逐条 insert，降低大表埋点写入开销
        Db.saveBatch(records);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) {
            return null;
        }
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }
}
