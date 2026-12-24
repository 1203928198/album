package com.example.ht.service.impl;

import com.example.ht.service.IdempotentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.util.concurrent.TimeUnit;

/**
 * 幂等性处理服务实现类（基于Redis）
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotentServiceImpl implements IdempotentService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String IDEMPOTENT_PREFIX = "idempotent:";
    private static final long DEFAULT_EXPIRE_SECONDS = 3600; // 1小时

    @Override
    public boolean exists(String idempotentKey) {
        try {
            String key = IDEMPOTENT_PREFIX + idempotentKey;
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            log.warn("检查幂等性键失败: key={}", idempotentKey, e);
            return false;
        }
    }

    @Override
    public void save(String idempotentKey, Object result, long expireSeconds) {
        try {
            String key = IDEMPOTENT_PREFIX + idempotentKey;
            redisTemplate.opsForValue().set(key, result, expireSeconds, TimeUnit.SECONDS);
            log.debug("保存幂等性键成功: key={}, expireSeconds={}", idempotentKey, expireSeconds);
        } catch (Exception e) {
            log.error("保存幂等性键失败: key={}", idempotentKey, e);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String idempotentKey, Class<T> resultClass) {
        try {
            String key = IDEMPOTENT_PREFIX + idempotentKey;
            Object result = redisTemplate.opsForValue().get(key);
            if (result == null) {
                return null;
            }
            
            if (resultClass.isInstance(result)) {
                return (T) result;
            }
            
            // 尝试JSON转换
            String json = objectMapper.writeValueAsString(result);
            return objectMapper.readValue(json, resultClass);
        } catch (Exception e) {
            log.warn("获取幂等性键结果失败: key={}", idempotentKey, e);
            return null;
        }
    }

    @Override
    public void remove(String idempotentKey) {
        try {
            String key = IDEMPOTENT_PREFIX + idempotentKey;
            redisTemplate.delete(key);
            log.debug("删除幂等性键成功: key={}", idempotentKey);
        } catch (Exception e) {
            log.warn("删除幂等性键失败: key={}", idempotentKey, e);
        }
    }

    @Override
    public String generateKey(String prefix, Object... params) {
        try {
            StringBuilder sb = new StringBuilder(prefix);
            for (Object param : params) {
                sb.append(":").append(param != null ? param.toString() : "null");
            }
            
            String content = sb.toString();
            String hash = DigestUtils.md5DigestAsHex(content.getBytes());
            return prefix + ":" + hash;
        } catch (Exception e) {
            log.error("生成幂等性键失败: prefix={}", prefix, e);
            return prefix + ":" + System.currentTimeMillis();
        }
    }
}