package com.example.ht.security.impl;

import com.example.ht.security.TokenBlacklistService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基于内存的 Token 黑名单实现（仅用于单测/开发环境）
 */
@Component
@ConditionalOnProperty(prefix = "feature.auth.blacklist", name = "enabled", havingValue = "true", matchIfMissing = false)
public class InMemoryTokenBlacklistService implements TokenBlacklistService {

    private static final Map<String, Long> BLACKLIST = new ConcurrentHashMap<>();

    @Override
    public boolean isBlacklisted(String token) {
        if (token == null) {
            return false;
        }
        Long expireAt = BLACKLIST.get(token);
        if (expireAt == null) return false;
        if (expireAt <= Instant.now().getEpochSecond()) {
            BLACKLIST.remove(token);
            return false;
        }
        return true;
    }

    @Override
    public void blacklist(String token, long ttlSeconds) {
        if (token == null) {
            return;
        }
        BLACKLIST.put(token, Instant.now().getEpochSecond() + Math.max(1, ttlSeconds));
    }
}

