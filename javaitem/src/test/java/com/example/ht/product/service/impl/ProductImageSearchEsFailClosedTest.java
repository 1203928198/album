package com.example.ht.product.service.impl;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.es.ShopProductElasticsearchClient;
import com.example.ht.dto.ProductImageSearchDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductImageSearchEsFailClosedTest {

    private ShopProductElasticsearchClient shopProductClient;
    private ProductServiceImpl productService;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setProductStore("es");
        // The legacy fallback flag may remain enabled for association reads,
        // but it must never make the configured product index fall back to MySQL.
        config.setElasticsearchFallbackEnabled(true);
        shopProductClient = mock(ShopProductElasticsearchClient.class);

        Constructor<?> constructor = Arrays.stream(ProductServiceImpl.class.getDeclaredConstructors())
                .max(java.util.Comparator.comparingInt(Constructor::getParameterCount))
                .orElseThrow(IllegalStateException::new);
        constructor.setAccessible(true);
        Class<?>[] parameterTypes = constructor.getParameterTypes();
        Object[] arguments = new Object[parameterTypes.length];
        for (int index = 0; index < parameterTypes.length; index++) {
            if (parameterTypes[index] == ImageSearchClientConfig.class) {
                arguments[index] = config;
            } else if (parameterTypes[index] == ShopProductElasticsearchClient.class) {
                arguments[index] = shopProductClient;
            } else {
                arguments[index] = mock(parameterTypes[index]);
            }
        }
        productService = (ProductServiceImpl) constructor.newInstance(arguments);
    }

    @Test
    void esProductStorePropagatesShopProductFailureWithoutMysqlFallback() {
        IllegalStateException expected = new IllegalStateException("products unavailable");
        when(shopProductClient.findFilterProjectionByIds(anyList())).thenThrow(expected);

        IllegalStateException actual = assertThrows(IllegalStateException.class, () ->
                ReflectionTestUtils.invokeMethod(
                        productService,
                        "loadImageSearchProducts",
                        Collections.singletonList(100L),
                        Collections.singleton(7L),
                        new ProductImageSearchDTO()
                ));

        assertSame(expected, actual);
    }
}
