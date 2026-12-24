package com.example.ht.security;

/**
 * Token 黑名单服务（最小可插拔实现，默认可不注入）
 */
public interface TokenBlacklistService {
    /**
     * 当前 token 是否在黑名单中
     */
    boolean isBlacklisted(String token);

    /**
     * 将 token 加入黑名单
     */
    void blacklist(String token, long ttlSeconds);
}

