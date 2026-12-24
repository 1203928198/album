package com.example.ht.product.service.impl;

import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.ShareLogMapper;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductShareRecordMapper;
import com.example.ht.product.service.ProductShareLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 商品分享功能测试
 *
 * @author yezhouyuan
 * @since 2026-07-26
 */
public class ProductShareServiceTest {

    private static final Long TEST_USER_ID = 1054L;
    private static final Long TEST_PRODUCT_ID = 4306855L;

    private ProductMapper productMapper;
    private ProductShareRecordMapper shareRecordMapper;
    private ShareLogMapper shareLogMapper;
    private ProductServiceImpl productService;

    @BeforeEach
    void setUp() {
        productMapper = mock(ProductMapper.class);
        shareRecordMapper = mock(ProductShareRecordMapper.class);
        shareLogMapper = mock(ShareLogMapper.class);

        when(shareRecordMapper.insertOrUpdate(anyLong(), anyLong())).thenReturn(1);

        // Keep the share-record dependency in its constructor position; unrelated collaborators are not used here.
        // 注：构造器新增 UserAvatarResolver（第 5 个）后本用例未同步，缺失一个实参 → testCompile 失败；
        // 这里按 ProductServiceImpl 的字段顺序补齐并修正序号注释。
        productService = new ProductServiceImpl(
                productMapper,       // 1  ProductMapper
                null,                // 2  ProductSourceUserMapper
                null,                // 3  UserMapper
                null,                // 4  UserInfoCacheService
                null,                // 5  UserAvatarResolver
                null,                // 6  ImageSearchService
                null,                // 7  VectorImageSearchClient
                null,                // 8  ImageSearchClientConfig
                null,                // 9  ImageSearchAssociationResolver
                null,                // 10 ShopProductElasticsearchClient
                null,                // 11 ProductSpecService
                null,                // 12 ProductSpecMapper
                null,                // 13 DeliveryTemplateService
                null,                // 14 ProductDeliveryTemplateBindingRepository
                null,                // 15 ProductCollectionMapper
                null,                // 16 UserFollowMapper
                null,                // 17 ProductPriceService
                null,                // 18 CustomerTagMemberMapper
                null,                // 19 ProductCategoryMapper
                null,                // 20 SysDocService
                null,                // 21 SystemConfigService
                null,                // BadgeUrlResolver（分享记录测试不使用）
                null,                // 22 ProductDocIndexService
                null,                // 23 CartCacheService
                null,                // 24 ApplicationEventPublisher
                null,                // 25 WxContentSecurityService
                null,                // 26 PushNotificationService
                null,                // 27 PushLogMapper
                null,                // 28 AdminPackageService
                null,                // 29 UserStorageService
                null,                // 30 AdminMemberAgentCardMapper
                null,                // 31 AdminPackageCardService
                shareRecordMapper,   // 32 ProductShareRecordMapper
                new ProductShareLogService(shareLogMapper), // 33 ProductShareLogService（share_log 分享埋点）
                null,                // 34 ElasticsearchConfig
                null,                // 35 ProductEsService
                null                 // 36 Executor
        );
    }

    @Test
    void shouldShareProductSuccessfully() {
        Product product = new Product();
        product.setId(TEST_PRODUCT_ID);
        product.setDeleted(0);

        when(productMapper.selectById(TEST_PRODUCT_ID)).thenReturn(product);

        boolean result = productService.shareProduct(TEST_USER_ID, TEST_PRODUCT_ID);

        assertTrue(result);
        verify(productMapper).selectById(TEST_PRODUCT_ID);
        verify(shareRecordMapper).insertOrUpdate(TEST_USER_ID, TEST_PRODUCT_ID);
    }

    @Test
    void shouldThrowWhenProductNotFound() {
        when(productMapper.selectById(TEST_PRODUCT_ID)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                productService.shareProduct(TEST_USER_ID, TEST_PRODUCT_ID));

        assertEquals("商品不存在", ex.getMessage());
        verify(shareRecordMapper, never()).insertOrUpdate(anyLong(), anyLong());
    }

    @Test
    void shouldThrowWhenProductDeleted() {
        Product deletedProduct = new Product();
        deletedProduct.setId(TEST_PRODUCT_ID);
        deletedProduct.setDeleted(1);

        when(productMapper.selectById(TEST_PRODUCT_ID)).thenReturn(deletedProduct);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                productService.shareProduct(TEST_USER_ID, TEST_PRODUCT_ID));

        assertEquals("商品不存在", ex.getMessage());
        verify(shareRecordMapper, never()).insertOrUpdate(anyLong(), anyLong());
    }

    @Test
    void shouldAllowMultipleSharesForSameProduct() {
        Product product = new Product();
        product.setId(TEST_PRODUCT_ID);
        product.setDeleted(0);

        when(productMapper.selectById(TEST_PRODUCT_ID)).thenReturn(product);

        assertTrue(productService.shareProduct(TEST_USER_ID, TEST_PRODUCT_ID));
        assertTrue(productService.shareProduct(TEST_USER_ID, TEST_PRODUCT_ID));

        // 每次调用 insertOrUpdate（ON DUPLICATE KEY UPDATE 幂等）
        verify(shareRecordMapper, times(2)).insertOrUpdate(TEST_USER_ID, TEST_PRODUCT_ID);
    }
}
