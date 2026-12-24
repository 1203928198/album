package com.example.ht.chat.service.impl;

import com.example.ht.chat.service.ChatAntiSpamService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 聊天防刷与频控服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@org.springframework.context.annotation.Primary
@Service
@RequiredArgsConstructor
public class ChatAntiSpamServiceImpl implements ChatAntiSpamService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    
    // Redis键前缀
    private static final String RATE_LIMIT_KEY = "chat:ratelimit:";
    private static final String BLACKLIST_KEY = "chat:blacklist:";
    private static final String CONTENT_HISTORY_KEY = "chat:content:";
    private static final String SPAM_WORDS_KEY = "chat:spam:words";
    
    // 默认频控配置
    private static final Map<RateLimitType, RateLimitConfig> DEFAULT_CONFIGS = new HashMap<>();
    
    static {
        // 消息发送：每分钟最多30条，每小时最多300条
        DEFAULT_CONFIGS.put(RateLimitType.MESSAGE_SEND, 
            new RateLimitConfig(30, 60, 300, 3600));
        
        // WebSocket连接：每分钟最多5次，每小时最多20次
        DEFAULT_CONFIGS.put(RateLimitType.WEBSOCKET_CONNECT, 
            new RateLimitConfig(5, 60, 20, 3600));
        
        // 历史消息拉取：每分钟最多60次，每小时最多600次
        DEFAULT_CONFIGS.put(RateLimitType.HISTORY_FETCH, 
            new RateLimitConfig(60, 60, 600, 3600));
        
        // 心跳：每分钟最多120次
        DEFAULT_CONFIGS.put(RateLimitType.HEARTBEAT, 
            new RateLimitConfig(120, 60, 7200, 3600));
        
        // 重连：每分钟最多10次，每小时最多50次
        DEFAULT_CONFIGS.put(RateLimitType.RECONNECT, 
            new RateLimitConfig(10, 60, 50, 3600));
        
        // 会话创建：每分钟最多5次，每小时最多30次
        DEFAULT_CONFIGS.put(RateLimitType.SESSION_CREATE, 
            new RateLimitConfig(5, 60, 30, 3600));
    }
    
    // 敏感词正则表达式（示例）
    private static final List<Pattern> SPAM_PATTERNS = Arrays.asList(
        Pattern.compile(".*[赌博彩票].*", Pattern.CASE_INSENSITIVE),
//        Pattern.compile(".*[刷单兼职].*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*免费领取.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile(".*点击链接.*", Pattern.CASE_INSENSITIVE)
    );
    
    // Lua脚本：原子性的滑动窗口计数器
    private static final String RATE_LIMIT_LUA_SCRIPT = 
        "local key = KEYS[1]\n" +
        "local window = tonumber(ARGV[1])\n" +
        "local limit = tonumber(ARGV[2])\n" +
        "local now = tonumber(ARGV[3])\n" +
        "local clearBefore = now - window\n" +
        "\n" +
        "-- 清理过期记录\n" +
        "redis.call('ZREMRANGEBYSCORE', key, 0, clearBefore)\n" +
        "\n" +
        "-- 获取当前计数\n" +
        "local current = redis.call('ZCARD', key)\n" +
        "if current < limit then\n" +
        "    -- 在限制内，记录这次操作\n" +
        "    redis.call('ZADD', key, now, now)\n" +
        "    redis.call('EXPIRE', key, window)\n" +
        "    return {1, limit - current - 1, now + window}\n" +
        "else\n" +
        "    -- 超出限制\n" +
        "    local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')\n" +
        "    local resetTime = oldest[2] + window\n" +
        "    return {0, 0, resetTime}\n" +
        "end";
    
    private final DefaultRedisScript<List<Long>> rateLimitScript =
        new DefaultRedisScript<>(RATE_LIMIT_LUA_SCRIPT, (Class<List<Long>>) (Class<?>) List.class);

    @Override
    public RateLimitResult checkRateLimit(Long userId, RateLimitType type, Map<String, Object> additionalParams) {
        // 检查黑名单
        if (isUserBlacklisted(userId)) {
            return RateLimitResult.rejected("用户已被封禁", 3600);
        }
        
        RateLimitConfig config = DEFAULT_CONFIGS.get(type);
        if (config == null) {
            return RateLimitResult.allowed(999, System.currentTimeMillis() + 60000);
        }
        
        try {
            // 检查短期限制（分钟级）
            RateLimitResult shortResult = checkSingleRateLimit(userId, type, config.shortLimit, config.shortWindow);
            if (!shortResult.isAllowed()) {
                return shortResult;
            }
            
            // 检查长期限制（小时级）
            RateLimitResult longResult = checkSingleRateLimit(userId, type, config.longLimit, config.longWindow);
            if (!longResult.isAllowed()) {
                return longResult;
            }
            
            // 根据IP进行额外检查（如果提供）
            String clientIP = (String) additionalParams.get("clientIP");
            if (clientIP != null && type == RateLimitType.WEBSOCKET_CONNECT) {
                RateLimitResult ipResult = checkIPRateLimit(clientIP, type);
                if (!ipResult.isAllowed()) {
                    return ipResult;
                }
            }
            
            return RateLimitResult.allowed(
                Math.min(shortResult.getRemainingQuota(), longResult.getRemainingQuota()),
                Math.min(shortResult.getResetTime(), longResult.getResetTime())
            );
            
        } catch (Exception e) {
            log.error("频控检查失败: userId={}, type={}", userId, type, e);
            // 降级：允许通过但记录错误
            return RateLimitResult.allowed(1, System.currentTimeMillis() + 60000);
        }
    }
    
    private RateLimitResult checkSingleRateLimit(Long userId, RateLimitType type, int limit, int windowSeconds) {
        String key = RATE_LIMIT_KEY + type.getCode() + ":" + userId;
        long now = System.currentTimeMillis();
        
        List<String> keys = Collections.singletonList(key);
        Object[] args = {windowSeconds * 1000, limit, now};
        
        @SuppressWarnings("unchecked")
        List<Long> result = (List<Long>) redisTemplate.execute(rateLimitScript, keys, args);
        
        if (result != null && result.size() >= 3) {
            boolean allowed = result.get(0) == 1;
            long remaining = result.get(1);
            long resetTime = result.get(2);
            
            if (allowed) {
                return RateLimitResult.allowed(remaining, resetTime);
            } else {
                int retryAfter = (int) ((resetTime - now) / 1000);
                return RateLimitResult.rejected("操作过于频繁，请稍后再试", Math.max(retryAfter, 1));
            }
        }
        
        // 脚本执行失败，降级处理
        return RateLimitResult.allowed(1, now + windowSeconds * 1000);
    }
    
    private RateLimitResult checkIPRateLimit(String clientIP, RateLimitType type) {
        String key = RATE_LIMIT_KEY + "ip:" + type.getCode() + ":" + clientIP;
        // IP级别的限制更宽松，每分钟允许20次连接
        return checkSingleRateLimitByKey(key, 20, 60);
    }
    
    private RateLimitResult checkSingleRateLimitByKey(String key, int limit, int windowSeconds) {
        long now = System.currentTimeMillis();
        
        List<String> keys = Collections.singletonList(key);
        Object[] args = {windowSeconds * 1000, limit, now};
        
        @SuppressWarnings("unchecked")
        List<Long> result = (List<Long>) redisTemplate.execute(rateLimitScript, keys, args);
        
        if (result != null && result.size() >= 3) {
            boolean allowed = result.get(0) == 1;
            long remaining = result.get(1);
            long resetTime = result.get(2);
            
            if (allowed) {
                return RateLimitResult.allowed(remaining, resetTime);
            } else {
                int retryAfter = (int) ((resetTime - now) / 1000);
                return RateLimitResult.rejected("请求过于频繁", Math.max(retryAfter, 1));
            }
        }
        
        return RateLimitResult.allowed(1, now + windowSeconds * 1000);
    }
    
    @Override
    public void recordOperation(Long userId, RateLimitType type, Map<String, Object> additionalParams) {
        // checkRateLimit方法中已经包含了记录操作，这里可以添加额外的统计逻辑
        try {
            // 记录操作统计
            String statsKey = "chat:stats:" + type.getCode() + ":" + getCurrentHour();
            redisTemplate.opsForHash().increment(statsKey, "user:" + userId, 1);
            redisTemplate.expire(statsKey, 24, TimeUnit.HOURS); // 保留24小时统计数据
            
        } catch (Exception e) {
            log.warn("记录操作统计失败: userId={}, type={}", userId, type, e);
        }
    }
    
    @Override
    public boolean checkContentSpam(String content, Long userId) {
        if (content == null || content.trim().isEmpty()) {
            return true; // 空内容允许通过
        }
        
        String cleanContent = content.trim().toLowerCase();
        
        // 检查长度（过短或过长都可能是垃圾信息）
        if (cleanContent.length() < 1 || cleanContent.length() > 1000) {
            return false;
        }
        
        // 检查是否为纯数字或纯特殊字符
        if (cleanContent.matches("^[0-9\\s]*$") && cleanContent.length() > 20) {
            return false; // 长串数字可能是垃圾信息
        }
        
        if (cleanContent.matches("^[^\\u4e00-\\u9fa5a-zA-Z0-9\\s]*$")) {
            return false; // 纯特殊字符
        }
        
        // 检查重复字符
        if (hasRepeatedChars(cleanContent)) {
            return false;
        }
        
        // 检查敏感词
        for (Pattern pattern : SPAM_PATTERNS) {
            if (pattern.matcher(cleanContent).matches()) {
                log.warn("检测到敏感词: userId={}, content={}", userId, content);
                return false;
            }
        }
        
        // 检查动态敏感词库（从Redis获取）
        try {
            Set<Object> spamWords = redisTemplate.opsForSet().members(SPAM_WORDS_KEY);
            if (spamWords != null) {
                for (Object word : spamWords) {
                    if (cleanContent.contains(word.toString().toLowerCase())) {
                        log.warn("检测到动态敏感词: userId={}, word={}", userId, word);
                        return false;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("检查动态敏感词失败", e);
        }
        
        return true;
    }
    
    private boolean hasRepeatedChars(String content) {
        // 检查是否有超过5个连续重复的字符
        for (int i = 0; i < content.length() - 4; i++) {
            char c = content.charAt(i);
            boolean repeated = true;
            for (int j = 1; j < 5; j++) {
                if (i + j >= content.length() || content.charAt(i + j) != c) {
                    repeated = false;
                    break;
                }
            }
            if (repeated) {
                return true;
            }
        }
        return false;
    }
    
    @Override
    public boolean checkDuplicateContent(String content, Long userId, String sessionId) {
        if (content == null || content.trim().isEmpty()) {
            return false;
        }
        
        try {
            String contentHash = String.valueOf(content.trim().hashCode());
            String key = CONTENT_HISTORY_KEY + userId + ":" + sessionId;
            
            // 检查最近5分钟内是否有相同内容
            Boolean exists = redisTemplate.opsForSet().isMember(key, contentHash);
            if (Boolean.TRUE.equals(exists)) {
                return true; // 是重复内容
            }
            
            // 记录这次内容（5分钟过期）
            redisTemplate.opsForSet().add(key, contentHash);
            redisTemplate.expire(key, 5, TimeUnit.MINUTES);
            
            return false;
            
        } catch (Exception e) {
            log.warn("检查重复内容失败: userId={}", userId, e);
            return false; // 降级：允许通过
        }
    }
    
    @Override
    public Map<String, Object> getUserRateLimitStatus(Long userId) {
        Map<String, Object> status = new HashMap<>();
        
        for (RateLimitType type : RateLimitType.values()) {
            try {
                String key = RATE_LIMIT_KEY + type.getCode() + ":" + userId;
                Long count = redisTemplate.opsForZSet().zCard(key);
                RateLimitConfig config = DEFAULT_CONFIGS.get(type);
                
                Map<String, Object> typeStatus = new HashMap<>();
                typeStatus.put("current", count != null ? count : 0);
                typeStatus.put("limit", config != null ? config.shortLimit : 0);
                typeStatus.put("remaining", config != null ? Math.max(0, config.shortLimit - (count != null ? count : 0)) : 0);
                
                status.put(type.getCode(), typeStatus);
                
            } catch (Exception e) {
                log.warn("获取用户频控状态失败: userId={}, type={}", userId, type, e);
            }
        }
        
        // 检查黑名单状态
        status.put("blacklisted", isUserBlacklisted(userId));
        
        return status;
    }
    
    @Override
    public void resetUserRateLimit(Long userId, RateLimitType type) {
        try {
            if (type == null) {
                // 重置所有类型
                for (RateLimitType t : RateLimitType.values()) {
                    String key = RATE_LIMIT_KEY + t.getCode() + ":" + userId;
                    redisTemplate.delete(key);
                }
            } else {
                // 重置指定类型
                String key = RATE_LIMIT_KEY + type.getCode() + ":" + userId;
                redisTemplate.delete(key);
            }
            
            log.info("重置用户频控: userId={}, type={}", userId, type);
            
        } catch (Exception e) {
            log.error("重置用户频控失败: userId={}, type={}", userId, type, e);
        }
    }
    
    @Override
    public void blacklistUser(Long userId, int durationMinutes, String reason) {
        try {
            String key = BLACKLIST_KEY + userId;
            long expireTime = System.currentTimeMillis() + durationMinutes * 60 * 1000;
            
            Map<String, Object> blacklistInfo = new HashMap<>();
            blacklistInfo.put("reason", reason);
            blacklistInfo.put("expireTime", expireTime);
            blacklistInfo.put("createTime", System.currentTimeMillis());
            
            redisTemplate.opsForValue().set(key, blacklistInfo, durationMinutes, TimeUnit.MINUTES);
            
            log.warn("用户被加入黑名单: userId={}, duration={}min, reason={}", userId, durationMinutes, reason);
            
        } catch (Exception e) {
            log.error("加入黑名单失败: userId={}", userId, e);
        }
    }
    
    @Override
    public boolean isUserBlacklisted(Long userId) {
        try {
            String key = BLACKLIST_KEY + userId;
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            log.warn("检查黑名单状态失败: userId={}", userId, e);
            return false; // 降级：允许通过
        }
    }
    
    @Override
    public Map<String, Object> getRateLimitConfig(RateLimitType type) {
        RateLimitConfig config = DEFAULT_CONFIGS.get(type);
        if (config == null) {
            return Collections.emptyMap();
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("shortLimit", config.shortLimit);
        result.put("shortWindow", config.shortWindow);
        result.put("longLimit", config.longLimit);
        result.put("longWindow", config.longWindow);
        result.put("description", type.getDescription());
        
        return result;
    }
    
    private String getCurrentHour() {
        return String.valueOf(System.currentTimeMillis() / (60 * 60 * 1000));
    }
    
    /**
     * 频控配置类
     */
    private static class RateLimitConfig {
        final int shortLimit;    // 短期限制数量
        final int shortWindow;   // 短期窗口时间（秒）
        final int longLimit;     // 长期限制数量
        final int longWindow;    // 长期窗口时间（秒）
        
        RateLimitConfig(int shortLimit, int shortWindow, int longLimit, int longWindow) {
            this.shortLimit = shortLimit;
            this.shortWindow = shortWindow;
            this.longLimit = longLimit;
            this.longWindow = longWindow;
        }
    }
}