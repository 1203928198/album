package com.example.ht.common.ratelimit;

import com.example.ht.exception.BusinessException;
import com.example.ht.security.SecurityUserUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 最小可插拔-限流拦截器（不依赖 AOP），仅用于单测验证。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "feature.ratelimit", name = "enabled", havingValue = "true", matchIfMissing = false)
public class RateLimitInterceptor implements HandlerInterceptor {

    private static class Bucket { double tokens; long lastRefillSec; }
    private static final Map<String, Bucket> BUCKETS = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) return true;
        HandlerMethod hm = (HandlerMethod) handler;
        RateLimit anno = hm.getMethodAnnotation(RateLimit.class);
        if (anno == null) return true;
        String key = buildKey(hm, anno, request);
        Bucket b = BUCKETS.computeIfAbsent(key, k -> { Bucket nb = new Bucket(); nb.tokens = anno.burst(); nb.lastRefillSec = Instant.now().getEpochSecond(); return nb; });
        long now = Instant.now().getEpochSecond();
        double refill = (now - b.lastRefillSec) * Math.max(0.0, anno.permitsPerSecond());
        b.tokens = Math.min(anno.burst(), b.tokens + refill);
        b.lastRefillSec = now;
        if (b.tokens < 1.0) {
            log.warn("限流触发: key={}", key);
            throw new BusinessException(429, "请求过于频繁，请稍后再试");
        }
        b.tokens -= 1.0;
        return true;
    }

    private String buildKey(HandlerMethod hm, RateLimit anno, HttpServletRequest req) {
        if (!anno.key().isEmpty()) return anno.key();
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        String method = hm.getMethod().getName();
        String uri = req.getRequestURI();
        return "RATE:" + uri + ":M=" + method + ":U=" + uid;
    }
}

