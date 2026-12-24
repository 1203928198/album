package com.example.ht.product.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductDocIndex;
import com.example.ht.product.mapper.ProductDocIndexMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductDocIndexService;
import com.example.ht.imagesearch.service.ImageSearchSyncTaskPublisher;

import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductDocIndexServiceImpl implements ProductDocIndexService {

    private static final int ROLE_MAIN = 1;
    private static final int ROLE_GALLERY = 2;
    private static final int ROLE_DETAIL = 3;

    private static final int DEADLOCK_MAX_ATTEMPTS = 3;

    private final ProductDocIndexMapper productDocIndexMapper;
    private final ProductMapper productMapper;
    private final ImageSearchSyncTaskPublisher imageSearchSyncTaskPublisher;
    private final PlatformTransactionManager transactionManager;

    @Override
    public void rebuildByProduct(Product product) {
        if (product == null || product.getId() == null) {
            return;
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        RuntimeException last = null;
        for (int attempt = 1; attempt <= DEADLOCK_MAX_ATTEMPTS; attempt++) {
            try {
                template.execute(status -> {
                    doRebuildByProduct(product);
                    return null;
                });
                return;
            } catch (RuntimeException e) {
                last = e;
                if (!isDeadlock(e) || attempt == DEADLOCK_MAX_ATTEMPTS) {
                    throw e;
                }
                long backoffMs = 40L * attempt + ThreadLocalRandom.current().nextInt(40);
                log.warn("重建商品文档索引遇到死锁，准备重试: productId={}, attempt={}, backoffMs={}",
                        product.getId(), attempt, backoffMs);
                sleepQuietly(backoffMs);
            }
        }
        if (last != null) {
            throw last;
        }
    }

    private void doRebuildByProduct(Product product) {
        Long productId = product.getId();
        imageSearchSyncTaskPublisher.enqueueBeforeProductIndexDelete(java.util.Collections.singleton(productId));
        productDocIndexMapper.delete(new LambdaQueryWrapper<ProductDocIndex>()
                .eq(ProductDocIndex::getProductId, productId));

        List<ProductDocIndex> list = buildIndexList(product);
        if (list.isEmpty()) {
            return;
        }
        sortForInsert(list);
        productDocIndexMapper.insertBatch(list);
        imageSearchSyncTaskPublisher.enqueueByProductIds(java.util.Collections.singleton(productId));
    }

    /**
     * 补齐缺失的索引行：只 INSERT，绝不 DELETE。
     *
     * <p>背景：`sys_product` 里存在两代商品共用同一 id 空间的情况（09-20 重导后
     * 自增 id 从 1 重新开始，而 `sys_product_doc_index` 仍是上一代的 3,784 万行），
     * 因此「按 product_id 删除再重建」会连带删掉同号旧代商品的行。补漏场景下
     * 一律不改既有行。</p>
     *
     * @return 新增行数；已齐备或商品无图片文档时返回 0
     */
    @Override
    public int fillMissingByProduct(Product product) {
        if (product == null || product.getId() == null) {
            return 0;
        }
        List<ProductDocIndex> wanted = buildIndexList(product);
        if (wanted.isEmpty()) {
            return 0;
        }
        Long productId = product.getId();
        List<ProductDocIndex> existing = productDocIndexMapper.selectList(
                new LambdaQueryWrapper<ProductDocIndex>().eq(ProductDocIndex::getProductId, productId));
        Set<String> keys = new HashSet<>();
        for (ProductDocIndex row : existing) {
            keys.add(indexRowKey(row));
        }
        List<ProductDocIndex> missing = new ArrayList<>();
        for (ProductDocIndex row : wanted) {
            if (!keys.contains(indexRowKey(row))) {
                missing.add(row);
            }
        }
        if (missing.isEmpty()) {
            return 0;
        }
        sortForInsert(missing);
        try {
            productDocIndexMapper.insertBatch(missing);
        } catch (RuntimeException e) {
            log.warn("补齐商品文档索引行失败: productId={}, rows={}", productId, missing.size(), e);
            throw e;
        }
        // 新增行必须进入向量同步队列，否则「有候选图但没有 fact 行」会一直挂着。
        imageSearchSyncTaskPublisher.enqueueByProductIds(java.util.Collections.singleton(productId));
        return missing.size();
    }

    /** 索引行唯一键：与表上 uk_product_doc_role_sort 同口径。 */
    private static String indexRowKey(ProductDocIndex row) {
        return row.getDocId() + "|" + row.getRole() + "|" + row.getSortNum();
    }

    @Override
    @Transactional
    public void updateStatusByProductId(Long productId, Integer status) {
        if (productId == null || status == null) {
            return;
        }
        int updated = productDocIndexMapper.updateStatusByProductId(productId, status);
        if (updated > 0) {
            imageSearchSyncTaskPublisher.enqueueByProductIds(java.util.Collections.singleton(productId));
            return;
        }
        Product product = productMapper.selectById(productId);
        if (product == null) {
            return;
        }
        rebuildByProduct(product);
    }

    @Override
    @Transactional
    public void batchUpdateStatusByProductIds(List<Long> productIds, Integer status, LocalDateTime updateTime) {
        if (productIds == null || productIds.isEmpty() || status == null) {
            return;
        }
        int updated = productDocIndexMapper.batchUpdateStatusByProductIds(productIds, status, updateTime);
        if (updated > 0) {
            imageSearchSyncTaskPublisher.enqueueByProductIds(productIds);
        }

        // status = 2 结束处理
        if (status == 2) {
            return;
        }

        // 验证更新
        if (updated > 0) {

            // 验证是否所有文档都存在
            long count = productDocIndexMapper.countDistinctByProductIds(productIds);
            if (count == productIds.size()) {
                return;
            }
        }

        // 部分文件丢失 重建
        // 读取丢失文档的商品
        List<Product> nonIndexedProducts = productMapper.selectDocNonIndexedByIds(productIds);
        if (nonIndexedProducts == null || nonIndexedProducts.isEmpty()) {
            return;
        }
        for (Product product : nonIndexedProducts) {
            rebuildByProduct(product);
        }
    }

    @Override
    @Transactional
    public void rebuildAll() {
        long current = 1;
        long size = 500;
        while (true) {
            Page<Product> page = new Page<>(current, size);
            Page<Product> result = productMapper.selectPage(page, new LambdaQueryWrapper<Product>()
                    .eq(Product::getDeleted, 0));
            List<Product> records = result.getRecords();
            if (records == null || records.isEmpty()) {
                break;
            }
            for (Product product : records) {
                rebuildByProduct(product);
            }
            if (!result.hasNext()) {
                break;
            }
            current++;
        }
    }

    private List<ProductDocIndex> buildIndexList(Product product) {
        List<ProductDocIndex> list = new ArrayList<>();
        Integer status = product.getStatus() == null ? 0 : product.getStatus();

        if (product.getMainImageDocId() != null) {
            ProductDocIndex row = new ProductDocIndex();
            row.setProductId(product.getId());
            row.setDocId(product.getMainImageDocId());
            row.setRole(ROLE_MAIN);
            row.setSortNum(0);
            row.setProductStatus(status);
            list.add(row);
        }

        List<Long> gallery = parseLongList(product.getImageDocIds());
        for (int i = 0; i < gallery.size(); i++) {
            Long docId = gallery.get(i);
            if (docId == null) {
                continue;
            }
            ProductDocIndex row = new ProductDocIndex();
            row.setProductId(product.getId());
            row.setDocId(docId);
            row.setRole(ROLE_GALLERY);
            row.setSortNum(i);
            row.setProductStatus(status);
            list.add(row);
        }

        List<Long> detail = parseLongList(product.getDetailDocIds());
        for (int i = 0; i < detail.size(); i++) {
            Long docId = detail.get(i);
            if (docId == null) {
                continue;
            }
            ProductDocIndex row = new ProductDocIndex();
            row.setProductId(product.getId());
            row.setDocId(docId);
            row.setRole(ROLE_DETAIL);
            row.setSortNum(i);
            row.setProductStatus(status);
            list.add(row);
        }

        return list;
    }

    private void sortForInsert(List<ProductDocIndex> list) {
        list.sort(Comparator
                .comparing(ProductDocIndex::getDocId, Comparator.nullsLast(Long::compareTo))
                .thenComparing(ProductDocIndex::getProductId, Comparator.nullsLast(Long::compareTo))
                .thenComparing(ProductDocIndex::getRole, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(ProductDocIndex::getSortNum, Comparator.nullsLast(Integer::compareTo)));
    }

    private boolean isDeadlock(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof DeadlockLoserDataAccessException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null) {
                String lower = message.toLowerCase(Locale.ROOT);
                if (lower.contains("deadlock") || lower.contains("try restarting transaction")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }

    private void sleepQuietly(long backoffMs) {
        try {
            Thread.sleep(backoffMs);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private List<Long> parseLongList(String json) {
        if (!StringUtils.hasText(json) || "[]".equals(json.trim())) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(JSONUtil.parseArray(json), Long.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
