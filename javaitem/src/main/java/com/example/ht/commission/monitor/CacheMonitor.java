package com.example.ht.commission.monitor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 缓存监控组件
 * 
 * @author Sky
 * @since 2025-10-20
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CacheMonitor {

    private final CacheManager cacheManager;

    /**
     * 每5分钟收集一次缓存指标
     */
    @Scheduled(fixedRate = 300000)
    public void collectCacheMetrics() {
        log.info("========== 开始收集缓存指标 ==========");
        
        try {
            Map<String, CacheMetrics> metricsMap = new HashMap<>();
            
            // 佣金相关的缓存名称
            String[] cacheNames = {
                "commissionAccount", 
                "userReferral", 
                "commissionStats", 
                "commissionConfig"
            };
            
            for (String cacheName : cacheNames) {
                Cache cache = cacheManager.getCache(cacheName);
                if (cache != null) {
                    CacheMetrics metrics = collectCacheStats(cacheName, cache);
                    metricsMap.put(cacheName, metrics);
                    
                    log.info("缓存 [{}] 统计: {}", cacheName, metrics);
                }
            }
            
        } catch (Exception e) {
            log.error("收集缓存指标失败", e);
        }
        
        log.info("========== 缓存指标收集完成 ==========");
    }

    /**
     * 收集单个缓存的统计信息
     */
    private CacheMetrics collectCacheStats(String cacheName, Cache cache) {
        CacheMetrics metrics = new CacheMetrics();
        metrics.setCacheName(cacheName);
        
        try {
            if (cache instanceof RedisCache) {
                // Redis缓存的统计信息
                metrics.setCacheType("Redis");
                metrics.setStatus("ACTIVE");
            } else {
                metrics.setCacheType("Other");
                metrics.setStatus("ACTIVE");
            }
        } catch (Exception e) {
            log.error("收集缓存 {} 统计信息失败", cacheName, e);
            metrics.setStatus("ERROR");
        }
        
        return metrics;
    }

    /**
     * 缓存指标DTO
     */
    public static class CacheMetrics {
        private String cacheName;
        private String cacheType;
        private String status;
        private Long size;
        private Long hitCount;
        private Long missCount;
        private Double hitRate;

        // Getters and Setters
        public String getCacheName() { return cacheName; }
        public void setCacheName(String cacheName) { this.cacheName = cacheName; }

        public String getCacheType() { return cacheType; }
        public void setCacheType(String cacheType) { this.cacheType = cacheType; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public Long getSize() { return size; }
        public void setSize(Long size) { this.size = size; }

        public Long getHitCount() { return hitCount; }
        public void setHitCount(Long hitCount) { this.hitCount = hitCount; }

        public Long getMissCount() { return missCount; }
        public void setMissCount(Long missCount) { this.missCount = missCount; }

        public Double getHitRate() { return hitRate; }
        public void setHitRate(Double hitRate) { this.hitRate = hitRate; }

        @Override
        public String toString() {
            return String.format("type=%s, status=%s, size=%s, hits=%s, misses=%s, hitRate=%.2f%%",
                    cacheType, status, size, hitCount, missCount, 
                    hitRate != null ? hitRate * 100 : 0.0);
        }
    }
}
