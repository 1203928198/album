package com.example.ht.product.service;

import com.example.ht.imagesearch.service.ImageSearchProductRebuildTaskService;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Supplier;

@Service
public class ShopSyncTransactionRunner {

    @Transactional(rollbackFor = Exception.class)
    public void run(Runnable action) {
        action.run();
    }

    @Transactional(rollbackFor = Exception.class)
    public <T> T get(Supplier<T> action) {
        return action.get();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateProductAndEnqueueRebuild(
            Product product,
            ProductMapper productMapper,
            ImageSearchProductRebuildTaskService rebuildTaskService) {
        productMapper.updateById(product);
        rebuildTaskService.enqueue(product.getId());
    }
}
