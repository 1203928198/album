package com.example.ht.product.service.impl;

import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductEsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

import java.lang.reflect.Constructor;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductDeleteEsSyncTest {

    private ProductMapper productMapper;
    private ProductEsService productEsService;
    private ProductServiceImpl productService;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        productMapper = mock(ProductMapper.class);
        productEsService = mock(ProductEsService.class);

        Constructor<?> constructor = Arrays.stream(ProductServiceImpl.class.getDeclaredConstructors())
                .max(java.util.Comparator.comparingInt(Constructor::getParameterCount))
                .orElseThrow(IllegalStateException::new);
        constructor.setAccessible(true);
        Class<?>[] parameterTypes = constructor.getParameterTypes();
        Object[] arguments = new Object[parameterTypes.length];
        for (int index = 0; index < parameterTypes.length; index++) {
            if (parameterTypes[index] == ProductMapper.class) {
                arguments[index] = productMapper;
            } else if (parameterTypes[index] == ProductEsService.class) {
                arguments[index] = productEsService;
            } else {
                arguments[index] = mock(parameterTypes[index]);
            }
        }
        productService = (ProductServiceImpl) constructor.newInstance(arguments);
    }

    @Test
    void deleteProductPhysicallyDeletesEsDocumentAfterMysqlCommit() {
        long productId = 1001L;
        long userId = 525L;
        Product product = new Product();
        product.setId(productId);
        product.setCreateUserId(userId);
        product.setStatus(1);
        product.setDeleted(0);
        when(productMapper.selectById(productId)).thenReturn(product);
        when(productMapper.deleteById(productId)).thenReturn(1);

        TransactionSynchronizationManager.initSynchronization();
        try {
            assertTrue(productService.deleteProduct(productId, userId));
            verify(productEsService, never()).deleteProduct(productId);

            TransactionSynchronizationUtils.triggerAfterCommit();

            verify(productEsService).deleteProduct(productId);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void batchDeleteProductsImmediatelyDeletesEsDocumentsWithoutActiveTransaction() {
        long userId = 525L;
        List<Long> productIds = Arrays.asList(1001L, 1002L);
        when(productMapper.selectBatchIds(productIds)).thenReturn(Arrays.asList(
                product(1001L, userId),
                product(1002L, userId)
        ));
        when(productMapper.batchUpdateDeletedByIdsAndCreateUserId(
                anyCollection(), eq(userId), eq(1), any(LocalDateTime.class)))
                .thenReturn(productIds.size());

        Map<String, Object> result = productService.batchDeleteProducts(productIds, userId);

        assertEquals(productIds.size(), result.get("successCount"));
        assertEquals(0, result.get("failedCount"));
        verify(productEsService).deleteProducts(productIds);
    }

    @Test
    void batchDeleteProductsWaitsForMysqlCommitWhenTransactionSynchronizationIsActive() {
        long userId = 525L;
        List<Long> productIds = Arrays.asList(1001L, 1002L);
        when(productMapper.selectBatchIds(productIds)).thenReturn(Arrays.asList(
                product(1001L, userId),
                product(1002L, userId)
        ));
        when(productMapper.batchUpdateDeletedByIdsAndCreateUserId(
                anyCollection(), eq(userId), eq(1), any(LocalDateTime.class)))
                .thenReturn(productIds.size());

        TransactionSynchronizationManager.initSynchronization();
        try {
            productService.batchDeleteProductsSingleRun(productIds, userId, LocalDateTime.now());
            verify(productEsService, never()).deleteProducts(anyList());

            TransactionSynchronizationUtils.triggerAfterCommit();

            verify(productEsService).deleteProducts(productIds);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private Product product(long productId, long userId) {
        Product product = new Product();
        product.setId(productId);
        product.setCreateUserId(userId);
        product.setStatus(1);
        product.setDeleted(0);
        return product;
    }
}
