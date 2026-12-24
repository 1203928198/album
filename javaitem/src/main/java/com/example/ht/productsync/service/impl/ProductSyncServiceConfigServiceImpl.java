package com.example.ht.productsync.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.productsync.entity.ProductSyncServiceConfig;
import com.example.ht.productsync.mapper.ProductSyncServiceConfigMapper;
import com.example.ht.productsync.service.ProductSyncServiceConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSyncServiceConfigServiceImpl extends ServiceImpl<ProductSyncServiceConfigMapper, ProductSyncServiceConfig>
        implements ProductSyncServiceConfigService {

    private static final int DEFAULT_TIMEOUT_MS = 3000;

    @Override
    public List<ProductSyncServiceConfig> listAll() {
        LambdaQueryWrapper<ProductSyncServiceConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(ProductSyncServiceConfig::getId);
        return list(wrapper);
    }

    @Override
    public ProductSyncServiceConfig createConfig(ProductSyncServiceConfig config) {
        if (config == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "配置不能为空");
        }
        validate(config);
        // 服务编码唯一校验
        long count = count(new LambdaQueryWrapper<ProductSyncServiceConfig>()
                .eq(ProductSyncServiceConfig::getServiceCode, config.getServiceCode()));
        if (count > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "服务编码已存在: " + config.getServiceCode());
        }
        if (config.getEnabled() == null) {
            config.setEnabled(1);
        }
        if (config.getTimeoutMs() == null || config.getTimeoutMs() <= 0) {
            config.setTimeoutMs(DEFAULT_TIMEOUT_MS);
        }
        save(config);
        return config;
    }

    @Override
    public void updateConfig(Long id, ProductSyncServiceConfig config) {
        if (id == null || config == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }
        ProductSyncServiceConfig exist = getById(id);
        if (exist == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "配置不存在: " + id);
        }
        validate(config);
        // 服务编码唯一校验（排除自身）
        long count = count(new LambdaQueryWrapper<ProductSyncServiceConfig>()
                .eq(ProductSyncServiceConfig::getServiceCode, config.getServiceCode())
                .ne(ProductSyncServiceConfig::getId, id));
        if (count > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "服务编码已存在: " + config.getServiceCode());
        }
        config.setId(id);
        updateById(config);
    }

    @Override
    public void deleteConfig(Long id) {
        ProductSyncServiceConfig exist = getById(id);
        if (exist == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "配置不存在: " + id);
        }
        removeById(id);
    }

    @Override
    public Map<String, Object> testConnection(Long id) {
        ProductSyncServiceConfig config = getById(id);
        if (config == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "配置不存在: " + id);
        }
        int timeout = config.getTimeoutMs() == null || config.getTimeoutMs() <= 0
                ? DEFAULT_TIMEOUT_MS : config.getTimeoutMs();
        String url = trimTrailingSlash(config.getBaseUrl()) + normalizePath(config.getSyncProductsPath());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("serviceId", config.getId());
        result.put("serviceName", config.getServiceName());
        result.put("url", url);
        long start = System.currentTimeMillis();
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(timeout);
            conn.setReadTimeout(timeout);
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(false);
            int code = conn.getResponseCode();
            // 读响应体（限制大小），便于排查
            String body = readBody(conn, code);
            long cost = System.currentTimeMillis() - start;
            boolean success = code >= 200 && code < 300;
            result.put("success", success);
            result.put("statusCode", code);
            result.put("costMs", cost);
            result.put("message", success ? "连接成功" : "连接失败，HTTP " + code);
            result.put("response", body);
            return result;
        } catch (Exception e) {
            long cost = System.currentTimeMillis() - start;
            result.put("success", false);
            result.put("statusCode", 0);
            result.put("costMs", cost);
            result.put("message", "连接失败: " + e.getMessage());
            log.warn("产品同步服务测试连接失败: url={}", url, e);
            return result;
        }
    }

    private void validate(ProductSyncServiceConfig config) {
        if (isBlank(config.getServiceName())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "服务名称不能为空");
        }
        if (isBlank(config.getServiceCode())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "服务编码不能为空");
        }
        if (isBlank(config.getBaseUrl())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "服务地址不能为空");
        }
        if (isBlank(config.getSyncProductsPath())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "同步接口路径不能为空");
        }
    }

    private String trimTrailingSlash(String url) {
        if (url == null) {
            return "";
        }
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    private String normalizePath(String path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
        return path.startsWith("/") ? path : "/" + path;
    }

    private String readBody(HttpURLConnection conn, int code) {
        try {
            BufferedReader reader = (code >= 400)
                    ? new BufferedReader(new InputStreamReader(conn.getErrorStream()))
                    : new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[512];
            int len;
            int total = 0;
            while ((len = reader.read(buf)) != -1 && total < 1000) {
                sb.append(buf, 0, len);
                total += len;
            }
            reader.close();
            return sb.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
