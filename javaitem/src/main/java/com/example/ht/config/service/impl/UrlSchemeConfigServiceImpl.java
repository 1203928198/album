package com.example.ht.config.service.impl;

import com.example.ht.config.UrlSchemeConfigDTO;
import com.example.ht.config.UrlSchemeConfigService;
import com.example.ht.config.WeChatMiniAppConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;

/**
 * URL Scheme 配置服务实现
 * <p>
 * Redis（key {@code wx:urlscheme:config}）为主存储，持久化不设 TTL。
 * 首次 Redis 未命中时从数据库（{@link WeChatMiniAppConfig}）加载并回写 Redis。
 * </p>
 *
 * @author ht
 * @since 2026-07-14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UrlSchemeConfigServiceImpl implements UrlSchemeConfigService {

    private static final String REDIS_KEY = "wx:urlscheme:config";

    private final RedisTemplate<String, Object> redisTemplate;
    private final WeChatMiniAppConfig weChatMiniAppConfig;

    /**
     * 启动时：Redis 无数据则从 DB 加载并写入。
     */
    @PostConstruct
    public void init() {
        try {
            Boolean exists = redisTemplate.hasKey(REDIS_KEY);
            if (exists == null || !exists) {
                UrlSchemeConfigDTO fromDb = loadFromDb();
                redisTemplate.opsForValue().set(REDIS_KEY, fromDb);
                log.info("URL Scheme 配置初始化: 从数据库加载并写入 Redis, appId={}, envVersion={}",
                        fromDb.getAppId(), fromDb.getEnvVersion());
            } else {
                // Key 存在但可能是旧版数据（缺 appId/appSecret），补全
                UrlSchemeConfigDTO existing = readRawFromRedis();
                if (existing == null || isEmpty(existing.getAppId()) || isEmpty(existing.getAppSecret())) {
                    UrlSchemeConfigDTO fromDb = loadFromDb();
                    UrlSchemeConfigDTO merged = new UrlSchemeConfigDTO(
                            !isEmpty(existing != null ? existing.getAppId() : null)
                                    ? existing.getAppId() : fromDb.getAppId(),
                            !isEmpty(existing != null ? existing.getAppSecret() : null)
                                    ? existing.getAppSecret() : fromDb.getAppSecret(),
                            !isEmpty(existing != null ? existing.getEnvVersion() : null)
                                    ? existing.getEnvVersion() : fromDb.getEnvVersion()
                    );
                    redisTemplate.opsForValue().set(REDIS_KEY, merged);
                    log.info("URL Scheme 配置已补全缺失字段: appId={}, envVersion={}",
                            merged.getAppId(), merged.getEnvVersion());
                } else {
                    log.info("URL Scheme 配置已在 Redis 中存在且完整");
                }
            }
        } catch (Exception e) {
            log.error("URL Scheme 配置初始化失败", e);
        }
    }

    // ---- raw getters（WeChatServiceImpl 调用） ----

    @Override
    public String getEnvVersion() {
        UrlSchemeConfigDTO dto = getRawConfig();
        return (dto.getEnvVersion() != null && !dto.getEnvVersion().isEmpty())
                ? dto.getEnvVersion() : UrlSchemeConfigDTO.DEFAULT_ENV_VERSION;
    }

    @Override
    public String getAppId() {
        return getRawConfig().getAppId();
    }

    @Override
    public String getAppSecret() {
        return getRawConfig().getAppSecret();
    }

    // ---- admin display ----

    @Override
    public UrlSchemeConfigDTO getConfig() {
        UrlSchemeConfigDTO raw = getRawConfig();
        UrlSchemeConfigDTO masked = new UrlSchemeConfigDTO(
                raw.getAppId(),
                UrlSchemeConfigDTO.maskSecret(raw.getAppSecret()),
                raw.getEnvVersion() != null && !raw.getEnvVersion().isEmpty()
                        ? raw.getEnvVersion() : UrlSchemeConfigDTO.DEFAULT_ENV_VERSION
        );
        return masked;
    }

    // ---- persist ----

    @Override
    public void saveConfig(UrlSchemeConfigDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("配置不能为空");
        }
        try {
            UrlSchemeConfigDTO existing = getRawConfig();

            // appSecret：前端未修改时传 ****，保持 Redis 中原值
            String appSecret = dto.isAppSecretMasked() ? existing.getAppSecret() : dto.getAppSecret();
            // appId：不传或为空则保持原值
            String appId = (dto.getAppId() != null && !dto.getAppId().isEmpty())
                    ? dto.getAppId() : existing.getAppId();
            // envVersion：不传或为空则保持原值
            String envVersion = (dto.getEnvVersion() != null && !dto.getEnvVersion().isEmpty())
                    ? dto.getEnvVersion() : existing.getEnvVersion();

            UrlSchemeConfigDTO toSave = new UrlSchemeConfigDTO(appId, appSecret, envVersion);
            redisTemplate.opsForValue().set(REDIS_KEY, toSave);
            log.info("URL Scheme 配置已保存: appId={}, envVersion={}", toSave.getAppId(), toSave.getEnvVersion());
        } catch (Exception e) {
            log.error("保存 URL Scheme 配置到 Redis 失败", e);
            throw new RuntimeException("保存配置失败: " + e.getMessage(), e);
        }
    }

    @Override
    public void resetConfig() {
        UrlSchemeConfigDTO existing = getRawConfig();
        UrlSchemeConfigDTO reset = new UrlSchemeConfigDTO(
                existing.getAppId(),
                existing.getAppSecret(),
                UrlSchemeConfigDTO.DEFAULT_ENV_VERSION
        );
        redisTemplate.opsForValue().set(REDIS_KEY, reset);
        log.info("URL Scheme 配置已重置: envVersion={}", reset.getEnvVersion());
    }

    // ---- internal ----

    /**
     * 从 Redis 读取原始配置；未命中则从 DB 加载并回写 Redis。
     */
    private UrlSchemeConfigDTO getRawConfig() {
        try {
            Object cached = redisTemplate.opsForValue().get(REDIS_KEY);
            if (cached != null) {
                if (cached instanceof UrlSchemeConfigDTO) {
                    return (UrlSchemeConfigDTO) cached;
                }
                return convertToDTO(cached);
            }
        } catch (Exception e) {
            log.warn("从 Redis 读取 URL Scheme 配置失败: {}", e.getMessage());
        }
        // Redis 未命中 → 从 DB 加载
        UrlSchemeConfigDTO fromDb = loadFromDb();
        try {
            redisTemplate.opsForValue().set(REDIS_KEY, fromDb);
            log.info("Redis 未命中，已从数据库加载并回写: appId={}, envVersion={}",
                    fromDb.getAppId(), fromDb.getEnvVersion());
        } catch (Exception e) {
            log.warn("回写 URL Scheme 配置到 Redis 失败: {}", e.getMessage());
        }
        return fromDb;
    }

    /**
     * 仅从 Redis 读取原始配置，不触发 DB 回写（供 init() 使用，避免递归）。
     */
    private UrlSchemeConfigDTO readRawFromRedis() {
        try {
            Object cached = redisTemplate.opsForValue().get(REDIS_KEY);
            if (cached != null) {
                if (cached instanceof UrlSchemeConfigDTO) {
                    return (UrlSchemeConfigDTO) cached;
                }
                return convertToDTO(cached);
            }
        } catch (Exception e) {
            log.warn("读取 Redis URL Scheme 配置失败: {}", e.getMessage());
        }
        return null;
    }

    private static boolean isEmpty(String s) {
        return s == null || s.isEmpty();
    }

    /** 从数据库加载默认配置 */
    private UrlSchemeConfigDTO loadFromDb() {
        return new UrlSchemeConfigDTO(
                weChatMiniAppConfig.getAppId(),
                weChatMiniAppConfig.getAppSecret(),
                UrlSchemeConfigDTO.DEFAULT_ENV_VERSION
        );
    }

    @SuppressWarnings("unchecked")
    private UrlSchemeConfigDTO convertToDTO(Object cached) {
        try {
            if (cached instanceof java.util.Map) {
                java.util.Map<String, Object> map = (java.util.Map<String, Object>) cached;
                String appId = map.get("appId") != null ? map.get("appId").toString() : null;
                String appSecret = map.get("appSecret") != null ? map.get("appSecret").toString() : null;
                String envVersion = map.get("envVersion") != null ? map.get("envVersion").toString()
                        : UrlSchemeConfigDTO.DEFAULT_ENV_VERSION;
                return new UrlSchemeConfigDTO(appId, appSecret, envVersion);
            }
        } catch (Exception e) {
            log.warn("URL Scheme 配置反序列化失败: {}", e.getMessage());
        }
        return loadFromDb();
    }
}
