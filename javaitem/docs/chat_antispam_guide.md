# 聊天防刷与频控功能文档

## 概述

聊天防刷与频控功能是保障即时通讯系统稳定性和用户体验的重要组件。通过多维度的频率控制和内容检测，防止恶意用户刷屏、发送垃圾信息或过度消耗系统资源。

## 功能特性

### 1. 多维度频率控制

#### 频控类型
- **消息发送频控** (MESSAGE_SEND): 限制用户发送消息的频率
- **WebSocket连接频控** (WEBSOCKET_CONNECT): 限制连接建立频率
- **历史消息拉取频控** (HISTORY_FETCH): 限制历史消息查询频率
- **心跳频控** (HEARTBEAT): 限制心跳包发送频率
- **重连频控** (RECONNECT): 限制断线重连频率
- **会话创建频控** (SESSION_CREATE): 限制新会话创建频率

#### 双层限制机制
每种频控类型都实现了双层限制：
- **短期限制**: 分钟级别的快速防护
- **长期限制**: 小时级别的持续保护

### 2. 智能内容检测

#### 垃圾内容识别
- **敏感词检测**: 支持正则表达式和动态词库
- **重复字符检测**: 识别刷屏行为
- **长度检查**: 过短或过长内容过滤
- **格式检查**: 纯数字、纯特殊字符过滤

#### 重复内容检测
- 基于内容hash值的重复检测
- 5分钟时间窗口内的去重
- 会话级别的内容记录

### 3. 黑名单管理

#### 动态封禁
- 支持时长可配置的临时封禁
- 自动过期解封
- 封禁原因记录

#### 管理功能
- 管理员手动封禁/解封
- 频控计数重置
- 实时状态查询

## 技术实现

### 1. 频控算法

#### 滑动窗口计数器
使用Redis Sorted Set实现精确的滑动窗口：

```lua
-- Lua脚本实现原子性操作
local key = KEYS[1]
local window = tonumber(ARGV[1])
local limit = tonumber(ARGV[2])
local now = tonumber(ARGV[3])

-- 清理过期记录
redis.call('ZREMRANGEBYSCORE', key, 0, now - window)

-- 获取当前计数并检查限制
local current = redis.call('ZCARD', key)
if current < limit then
    redis.call('ZADD', key, now, now)
    return {1, limit - current - 1, now + window}
else
    return {0, 0, oldest_timestamp + window}
end
```

#### 优势
- **精确计数**: 不存在传统固定窗口的突刺问题
- **内存高效**: 自动清理过期数据
- **原子操作**: Redis Lua脚本保证一致性

### 2. 配置参数

#### 默认频控配置

| 类型 | 短期限制 | 短期窗口 | 长期限制 | 长期窗口 |
|------|----------|----------|----------|----------|
| 消息发送 | 30次/分钟 | 60秒 | 300次/小时 | 3600秒 |
| WebSocket连接 | 5次/分钟 | 60秒 | 20次/小时 | 3600秒 |
| 历史拉取 | 60次/分钟 | 60秒 | 600次/小时 | 3600秒 |
| 心跳 | 120次/分钟 | 60秒 | 7200次/小时 | 3600秒 |
| 重连 | 10次/分钟 | 60秒 | 50次/小时 | 3600秒 |
| 会话创建 | 5次/分钟 | 60秒 | 30次/小时 | 3600秒 |

#### IP级别限制
对于WebSocket连接，额外实施IP级别的限制：
- 每分钟最多20次连接请求
- 防止单个IP的恶意连接

### 3. 内容检测规则

#### 敏感词库
```java
// 内置正则表达式
Pattern.compile(".*[赌博彩票].*", Pattern.CASE_INSENSITIVE)
Pattern.compile(".*[刷单兼职].*", Pattern.CASE_INSENSITIVE)
Pattern.compile(".*免费领取.*", Pattern.CASE_INSENSITIVE)
Pattern.compile(".*点击链接.*", Pattern.CASE_INSENSITIVE)

// 动态词库（Redis Set）
SET chat:spam:words ["违禁词1", "违禁词2", ...]
```

