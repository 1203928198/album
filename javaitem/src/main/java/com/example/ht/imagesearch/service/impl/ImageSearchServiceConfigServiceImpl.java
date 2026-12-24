package com.example.ht.imagesearch.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.mapper.ImageSearchServiceConfigMapper;
import com.example.ht.imagesearch.service.ImageSearchServiceConfigService;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ImageSearchServiceConfigServiceImpl
        extends ServiceImpl<ImageSearchServiceConfigMapper, ImageSearchServiceConfig>
        implements ImageSearchServiceConfigService {

    private final ImageSearchServiceEndpointResolver endpointResolver;
    private final ObjectMapper objectMapper;

    @Override
    public List<ImageSearchServiceConfig> listAll() {
        return list(new LambdaQueryWrapper<ImageSearchServiceConfig>()
                .orderByAsc(ImageSearchServiceConfig::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ImageSearchServiceConfig createConfig(ImageSearchServiceConfig config) {
        normalize(config);
        validateConfig(config, null);
        save(config);
        maintainDefault(config.getId());
        endpointResolver.evict();
        return getById(config.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ImageSearchServiceConfig updateConfig(Long id, ImageSearchServiceConfig config) {
        ImageSearchServiceConfig existing = requireExisting(id);
        config.setId(id);
        config.setServiceCode(existing.getServiceCode());
        normalize(config);
        validateConfig(config, id);
        updateById(config);
        maintainDefault(id);
        endpointResolver.evict();
        return getById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(Long id) {
        requireExisting(id);
        removeById(id);
        maintainDefault(null);
        endpointResolver.evict();
    }

    @Override
    public void testConnection(Long id) {
        ImageSearchServiceConfig config = resolveEndpoint(id);
        String url = buildTestUrl(config);
        int timeout = config.getTimeoutMs() == null ? 3000 : config.getTimeoutMs();
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(timeout);
            connection.setReadTimeout(timeout);
            connection.setRequestMethod("GET");
            connection.connect();
            int status = connection.getResponseCode();
            if (status >= 500) {
                throw new IllegalStateException("服务返回异常状态码: " + status);
            }
        } catch (Exception e) {
            throw new IllegalStateException("无法连接搜图服务: " + url + "，" + e.getMessage(), e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    @Override
    public Map<String, Object> getStatus(Long id) {
        ImageSearchServiceConfig config = resolveEndpoint(id);
        String url = buildHealthUrl(config);
        int timeout = config.getTimeoutMs() == null ? 3000 : config.getTimeoutMs();
        long start = System.currentTimeMillis();
        Map<String, Object> status = new HashMap<String, Object>();
        status.put("url", url);
        status.put("ok", false);

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(timeout);
            connection.setReadTimeout(timeout);
            connection.setRequestMethod("GET");
            connection.connect();

            int httpStatus = connection.getResponseCode();
            String body = readBody(httpStatus >= 400 ? connection.getErrorStream() : connection.getInputStream());
            Map<String, Object> health = parseHealthBody(body);
            boolean serviceOk = httpStatus >= 200 && httpStatus < 300
                    && Boolean.TRUE.equals(health.get("ok"));

            status.put("ok", serviceOk);
            status.put("httpStatus", httpStatus);
            status.put("apiStatus", valueOrDefault(
                    health.get("status"),
                    serviceOk ? "active" : "error"
            ));
            status.put("apiNodeIp", health.get("node_ip"));
            status.put("apiVersion", health.get("version"));
            status.put("startedAt", health.get("started_at"));
            status.put("uptimeSeconds", health.get("uptime_seconds"));
            status.put("lastHeartbeatTime", health.get("last_heartbeat_time"));
            status.put("mysqlOk", valueOrDefault(health.get("mysql_ok"), extractBoolean(body, "mysql_ok")));
            status.put("qdrantOk", valueOrDefault(health.get("qdrant_ok"), extractBoolean(body, "qdrant_ok")));
            status.put("admission", health.get("admission"));
            status.put("queryRegions", health.get("query_regions"));
            status.put("keepWarm", health.get("keep_warm"));
            status.put("body", body);
            status.put("responseTimeMs", System.currentTimeMillis() - start);
            if (!serviceOk) {
                status.put("error", "健康检查未通过");
            }
        } catch (Exception e) {
            status.put("error", e.getMessage());
            status.put("responseTimeMs", System.currentTimeMillis() - start);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
        return status;
    }

    /**
     * Management probes must use the same effective endpoint as real image-search traffic.
     * The persisted URL can be a container/internal address, while local development or
     * deployment may provide a runtime override through ImageSearchClientConfig.
     */
    private ImageSearchServiceConfig resolveEndpoint(Long id) {
        requireExisting(id);
        ImageSearchServiceConfig config = endpointResolver.resolve(id);
        if (config == null) {
            throw new IllegalArgumentException("搜图服务配置不存在");
        }
        return config;
    }

    private ImageSearchServiceConfig requireExisting(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID不能为空");
        }
        ImageSearchServiceConfig config = getById(id);
        if (config == null) {
            throw new IllegalArgumentException("搜图服务配置不存在");
        }
        return config;
    }

    private void normalize(ImageSearchServiceConfig config) {
        if (config.getServiceName() != null) {
            config.setServiceName(config.getServiceName().trim());
        }
        if (config.getServiceCode() != null) {
            config.setServiceCode(config.getServiceCode().trim());
        }
        if (config.getBaseUrl() != null) {
            config.setBaseUrl(config.getBaseUrl().trim().replaceAll("/+$", ""));
        }
        if (!StringUtils.hasText(config.getSearchProductsPath())) {
            config.setSearchProductsPath("/image-proud/search/products");
        } else {
            String path = config.getSearchProductsPath().trim();
            config.setSearchProductsPath(path.startsWith("/") ? path : "/" + path);
        }
        if (config.getEnabled() == null) {
            config.setEnabled(Boolean.TRUE);
        }
        if (config.getIsDefault() == null) {
            config.setIsDefault(Boolean.FALSE);
        }
        if (Boolean.TRUE.equals(config.getIsDefault())) {
            config.setEnabled(Boolean.TRUE);
        }
        if (config.getTimeoutMs() == null || config.getTimeoutMs() <= 0) {
            config.setTimeoutMs(3000);
        }
    }

    private void maintainDefault(Long preferredId) {
        ImageSearchServiceConfig preferred = preferredId == null ? null : getById(preferredId);
        if (preferred != null && Boolean.TRUE.equals(preferred.getEnabled())
                && Boolean.TRUE.equals(preferred.getIsDefault())) {
            update(new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ImageSearchServiceConfig>()
                    .ne(ImageSearchServiceConfig::getId, preferredId)
                    .set(ImageSearchServiceConfig::getIsDefault, Boolean.FALSE));
            return;
        }

        List<ImageSearchServiceConfig> defaults = list(
                new LambdaQueryWrapper<ImageSearchServiceConfig>()
                        .eq(ImageSearchServiceConfig::getEnabled, Boolean.TRUE)
                        .eq(ImageSearchServiceConfig::getIsDefault, Boolean.TRUE)
                        .orderByAsc(ImageSearchServiceConfig::getId)
        );
        if (!defaults.isEmpty()) {
            Long retainedId = defaults.get(0).getId();
            update(new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ImageSearchServiceConfig>()
                    .ne(ImageSearchServiceConfig::getId, retainedId)
                    .set(ImageSearchServiceConfig::getIsDefault, Boolean.FALSE));
            return;
        }

        List<ImageSearchServiceConfig> enabledConfigs = list(
                new LambdaQueryWrapper<ImageSearchServiceConfig>()
                        .eq(ImageSearchServiceConfig::getEnabled, Boolean.TRUE)
                        .orderByAsc(ImageSearchServiceConfig::getId)
                        .last("LIMIT 1")
        );
        if (!enabledConfigs.isEmpty()) {
            update(new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ImageSearchServiceConfig>()
                    .eq(ImageSearchServiceConfig::getId, enabledConfigs.get(0).getId())
                    .set(ImageSearchServiceConfig::getIsDefault, Boolean.TRUE));
        }
    }

    private void validateConfig(ImageSearchServiceConfig config, Long currentId) {
        if (!StringUtils.hasText(config.getServiceName())) {
            throw new IllegalArgumentException("服务名称不能为空");
        }
        if (!StringUtils.hasText(config.getServiceCode())) {
            throw new IllegalArgumentException("服务编码不能为空");
        }
        if (!StringUtils.hasText(config.getBaseUrl())) {
            throw new IllegalArgumentException("服务地址不能为空");
        }
        if (!config.getBaseUrl().startsWith("http://") && !config.getBaseUrl().startsWith("https://")) {
            throw new IllegalArgumentException("服务地址必须以 http:// 或 https:// 开头");
        }

        LambdaQueryWrapper<ImageSearchServiceConfig> wrapper = new LambdaQueryWrapper<ImageSearchServiceConfig>()
                .eq(ImageSearchServiceConfig::getServiceCode, config.getServiceCode());
        if (currentId != null) {
            wrapper.ne(ImageSearchServiceConfig::getId, currentId);
        }
        if (count(wrapper) > 0) {
            throw new IllegalArgumentException("服务编码已存在");
        }
    }

    private String buildTestUrl(ImageSearchServiceConfig config) {
        return config.getBaseUrl() + config.getSearchProductsPath();
    }

    private String buildHealthUrl(ImageSearchServiceConfig config) {
        String path = config.getSearchProductsPath();
        if (!StringUtils.hasText(path)) {
            return config.getBaseUrl() + "/health";
        }
        String normalized = path.startsWith("/") ? path : "/" + path;
        int searchIndex = normalized.indexOf("/search/");
        if (searchIndex > 0) {
            return config.getBaseUrl() + normalized.substring(0, searchIndex) + "/health";
        }
        return config.getBaseUrl() + "/health";
    }

    private String readBody(InputStream inputStream) throws Exception {
        if (inputStream == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            builder.append(line);
        }
        return builder.toString();
    }

    private Map<String, Object> parseHealthBody(String body) {
        if (!StringUtils.hasText(body)) {
            return new HashMap<String, Object>();
        }
        try {
            return objectMapper.readValue(body, new TypeReference<Map<String, Object>>() { });
        } catch (Exception ignored) {
            return new HashMap<String, Object>();
        }
    }

    private Object valueOrDefault(Object value, Object fallback) {
        return value == null ? fallback : value;
    }

    private Boolean extractBoolean(String body, String key) {
        if (!StringUtils.hasText(body)) {
            return null;
        }
        String compact = body.replace(" ", "");
        if (compact.contains("\"" + key + "\":true")) {
            return Boolean.TRUE;
        }
        if (compact.contains("\"" + key + "\":false")) {
            return Boolean.FALSE;
        }
        return null;
    }
}
