package com.example.ht.config.service.impl;

import com.example.ht.config.WxOpenConfig;
import com.example.ht.config.WxOpenConfigDTO;
import com.example.ht.config.WxOpenConfigVO;
import com.example.ht.config.service.WxOpenConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 微信开放平台配置服务实现
 * <p>
 * 以 Redis 为主存储，YAML 为兜底。
 * Redis Key: {@code wx:open:config}，持久化存储（永不过期）。
 * </p>
 *
 * @author ht
 * @since 2026-06-03
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxOpenConfigServiceImpl implements WxOpenConfigService {

    private static final String REDIS_KEY = "wx:open:config";

    /** 前端刷新间隔：60 秒（仅用于前端倒计时，Redis 实际持久化不删除） */
    private static final long CACHE_TTL_SECONDS = 60;

    private final RedisTemplate<String, Object> redisTemplate;
    private final WxOpenConfig wxOpenConfig;
    private final ObjectMapper objectMapper;

    @Override
    public WxOpenConfigVO getConfig() {
        // 1. 从 Redis 读取
        try {
            Object cached = redisTemplate.opsForValue().get(REDIS_KEY);
            if (cached != null) {
                WxOpenConfigDTO dto = objectMapper.convertValue(cached, WxOpenConfigDTO.class);
                long remaining = computeRemainingSeconds();
                log.debug("从 Redis 读取微信开放平台配置成功，剩余刷新: {}s", remaining);
                return WxOpenConfigVO.of(dto, "redis", CACHE_TTL_SECONDS, remaining);
            }
        } catch (Exception e) {
            log.warn("从 Redis 读取微信开放平台配置失败，回退到 YAML 兜底: {}", e.getMessage());
        }

        // 2. Redis 未命中，直接返回 YAML 兜底配置（不写回 Redis，避免覆盖管理员保存的配置）
        WxOpenConfigDTO dto = WxOpenConfigDTO.from(wxOpenConfig);
        log.info("Redis 中无配置，直接返回 YAML 兜底配置（不写回 Redis）");
        return WxOpenConfigVO.of(dto, "yaml", CACHE_TTL_SECONDS, 0L);
    }

    @Override
    public void saveConfig(WxOpenConfigDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("配置不能为空");
        }
        try {
            redisTemplate.opsForValue().set(REDIS_KEY, dto);
            updateTimestamp();
            log.info("微信开放平台配置已持久化保存到 Redis: appId={}", dto.getAppId());
        } catch (Exception e) {
            log.error("保存微信开放平台配置到 Redis 失败", e);
            throw new RuntimeException("保存配置失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void resetConfig() {
        try {
            // 先删除旧 key，再从 YAML 加载并写入 Redis
            redisTemplate.delete(REDIS_KEY);
            redisTemplate.delete(REDIS_KEY + ":ts");

            WxOpenConfigDTO dto = WxOpenConfigDTO.from(wxOpenConfig);
            redisTemplate.opsForValue().set(REDIS_KEY, dto);
            updateTimestamp();
            log.info("微信开放平台配置已重置：从 YAML 重新加载并持久化到 Redis, allowedRedirectHosts={}",
                    dto.getAllowedRedirectHosts());
        } catch (Exception e) {
            log.error("重置微信开放平台配置失败", e);
            throw new RuntimeException("重置配置失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteConfig() {
        try {
            redisTemplate.delete(REDIS_KEY);
            redisTemplate.delete(REDIS_KEY + ":ts");
            log.info("微信开放平台配置已从 Redis 清除");
        } catch (Exception e) {
            log.error("清除 Redis 配置失败", e);
            throw new RuntimeException("清除配置失败: " + e.getMessage(), e);
        }
    }

    /** 更新时间戳，用于前端倒计时 */
    private void updateTimestamp() {
        redisTemplate.opsForValue().set(REDIS_KEY + ":ts", String.valueOf(System.currentTimeMillis()));
    }

    /** 计算距离下次建议刷新的剩余秒数 */
    private long computeRemainingSeconds() {
        try {
            Object tsObj = redisTemplate.opsForValue().get(REDIS_KEY + ":ts");
            if (tsObj != null) {
                long lastUpdate = Long.parseLong(tsObj.toString());
                long elapsed = (System.currentTimeMillis() - lastUpdate) / 1000;
                return Math.max(0, CACHE_TTL_SECONDS - elapsed);
            }
        } catch (Exception e) {
            log.warn("读取时间戳失败: {}", e.getMessage());
        }
        return CACHE_TTL_SECONDS;
    }
}
