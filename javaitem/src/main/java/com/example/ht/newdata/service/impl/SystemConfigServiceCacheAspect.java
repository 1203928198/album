package com.example.ht.newdata.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Aspect
@Component
public class SystemConfigServiceCacheAspect {

    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final String NULL_SENTINEL = "__NULL__";
    private final Map<String, CacheValue> cache = new ConcurrentHashMap<>();

    @Around("execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.getConfigValueByKey(..)) && args(configKey)")
    public Object cacheGetConfigValueByKey(ProceedingJoinPoint joinPoint, String configKey) throws Throwable {
        if (configKey == null || configKey.isEmpty()) {
            return joinPoint.proceed();
        }
        CacheValue cached = cache.get(configKey);
        if (cached != null && !cached.isExpired()) {
            return NULL_SENTINEL.equals(cached.value) ? null : cached.value;
        }
        Object value = joinPoint.proceed();
        String cacheValue = value == null ? NULL_SENTINEL : String.valueOf(value);
        cache.put(configKey, CacheValue.of(cacheValue));
        return value;
    }

    @Around("execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.addSystemConfig(..)) || " +
            "execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.addSystemConfigBatch(..)) || " +
            "execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.updateSystemConfigBatch(..)) || " +
            "execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.updateSystemConfig(..)) || " +
            "execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.deleteSystemConfig(..)) || " +
            "execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.updateMembershipSystemConfig(..)) || " +
            "execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.updateMoveTaskQueueConfig(..)) || " +
            "execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.updateProductFetchConfig(..)) || " +
            "execution(* com.example.ht.newdata.service.impl.SystemConfigServiceImpl.updateShopListPageSizeConfig(..))")
    public Object clearCacheOnMutation(ProceedingJoinPoint joinPoint) throws Throwable {
        Object result = joinPoint.proceed();
        cache.clear();
        return result;
    }

    private static final class CacheValue {
        private final String value;
        private final long expireAtMillis;

        private CacheValue(String value, long expireAtMillis) {
            this.value = value;
            this.expireAtMillis = expireAtMillis;
        }

        private static CacheValue of(String value) {
            return new CacheValue(value, System.currentTimeMillis() + CACHE_TTL.toMillis());
        }

        private boolean isExpired() {
            return System.currentTimeMillis() >= expireAtMillis;
        }
    }
}
