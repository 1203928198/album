package com.example.ht.common.idempotency;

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
 * 最小可插拔-幂等拦截器（不依赖 AOP），仅用于单测验证。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "feature.idempotent", name = "enabled", havingValue = "true", matchIfMissing = false)
public class IdempotentInterceptor implements HandlerInterceptor {

    private static final Map<String, Long> WINDOW = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) return true;
        HandlerMethod hm = (HandlerMethod) handler;
        Idempotent anno = hm.getMethodAnnotation(Idempotent.class);
        if (anno == null) return true;
        String key = buildKey(hm, anno, request);
        long now = Instant.now().getEpochSecond();
        Long expireAt = WINDOW.get(key);
        if (expireAt != null && expireAt >= now) {
            log.warn("幂等冲突: key={}", key);
            throw new BusinessException(409, "重复提交，请稍后重试");
        }
        WINDOW.put(key, now + Math.max(1, anno.windowSeconds()));
        return true;
    }

    private String buildKey(HandlerMethod hm, Idempotent anno, HttpServletRequest req) {
        if (!anno.key().isEmpty()) return anno.key();
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        String method = hm.getMethod().getName();
        String uri = req.getRequestURI();
        return "IDEM:" + uri + ":M=" + method + ":U=" + uid;
    }
}

