package com.example.ht.imagesearch.service;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.mapper.ImageSearchServiceConfigMapper;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageSearchServiceEndpointResolverTest {

    @Test
    void usesEnabledDefaultConfigurationAndDerivesEmbeddingPath() {
        ImageSearchServiceConfigMapper mapper = mock(ImageSearchServiceConfigMapper.class);
        ImageSearchServiceConfig disabledDefault = config(1L, "https://disabled.test", false, true);
        ImageSearchServiceConfig enabledDefault = config(2L, "https://active.test/", true, true);
        ImageSearchServiceConfig enabledFallback = config(3L, "https://fallback.test", true, false);
        when(mapper.selectList(any())).thenReturn(Arrays.asList(
                disabledDefault,
                enabledDefault,
                enabledFallback
        ));

        ImageSearchServiceEndpointResolver resolver = new ImageSearchServiceEndpointResolver(
                mapper,
                fallbackConfig("https://legacy.test")
        );

        ImageSearchServiceConfig resolved = resolver.resolveDefault();

        assertEquals(2L, resolved.getId());
        assertEquals("https://active.test", resolved.getBaseUrl());
        assertEquals("/image-proud/search/embeddings", resolver.resolveEmbeddingsPath(resolved));
        resolver.resolveDefault();
        verify(mapper, times(1)).selectList(any());
    }

    @Test
    void emptyTableUsesLegacyEnvironmentForRollingUpgradeCompatibility() {
        ImageSearchServiceConfigMapper mapper = mock(ImageSearchServiceConfigMapper.class);
        when(mapper.selectList(any())).thenReturn(Collections.emptyList());
        ImageSearchServiceEndpointResolver resolver = new ImageSearchServiceEndpointResolver(
                mapper,
                fallbackConfig("https://legacy.test/")
        );

        ImageSearchServiceConfig resolved = resolver.resolveDefault();

        assertEquals("https://legacy.test", resolved.getBaseUrl());
        assertEquals("/search/products", resolved.getSearchProductsPath());
    }

    @Test
    void configuredButFullyDisabledFailsClosed() {
        ImageSearchServiceConfigMapper mapper = mock(ImageSearchServiceConfigMapper.class);
        when(mapper.selectList(any())).thenReturn(Collections.singletonList(
                config(1L, "https://disabled.test", false, true)
        ));
        ImageSearchServiceEndpointResolver resolver = new ImageSearchServiceEndpointResolver(
                mapper,
                fallbackConfig("https://legacy.test")
        );

        IllegalStateException error = assertThrows(IllegalStateException.class, resolver::resolveDefault);

        assertEquals("未启用搜图服务配置", error.getMessage());
    }

    @Test
    void evictionMakesChangedConfigurationEffectiveImmediately() {
        ImageSearchServiceConfigMapper mapper = mock(ImageSearchServiceConfigMapper.class);
        when(mapper.selectList(any()))
                .thenReturn(Collections.singletonList(config(1L, "https://first.test", true, true)))
                .thenReturn(Collections.singletonList(config(2L, "https://second.test", true, true)));
        ImageSearchServiceEndpointResolver resolver = new ImageSearchServiceEndpointResolver(
                mapper,
                fallbackConfig("https://legacy.test")
        );

        assertEquals("https://first.test", resolver.resolveDefault().getBaseUrl());
        resolver.evict();
        assertEquals("https://second.test", resolver.resolveDefault().getBaseUrl());
        verify(mapper, times(2)).selectList(any());
    }

    @Test
    void explicitServiceUsesRuntimeBaseUrlOverrideWithoutChangingDatabaseRecord() {
        ImageSearchServiceConfigMapper mapper = mock(ImageSearchServiceConfigMapper.class);
        ImageSearchServiceConfig databaseConfig = config(
                1L,
                "http://127.0.0.1:18000",
                true,
                true
        );
        when(mapper.selectById(1L)).thenReturn(databaseConfig);
        ImageSearchClientConfig clientConfig = fallbackConfig("https://legacy.test");
        clientConfig.setBaseUrlOverride("https://remote.test/");
        ImageSearchServiceEndpointResolver resolver = new ImageSearchServiceEndpointResolver(
                mapper,
                clientConfig
        );

        ImageSearchServiceConfig resolved = resolver.resolve(1L);

        assertEquals("https://remote.test", resolved.getBaseUrl());
        assertEquals("http://127.0.0.1:18000", databaseConfig.getBaseUrl());
    }

    private ImageSearchServiceConfig config(
            Long id,
            String baseUrl,
            boolean enabled,
            boolean isDefault
    ) {
        ImageSearchServiceConfig config = new ImageSearchServiceConfig();
        config.setId(id);
        config.setServiceName("service-" + id);
        config.setServiceCode("service-" + id);
        config.setBaseUrl(baseUrl);
        config.setSearchProductsPath("/image-proud/search/products");
        config.setEnabled(enabled);
        config.setIsDefault(isDefault);
        config.setTimeoutMs(3000);
        return config;
    }

    private ImageSearchClientConfig fallbackConfig(String baseUrl) {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setBaseUrl(baseUrl);
        config.setSearchProductsPath("/search/products");
        config.setSearchEmbeddingsPath("/search/embeddings");
        return config;
    }
}