#### 内容格式检查
```java
// 长度检查
if (content.length() < 1 || content.length() > 1000) return false;

// 纯数字检查（超过20个字符）
if (content.matches("^[0-9\\s]*$") && content.length() > 20) return false;

// 纯特殊字符检查
if (content.matches("^[^\\u4e00-\\u9fa5a-zA-Z0-9\\s]*$")) return false;

// 重复字符检查（连续5个相同字符）
private boolean hasRepeatedChars(String content) {
    for (int i = 0; i < content.length() - 4; i++) {
        char c = content.charAt(i);
        boolean repeated = true;
        for (int j = 1; j < 5; j++) {
            if (content.charAt(i + j) != c) {
                repeated = false;
                break;
            }
        }
        if (repeated) return true;
    }
    return false;
}
```

## API接口

### 1. 防刷检查

#### 频控检查
```java
@Autowired
private ChatAntiSpamService antiSpamService;

// 检查频控
RateLimitResult result = antiSpamService.checkRateLimit(
    userId, 
    RateLimitType.MESSAGE_SEND, 
    additionalParams
);

if (!result.isAllowed()) {
    throw new RuntimeException("发送频率过快: " + result.getReason());
}
```

#### 内容检查
```java
// 垃圾内容检查
if (!antiSpamService.checkContentSpam(content, userId)) {
    throw new RuntimeException("消息内容包含敏感信息");
}

// 重复内容检查
if (antiSpamService.checkDuplicateContent(content, userId, sessionId)) {
    throw new RuntimeException("请勿发送重复内容");
}
```

### 2. 管理接口

#### 用户状态查询
```http
GET /admin/chat/antispam/user/{userId}/status
```

响应示例：
```json
{
  "success": true,
  "data": {
    "message_send": {
      "current": 5,
      "limit": 30,
      "remaining": 25
    },
    "websocket_connect": {
      "current": 1,
      "limit": 5,
      "remaining": 4
    },
    "blacklisted": false
  }
}
```

#### 黑名单管理
```http
POST /admin/chat/antispam/user/{userId}/blacklist
Content-Type: application/x-www-form-urlencoded

durationMinutes=60&reason=发送垃圾信息
```

#### 频控重置
```http
POST /admin/chat/antispam/user/{userId}/reset?type=MESSAGE_SEND
```

### 3. 配置查询

#### 获取所有配置
```http
GET /admin/chat/antispam/config
```

#### 获取指定类型配置
```http
GET /admin/chat/antispam/config/MESSAGE_SEND
```

## 集成使用

### 1. Service层集成

#### ChatServiceImpl
```java
@Transactional(rollbackFor = Exception.class)
@Override
public String send(Long fromUserId, ChatSendDTO dto) {
    // 1. 防刷检查
    Map<String, Object> antiSpamParams = new HashMap<>();
    antiSpamParams.put("sessionId", dto.getSessionId());
    
    RateLimitResult rateLimitResult = 
        antiSpamService.checkRateLimit(fromUserId, RateLimitType.MESSAGE_SEND, antiSpamParams);
    
    if (!rateLimitResult.isAllowed()) {
        throw new RuntimeException("发送频率过快: " + rateLimitResult.getReason());
    }
    
    // 2. 内容检查
    if (!antiSpamService.checkContentSpam(dto.getContent(), fromUserId)) {
        throw new RuntimeException("消息内容包含敏感信息");
    }
    
    // 3. 重复内容检查
    if (antiSpamService.checkDuplicateContent(dto.getContent(), fromUserId, sessionId)) {
        throw new RuntimeException("请勿发送重复内容");
    }
    
    // 4. 正常业务逻辑...
    
    // 5. 记录操作
    antiSpamService.recordOperation(fromUserId, RateLimitType.MESSAGE_SEND, antiSpamParams);
}
```

### 2. WebSocket层集成

#### ChatController
```java
@MessageMapping("/chat/send")
public void send(@Payload Map<String, Object> payload, SimpMessageHeaderAccessor headerAccessor) {
    try {
        // 业务逻辑中已包含防刷检查
        String serverMsgId = chatService.send(fromUserId, dto);
        // 发送成功响应...
    } catch (RuntimeException e) {
        if (e.getMessage().contains("频率过快")) {
            sendErrorAck(fromUserId, clientMsgId, 429, e.getMessage());
        } else if (e.getMessage().contains("敏感信息") || e.getMessage().contains("重复内容")) {
            sendErrorAck(fromUserId, clientMsgId, 400, e.getMessage());
        } else {
            sendErrorAck(fromUserId, clientMsgId, 500, e.getMessage());
        }
    }
}
```

