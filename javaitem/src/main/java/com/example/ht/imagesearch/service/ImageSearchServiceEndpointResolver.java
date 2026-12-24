package com.example.ht.imagesearch.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.mapper.ImageSearchServiceConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Resolves the Python image-search API endpoint shared by product search and admin statistics.
 *
 * <p>The database configuration is cached briefly to avoid adding a query to every image-search
 * request. CRUD operations explicitly evict the cache, so normal management changes take effect
 * immediately without restarting Java.</p>
 */
@Service
@RequiredArgsConstructor
public class ImageSearchServiceEndpointResolver {

    private static final long CACHE_TTL_MS = 5000L;

    private final ImageSearchServiceConfigMapper configMapper;
    private final ImageSearchClientConfig fallbackConfig;

    private volatile CacheEntry cached;

    /**
     * Resolve either an explicitly selected service or the enabled default and
     * apply the same runtime URL override policy to both paths.
     */
    public ImageSearchServiceConfig resolve(Long serviceId) {
        if (serviceId == null) {
            return resolveDefault();
        }
        ImageSearchServiceConfig config = configMapper.selectById(serviceId);
        return config == null ? null : prepareEndpoint(config);
    }

    public ImageSearchServiceConfig resolveDefault() {
        long now = System.currentTimeMillis();
        CacheEntry current = cached;
        if (current != null && current.expiresAt > now) {
            return copy(current.config);
        }
        synchronized (this) {
            current = cached;
            if (current == null || current.expiresAt <= now) {
                ImageSearchServiceConfig resolved = loadDefault();
                current = new CacheEntry(copy(resolved), now + CACHE_TTL_MS);
                cached = current;
            }
        }
        return copy(current.config);
    }

    public void evict() {
        cached = null;
    }

    public String resolveEmbeddingsPath(ImageSearchServiceConfig serviceConfig) {
        String productsPath = serviceConfig == null ? null : serviceConfig.getSearchProductsPath();
        if (StringUtils.hasText(productsPath)) {
            String normalized = normalizePath(productsPath);
            if (normalized.endsWith("/products")) {
                return normalized.substring(0, normalized.length() - "/products".length()) + "/embeddings";
            }
        }
        return normalizePath(fallbackConfig.getSearchEmbeddingsPath());
    }

    private ImageSearchServiceConfig loadDefault() {
        List<ImageSearchServiceConfig> configs = configMapper.selectList(
                new LambdaQueryWrapper<ImageSearchServiceConfig>()
                        .orderByDesc(ImageSearchServiceConfig::getIsDefault)
                        .orderByAsc(ImageSearchServiceConfig::getId)
        );
        if (configs == null || configs.isEmpty()) {
            return fallbackEndpoint();
        }
        for (ImageSearchServiceConfig config : configs) {
            if (Boolean.TRUE.equals(config.getEnabled())) {
                return prepareEndpoint(config);
            }
        }
        throw new IllegalStateException("未启用搜图服务配置");
    }

    private ImageSearchServiceConfig fallbackEndpoint() {
        if (!StringUtils.hasText(fallbackConfig.getBaseUrl())) {
            throw new IllegalStateException("未配置搜图服务地址");
        }
        ImageSearchServiceConfig config = new ImageSearchServiceConfig();
        config.setServiceName("环境变量搜图服务");
        config.setServiceCode("legacy-env");
        config.setBaseUrl(trimTrailingSlash(effectiveBaseUrl(fallbackConfig.getBaseUrl())));
        config.setSearchProductsPath(normalizePath(fallbackConfig.getSearchProductsPath()));
        config.setEnabled(Boolean.TRUE);
        config.setIsDefault(Boolean.TRUE);
        config.setTimeoutMs(3000);
        return config;
    }

    private ImageSearchServiceConfig prepareEndpoint(ImageSearchServiceConfig source) {
        ImageSearchServiceConfig config = copy(source);
        config.setBaseUrl(effectiveBaseUrl(config.getBaseUrl()));
        validateEndpoint(config);
        return config;
    }

    private String effectiveBaseUrl(String databaseBaseUrl) {
        String override = fallbackConfig.getBaseUrlOverride();
        return StringUtils.hasText(override) ? override.trim() : databaseBaseUrl;
    }

    private void validateEndpoint(ImageSearchServiceConfig config) {
        if (!StringUtils.hasText(config.getBaseUrl())) {
            throw new IllegalStateException("默认搜图服务地址为空");
        }
        String baseUrl = config.getBaseUrl().trim().toLowerCase();
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            throw new IllegalStateException("默认搜图服务地址必须使用 HTTP 或 HTTPS");
        }
        config.setBaseUrl(trimTrailingSlash(config.getBaseUrl()));
        config.setSearchProductsPath(normalizePath(config.getSearchProductsPath()));
    }

    private static String normalizePath(String path) {
        String value = path == null ? "" : path.trim();
        return value.startsWith("/") ? value : "/" + value;
    }

    private static String trimTrailingSlash(String value) {
        return value == null ? null : value.trim().replaceAll("/+$", "");
    }

    private static ImageSearchServiceConfig copy(ImageSearchServiceConfig source) {
        ImageSearchServiceConfig target = new ImageSearchServiceConfig();
        target.setId(source.getId());
        target.setServiceName(source.getServiceName());
        target.setServiceCode(source.getServiceCode());
        target.setBaseUrl(source.getBaseUrl());
        target.setSearchProductsPath(source.getSearchProductsPath());
        target.setEnabled(source.getEnabled());
        target.setIsDefault(source.getIsDefault());
        target.setTimeoutMs(source.getTimeoutMs());
        target.setRemark(source.getRemark());
        target.setCreateTime(source.getCreateTime());
        target.setUpdateTime(source.getUpdateTime());
        return target;
    }

    private static final class CacheEntry {
        private final ImageSearchServiceConfig config;
        private final long expiresAt;

        private CacheEntry(ImageSearchServiceConfig config, long expiresAt) {
            this.config = config;
            this.expiresAt = expiresAt;
        }
    }
}
