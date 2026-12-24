package com.example.ht.product.service;

import java.time.LocalDateTime;
import java.util.List;

import com.example.ht.product.entity.Product;

public interface ProductDocIndexService {

    void rebuildByProduct(Product product);

    /**
     * 补齐缺失的商品文档索引行（<b>只补不删</b>）。
     *
     * <p>与 {@link #rebuildByProduct(Product)} 的区别：不删除该商品已有的任何索引行。
     * 用于「新上架商品根本没有索引行」的补漏场景——索引行由外部商品同步进程
     * （ht-sync-products）创建的商品不会写这张表，而这张表里同号旧代商品的索引行
     * 又不能未经确认就批量删除（id 空间重叠，见报告)。</p>
     *
     * @return 实际新增的索引行数（0 表示该商品需要的行已全部存在）
     */
    int fillMissingByProduct(Product product);

    void updateStatusByProductId(Long productId, Integer status);
    void batchUpdateStatusByProductIds(List<Long> productId, Integer status, LocalDateTime updateTime);

    void rebuildAll();
}
