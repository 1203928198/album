package com.example.ht.imagesearch.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.common.MpProductIdSupport;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.dto.SyncBoostGrantResult;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;
import com.example.ht.imagesearch.entity.SyncBoostGrant;
import com.example.ht.imagesearch.entity.SyncBoostPackage;
import com.example.ht.imagesearch.mapper.ImageSearchServiceConfigMapper;
import com.example.ht.imagesearch.mapper.SyncBoostGrantMapper;
import com.example.ht.imagesearch.mapper.SyncBoostPackageMapper;
import com.example.ht.imagesearch.service.ImageSearchServiceEndpointResolver;
import com.example.ht.imagesearch.service.SyncBoostPackageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class SyncBoostPackageServiceImpl implements SyncBoostPackageService {

    private final SyncBoostPackageMapper packageMapper;
    private final SyncBoostGrantMapper grantMapper;
    private final ImageSearchServiceConfigMapper configMapper;
    private final ImageSearchServiceEndpointResolver endpointResolver;
    private final ImageSearchClientConfig imageSearchClientConfig;
    private final ObjectMapper objectMapper;

    private static final DateTimeFormatter PY_DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public List<SyncBoostPackage> listPackages() {
        return packageMapper.selectList(new LambdaQueryWrapper<SyncBoostPackage>()
                .orderByAsc(SyncBoostPackage::getSortNo)
                .orderByAsc(SyncBoostPackage::getId));
    }

    @Override
    public SyncBoostPackage createPackage(SyncBoostPackage pkg) {
        if (pkg == null || !StringUtils.hasText(pkg.getName())) {
            throw new IllegalArgumentException("套餐名称不能为空");
        }
        if (pkg.getDays() == null || pkg.getDays() < 1) {
            pkg.setDays(30);
        }
        if (pkg.getLevel() == null || pkg.getLevel() < 1 || pkg.getLevel() > 3) {
            pkg.setLevel(1);
        }
        if (pkg.getStatus() == null) {
            pkg.setStatus(1);
        }
        if (pkg.getPriceCent() == null) {
            pkg.setPriceCent(0L);
        }
        if (pkg.getSortNo() == null) {
            pkg.setSortNo(0);
        }
        // 道具ID：留空一律落 NULL（不预设、不自动生成）
        pkg.setMpProductId(MpProductIdSupport.trimToNull(pkg.getMpProductId()));
        packageMapper.insert(pkg);
        return pkg;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SyncBoostPackage updatePackage(Long id, SyncBoostPackage pkg) {
        SyncBoostPackage existing = packageMapper.selectById(id);
        if (existing == null) {
            throw new IllegalArgumentException("套餐不存在: id=" + id);
        }
        if (pkg == null) {
            return existing;
        }
        existing.setName(pkg.getName());
        if (pkg.getPriceCent() != null) {
            existing.setPriceCent(pkg.getPriceCent());
        }
        if (pkg.getDays() != null && pkg.getDays() >= 1) {
            existing.setDays(pkg.getDays());
        }
        if (pkg.getLevel() != null && pkg.getLevel() >= 1 && pkg.getLevel() <= 3) {
            existing.setLevel(pkg.getLevel());
        }
        if (pkg.getSortNo() != null) {
            existing.setSortNo(pkg.getSortNo());
        }
        if (pkg.getStatus() != null) {
            existing.setStatus(pkg.getStatus());
        }
        existing.setRemark(pkg.getRemark());
        // 道具ID：字段缺省（不传）= 不修改；传了值 = 写入；传空串/空白 = 清空。
        // 归一化后落库：留空一律 NULL（不预设、不自动生成）。
        boolean clearMpProductId = false;
        if (pkg.getMpProductId() != null) {
            String mpProductId = MpProductIdSupport.trimToNull(pkg.getMpProductId());
            existing.setMpProductId(mpProductId);
            clearMpProductId = (mpProductId == null);
        }
        packageMapper.updateById(existing);
        if (clearMpProductId) {
            // updateById 会忽略 null 字段，所以"清空"必须显式写这一列
            LambdaUpdateWrapper<SyncBoostPackage> mpWrapper = new LambdaUpdateWrapper<>();
            mpWrapper.eq(SyncBoostPackage::getId, id).setSql("mp_product_id = NULL");
            packageMapper.update(null, mpWrapper);
        }
        return existing;
    }

    @Override
    public void deletePackage(Long id) {
        packageMapper.deleteById(id);
    }

    @Override
    @Transactional
    public SyncBoostGrant grant(Long userId, Long packageId, Integer overrideDays) {
        return grantWithPrioritySyncResult(userId, packageId, overrideDays).getGrant();
    }

    @Override
    @Transactional
    public SyncBoostGrantResult grantWithPrioritySyncResult(Long userId, Long packageId, Integer overrideDays) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("商家用户ID不合法");
        }
        SyncBoostPackage pkg = packageId == null ? null : packageMapper.selectById(packageId);
        int level;
        int days;
        if (pkg == null) {
            // 允许不指定套餐仅提升默认级别
            level = 2;
            days = overrideDays == null ? 30 : Math.max(1, overrideDays);
        } else {
            level = pkg.getLevel() == null ? 1 : pkg.getLevel();
            days = overrideDays == null ? pkg.getDays() : Math.max(1, overrideDays);
        }

        LocalDateTime now = LocalDateTime.now();
        SyncBoostGrant existing = grantMapper.selectOne(new LambdaQueryWrapper<SyncBoostGrant>()
                .eq(SyncBoostGrant::getUserId, userId)
                .last("LIMIT 1"));
        LocalDateTime newExpire = existing != null && existing.getExpireTime() != null
                && existing.getExpireTime().isAfter(now)
                ? existing.getExpireTime().plusDays(days)
                : now.plusDays(days);

        SyncBoostGrant grant = existing != null ? existing : new SyncBoostGrant();
        grant.setUserId(userId);
        grant.setPackageId(packageId);
        grant.setLevel(level);
        grant.setExpireTime(newExpire);
        if (grant.getSource() == null) {
            grant.setSource("admin");
        }
        if (grant.getId() == null) {
            grantMapper.insert(grant);
        } else {
            grantMapper.updateById(grant);
        }

        // 远端同步失败不再只记 WARN 吞掉：把原因如实带回给调用方（管理端据此提示）。
        String prioritySyncError = pushPriorityUser(userId, level, newExpire);
        return new SyncBoostGrantResult(grant, prioritySyncError);
    }

    @Override
    @Transactional
    public void revoke(Long userId) {
        revokeWithPrioritySyncResult(userId);
    }

    @Override
    @Transactional
    public String revokeWithPrioritySyncResult(Long userId) {
        if (userId == null || userId <= 0) {
            return null;
        }
        grantMapper.delete(new LambdaQueryWrapper<SyncBoostGrant>().eq(SyncBoostGrant::getUserId, userId));
        return removePriorityUser(userId);
    }

    @Override
    public List<SyncBoostGrant> listGrants(Long userId) {
        LambdaQueryWrapper<SyncBoostGrant> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(SyncBoostGrant::getUserId, userId);
        }
        wrapper.orderByDesc(SyncBoostGrant::getCreateTime);
        return grantMapper.selectList(wrapper);
    }

    // ------------------------------------------------------------------
    // Python 优先队列同步（tu /sync/priority-users）
    // ------------------------------------------------------------------

    private ImageSearchServiceConfig defaultConfig() {
        ImageSearchServiceConfig config = endpointResolver.resolveDefault();
        if (config == null) {
            config = configMapper.selectList(new LambdaQueryWrapper<ImageSearchServiceConfig>()
                    .eq(ImageSearchServiceConfig::getEnabled, true)
                    .last("LIMIT 1")).stream().findFirst().orElse(null);
        }
        if (config == null) {
            throw new IllegalStateException("未配置搜图服务，无法同步加速队列");
        }
        return config;
    }

    /** @return null = 同步成功；非 null = 失败原因（给管理端如实提示）。 */
    private String pushPriorityUser(Long userId, int level, LocalDateTime expire) {
        Map<String, Object> body = new LinkedHashMap<>();
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("owner_user_id", userId);
        entry.put("level", level);
        entry.put("expire_time", expire == null ? null : expire.format(PY_DATETIME));
        body.put("entries", Collections.singletonList(entry));
        return httpJson("POST", "/sync/priority-users", body);
    }

    /** @return null = 同步成功；非 null = 失败原因。 */
    private String removePriorityUser(Long userId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("owner_user_ids", Collections.singletonList(userId));
        return httpJson("DELETE", "/sync/priority-users", body);
    }

    /** @return null = 同步成功；非 null = 失败原因。 */
    private String httpJson(String method, String endpoint, Map<String, Object> payload) {
        ImageSearchServiceConfig config = defaultConfig();
        String base = trimTrailingSlash(config.getBaseUrl());
        String path = config.getSearchProductsPath();
        if (StringUtils.hasText(path)) {
            String normalized = path.startsWith("/") ? path : "/" + path;
            if (normalized.endsWith("/search/products")) {
                normalized = normalized.substring(0, normalized.length() - "/search/products".length());
            } else if (normalized.endsWith("/search")) {
                normalized = normalized.substring(0, normalized.length() - "/search".length());
            }
            base = base + trimTrailingSlash(normalized);
        }
        String url = base + (endpoint.startsWith("/") ? endpoint : "/" + endpoint);
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(10000);
            String token = imageSearchClientConfig.getManagementToken();
            if (StringUtils.hasText(token)) {
                connection.setRequestProperty("X-Image-Search-Admin-Token", token.trim());
            }
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setDoOutput(true);
            byte[] payloadBytes = objectMapper.writeValueAsBytes(payload == null ? new LinkedHashMap<>() : payload);
            connection.setFixedLengthStreamingMode(payloadBytes.length);
            connection.connect();
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payloadBytes);
                output.flush();
            }
            int code = connection.getResponseCode();
            String response = readAll(code >= 200 && code < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream());
            if (code < 200 || code >= 300) {
                // 本地开通/取消主流程不能被远端失败阻断（支付回调亦如此），但**必须**记
                // ERROR 并把原因返回给调用方——否则管理端会在加速根本没进优先队列时
                // 提示「开通成功」（例如 MAINTENANCE_OPERATIONS_ENABLED=false 时 Python 回 503）。
                log.error("同步加速队列失败 {} {} -> HTTP {}: {}", method, url, code, response);
                return "HTTP " + code + " " + summarize(response);
            }
            return null;
        } catch (Exception e) {
            log.error("同步加速队列异常 {} {}: {}", method, url, e.getMessage(), e);
            return e.getClass().getSimpleName() + ": " + e.getMessage();
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** 失败响应可能很长/带换行：压平并截断，避免把整页 HTML 塞进管理端提示。 */
    private String summarize(String response) {
        if (response == null) {
            return "";
        }
        String flat = response.replaceAll("\\s+", " ").trim();
        return flat.length() <= 300 ? flat : flat.substring(0, 300) + "...";
    }

    private String trimTrailingSlash(String value) {
        if (value == null) {
            return "";
        }
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    private String readAll(InputStream inputStream) throws Exception {
        if (inputStream == null) {
            return "";
        }
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                result.append(line);
            }
        }
        return result.toString();
    }
}
