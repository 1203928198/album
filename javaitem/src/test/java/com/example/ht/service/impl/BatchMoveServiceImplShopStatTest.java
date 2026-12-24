package com.example.ht.service.impl;

import com.example.ht.dto.moveProducts.MoveRequest;
import com.example.ht.dto.moveProducts.Product;
import com.example.ht.entity.SysProduct;
import com.example.ht.product.mapper.AdminTaskRecordMapper;
import com.example.ht.service.impl.move.MoveService;
import com.example.ht.service.impl.move.MoveTaskQueue;
import com.example.ht.service.impl.move.ProductService;
import com.example.ht.user.service.UserSettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BatchMoveServiceImplShopStatTest {

    private BatchMoveServiceImpl service;
    private MoveService moveService;
    private MoveTaskQueue moveTaskQueue;
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    void setUp() throws Exception {
        service = new BatchMoveServiceImpl();
        moveService = mock(MoveService.class);
        moveTaskQueue = mock(MoveTaskQueue.class);
        redisTemplate = mock(StringRedisTemplate.class);
        UserSettingsService userSettingsService = mock(UserSettingsService.class);
        ProductService productService = mock(ProductService.class);
        AdminTaskRecordMapper adminTaskRecordMapper = mock(AdminTaskRecordMapper.class);

        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(redisTemplate.hasKey(any())).thenReturn(false);
        when(moveTaskQueue.getBatchSize()).thenReturn(1);
        when(moveTaskQueue.getBatchSleepMs()).thenReturn(0L);
        when(moveService.batchCreateDocIds(anyList(), anyLong())).thenReturn(Collections.emptyMap());
        when(moveService.buildSysProductWithDocIds(
                any(Product.class), any(), any(), anyLong(), anyBoolean(),anyBoolean(), any()))
                .thenReturn(new SysProduct());
        // 未选分类（custom + 空 customCategoryIds）会走 productService.fetchTags 取分类，
        // 返回空分类结果，让同步流程落到「无分类，直接插入商品」分支
        when(productService.fetchTags(anyString())).thenReturn(new ProductService.TagResult());

        ReflectionTestUtils.setField(service, "moveService", moveService);
        ReflectionTestUtils.setField(service, "moveTaskQueue", moveTaskQueue);
        ReflectionTestUtils.setField(service, "stringRedisTemplate", redisTemplate);
        ReflectionTestUtils.setField(service, "userSettingsService", userSettingsService);
        ReflectionTestUtils.setField(service, "productService", productService);
        ReflectionTestUtils.setField(service, "adminTaskRecordMapper", adminTaskRecordMapper);
    }

    @Test
    void syncMovePublishesOneShopStatRebuildAfterAllPersistenceBatches() throws Exception {
        long userId = 1054L;
        MoveRequest request = new MoveRequest();
        request.setUserId(userId);
        request.setResourceUrl("https://example.test/shop");
        request.setCategoryMode("custom");
        request.setCustomCategoryIds(Collections.emptyList());

        Product first = mock(Product.class);
        Product second = mock(Product.class);
        when(first.copy()).thenReturn(first);
        when(second.copy()).thenReturn(second);

        service.syncMove(request, Arrays.asList(first, second), userId, false, "album-1");

        verify(moveService, times(2)).upsertBatch(anyList(), eq(userId));
        verify(moveService, times(1)).publishShopStatRebuildAfterMove(userId);
    }

    @Test
    void syncMoveDoesNotPublishShopStatRebuildWhenThereAreNoProducts() throws Exception {
        long userId = 1054L;
        MoveRequest request = new MoveRequest();
        request.setUserId(userId);
        request.setResourceUrl("https://example.test/shop");
        request.setCategoryMode("custom");
        request.setCustomCategoryIds(Collections.emptyList());

        service.syncMove(request, Collections.emptyList(), userId, false, "album-1");

        verify(moveService, never()).publishShopStatRebuildAfterMove(anyLong());
    }
}