### 3. HTTP层集成

#### ChatHttpController
```java
@GetMapping("/message/list")
public Result<PageResult<ChatMessageDTO>> history(@RequestParam String sessionId,
                                         @RequestParam(required = false) Long lastId,
                                         @RequestParam(required = false) Integer pageSize) {
    Long userId = SecurityUserUtil.currentUserIdOrNull();
    
    try {
        List<ChatMessage> list = chatService.historyWithAntiSpam(userId, sessionId, lastId, pageSize);
        Long next = chatService.nextCursor(sessionId, list);
        return Result.success(PageResult.of(ChatConvert.toMessageDTOs(list), next));
    } catch (RuntimeException e) {
        if (e.getMessage().contains("拉取频率过快")) {
            return Result.error(429, e.getMessage());
        }
        throw e;
    }
}
```

## 监控与告警

### 1. 关键指标

#### 频控统计
- 各类型操作的频控触发次数
- 用户级别的频控分布
- IP级别的异常连接统计

#### 内容检测统计
- 敏感词命中次数
- 重复内容检测次数
- 黑名单用户操作尝试次数

### 2. Redis数据结构

#### 频控记录
```
Key: chat:ratelimit:{type}:{userId}
Type: ZSET
Value: timestamp -> timestamp
TTL: 根据窗口时间自动过期
```

#### 黑名单记录
```
Key: chat:blacklist:{userId}
Type: STRING (JSON)
Value: {"reason": "原因", "expireTime": 过期时间, "createTime": 创建时间}
TTL: 根据封禁时长自动过期
```

#### 内容历史
```
Key: chat:content:{userId}:{sessionId}
Type: SET
Value: 内容hash值集合
TTL: 5分钟
```

#### 操作统计
```
Key: chat:stats:{type}:{hour}
Type: HASH
Field: user:{userId}
Value: 操作次数
TTL: 24小时
```

### 3. 性能监控

#### 响应时间监控
```java
@Aspect
@Component
public class AntiSpamPerformanceMonitor {
    
    @Around("execution(* ChatAntiSpamService.checkRateLimit(..))")
    public Object monitor(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();
        Object result = joinPoint.proceed();
        long duration = System.currentTimeMillis() - startTime;
        
        // 记录性能指标
        if (duration > 100) { // 超过100ms告警
            log.warn("防刷检查耗时过长: {}ms", duration);
        }
        
        return result;
    }
}
```

## 最佳实践

### 1. 配置调优

#### 频控阈值设置
- 根据业务场景调整频控阈值
- 区分普通用户和VIP用户的限制
- 考虑业务高峰期的容量规划

#### 缓存优化
- 合理设置Redis过期时间
- 使用批量操作减少网络往返
- 监控Redis内存使用情况

### 2. 错误处理

#### 降级策略
```java
// Redis连接失败时的降级处理
try {
    return antiSpamService.checkRateLimit(userId, type, params);
} catch (Exception e) {
    log.error("防刷检查失败，降级允许通过", e);
    return RateLimitResult.allowed(999, System.currentTimeMillis() + 60000);
}
```

#### 用户体验
- 提供明确的错误提示
- 显示剩余配额和重置时间
- 避免频繁的错误提示打扰用户

### 3. 安全考虑

#### 防绕过
- 结合用户ID和IP地址进行检查
- 定期更新敏感词库
- 监控异常行为模式

#### 数据保护
- 频控数据定期清理
- 避免记录敏感的用户数据
- 遵循数据保护法规要求

## 总结

聊天防刷与频控功能通过以下方式提升系统安全性：

1. **多维度防护**: 覆盖消息发送、连接建立、数据拉取等各个环节
2. **智能检测**: 结合频率控制和内容分析，准确识别恶意行为
3. **弹性配置**: 支持动态调整频控阈值和检测规则
4. **高性能**: 基于Redis的高效实现，响应时间在毫秒级别
5. **可观测**: 完善的监控和统计功能，便于运维管理

预期效果：
- **恶意行为阻断率**: 95%以上
- **误判率**: 低于1%
- **系统性能影响**: 延迟增加小于10ms
- **运维效率**: 自动化处理减少人工干预80%