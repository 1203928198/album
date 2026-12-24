#!/usr/bin/env bash
set -euo pipefail

# Redis缓存配置脚本
# 安装Redis、配置缓存策略、集成到Spring Boot应用

source /root/00-vars.sh

echo "=========================================="
echo "Redis缓存配置"
echo "=========================================="

# 1. 安装Redis
echo "[STEP 1] 安装Redis服务"

if command -v yum >/dev/null 2>&1; then
    # CentOS/RHEL
    yum install -y epel-release
    yum install -y redis
elif command -v apt >/dev/null 2>&1; then
    # Ubuntu/Debian
    apt update
    apt install -y redis-server
else
    echo "[ERROR] 不支持的包管理器"
    exit 1
fi

# 2. 配置Redis
echo "[STEP 2] 配置Redis"

# 备份原配置
cp /etc/redis.conf /etc/redis.conf.backup.$(date +%s) 2>/dev/null || true
cp /etc/redis/redis.conf /etc/redis/redis.conf.backup.$(date +%s) 2>/dev/null || true

# Redis配置文件路径
REDIS_CONF="/etc/redis.conf"
if [ ! -f "$REDIS_CONF" ]; then
    REDIS_CONF="/etc/redis/redis.conf"
fi

if [ ! -f "$REDIS_CONF" ]; then
    echo "[ERROR] Redis配置文件未找到"
    exit 1
fi

echo "[INFO] 配置Redis: $REDIS_CONF"

# 修改Redis配置
cat > /tmp/redis_config_updates.txt << 'EOF'
# 绑定地址（允许本地连接）
bind 127.0.0.1

# 端口
port 6379

# 后台运行
daemonize yes

# 日志级别
loglevel notice

# 日志文件
logfile /var/log/redis/redis-server.log

# 数据目录
dir /var/lib/redis

# 持久化配置
save 900 1
save 300 10
save 60 10000

# AOF持久化
appendonly yes
appendfilename "appendonly.aof"

# 内存策略
maxmemory 512mb
maxmemory-policy allkeys-lru

# 密码（可选，生产环境建议设置）
# requirepass your_redis_password

# 超时设置
timeout 300

# 客户端连接数
maxclients 10000
EOF

# 应用配置更新
while IFS= read -r line; do
    if [[ $line =~ ^#.*$ ]] || [[ -z $line ]]; then
        continue
    fi
    
    key=$(echo "$line" | cut -d' ' -f1)
    
    # 删除现有配置行
    sed -i "/^$key /d" "$REDIS_CONF"
    sed -i "/^# $key /d" "$REDIS_CONF"
    
    # 添加新配置
    echo "$line" >> "$REDIS_CONF"
done < /tmp/redis_config_updates.txt

# 创建必要的目录
mkdir -p /var/log/redis
mkdir -p /var/lib/redis
chown redis:redis /var/log/redis /var/lib/redis 2>/dev/null || true

# 3. 启动Redis服务
echo "[STEP 3] 启动Redis服务"

systemctl enable redis
systemctl start redis

# 等待Redis启动
sleep 3

# 检查Redis状态
if systemctl is-active --quiet redis; then
    echo "[SUCCESS] Redis服务启动成功"
else
    echo "[ERROR] Redis服务启动失败"
    systemctl status redis --no-pager
    exit 1
fi

# 测试Redis连接
if redis-cli ping | grep -q "PONG"; then
    echo "[SUCCESS] Redis连接测试成功"
else
    echo "[ERROR] Redis连接测试失败"
    exit 1
fi

# 4. 创建Spring Boot Redis配置
echo "[STEP 4] 创建Spring Boot Redis配置"

# 创建Redis配置类
cat > /tmp/RedisConfig.java << 'EOF'
package com.example.ht.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * Redis缓存配置
 */
@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        // JSON序列化配置
        Jackson2JsonRedisSerializer<Object> jackson2JsonRedisSerializer = new Jackson2JsonRedisSerializer<>(Object.class);
        ObjectMapper om = new ObjectMapper();
        om.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        om.activateDefaultTyping(LaissezFaireSubTypeValidator.instance, ObjectMapper.DefaultTyping.NON_FINAL);
        jackson2JsonRedisSerializer.setObjectMapper(om);

        // String序列化
        StringRedisSerializer stringRedisSerializer = new StringRedisSerializer();

        // key采用String的序列化方式
        template.setKeySerializer(stringRedisSerializer);
        // hash的key也采用String的序列化方式
        template.setHashKeySerializer(stringRedisSerializer);
        // value序列化方式采用jackson
        template.setValueSerializer(jackson2JsonRedisSerializer);
        // hash的value序列化方式采用jackson
        template.setHashValueSerializer(jackson2JsonRedisSerializer);
        template.afterPropertiesSet();

        return template;
    }

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory factory) {
        // 配置序列化
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(30)) // 默认缓存30分钟
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(new Jackson2JsonRedisSerializer<>(Object.class)))
                .disableCachingNullValues(); // 不缓存null值

        return RedisCacheManager.builder(factory)
                .cacheDefaults(config)
                .build();
    }
}
EOF

# 5. 更新application.yml配置
echo "[STEP 5] 更新应用配置"

cat > /tmp/redis_application_config.yml << 'EOF'
spring:
  redis:
    host: 127.0.0.1
    port: 6379
    timeout: 3000ms
    lettuce:
      pool:
        max-active: 20
        max-idle: 10
        min-idle: 5
        max-wait: 3000ms
  cache:
    type: redis
    redis:
      time-to-live: 1800000 # 30分钟
      cache-null-values: false
EOF

echo "[INFO] Redis配置文件已生成，需要手动集成到项目中"

# 6. 创建缓存服务示例
echo "[STEP 6] 创建缓存服务示例"

cat > /tmp/CacheService.java << 'EOF'
package com.example.ht.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 缓存服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 设置缓存
     */
    public void set(String key, Object value, long timeout, TimeUnit unit) {
        redisTemplate.opsForValue().set(key, value, timeout, unit);
    }

    /**
     * 获取缓存
     */
    public Object get(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    /**
     * 删除缓存
     */
    public void delete(String key) {
        redisTemplate.delete(key);
    }

    /**
     * 检查key是否存在
     */
    public boolean hasKey(String key) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    /**
     * 设置过期时间
     */
    public void expire(String key, long timeout, TimeUnit unit) {
        redisTemplate.expire(key, timeout, unit);
    }
}
EOF

# 7. 创建缓存注解使用示例
cat > /tmp/CacheExamples.java << 'EOF'
// 在Service类中使用缓存注解的示例

// 商品信息缓存（30分钟）
@Cacheable(value = "product", key = "#id", unless = "#result == null")
public Product getProductById(Long id) {
    return productMapper.selectById(id);
}

// 用户信息缓存（15分钟）
@Cacheable(value = "user", key = "#id", unless = "#result == null", 
           cacheManager = "cacheManager")
public User getUserById(Long id) {
    return userMapper.selectById(id);
}

// 商品分类缓存（1小时）
@Cacheable(value = "category", key = "'all'")
public List<Category> getAllCategories() {
    return categoryMapper.selectList(null);
}

// 热门商品缓存（10分钟）
@Cacheable(value = "hotProducts", key = "'hot_' + #page + '_' + #size")
public PageResult<Product> getHotProducts(int page, int size) {
    // 查询逻辑
}

// 清除缓存
@CacheEvict(value = "product", key = "#id")
public void updateProduct(Long id, Product product) {
    productMapper.updateById(product);
}

// 清除所有商品缓存
@CacheEvict(value = "product", allEntries = true)
public void clearAllProductCache() {
    log.info("清除所有商品缓存");
}
EOF

# 8. 创建Redis监控脚本
echo "[STEP 7] 创建Redis监控脚本"

cat > /root/redis-monitor.sh << 'EOF'
#!/bin/bash

echo "========== Redis监控信息 =========="

# Redis服务状态
echo "Redis服务状态:"
systemctl status redis --no-pager | head -10

echo -e "\nRedis连接测试:"
redis-cli ping

echo -e "\nRedis信息:"
redis-cli info server | grep -E "(redis_version|uptime_in_seconds|connected_clients)"

echo -e "\nRedis内存使用:"
redis-cli info memory | grep -E "(used_memory_human|maxmemory_human|used_memory_peak_human)"

echo -e "\nRedis统计信息:"
redis-cli info stats | grep -E "(total_commands_processed|total_connections_received|keyspace_hits|keyspace_misses)"

echo -e "\nRedis键空间信息:"
redis-cli info keyspace

echo -e "\nRedis配置检查:"
redis-cli config get maxmemory
redis-cli config get maxmemory-policy

echo -e "\n当前连接的客户端:"
redis-cli client list | wc -l
echo "个客户端连接"

echo -e "\n缓存命中率:"
hits=$(redis-cli info stats | grep keyspace_hits | cut -d: -f2 | tr -d '\r')
misses=$(redis-cli info stats | grep keyspace_misses | cut -d: -f2 | tr -d '\r')
if [ "$hits" -gt 0 ] || [ "$misses" -gt 0 ]; then
    total=$((hits + misses))
    if [ "$total" -gt 0 ]; then
        hit_rate=$(echo "scale=2; $hits * 100 / $total" | bc -l 2>/dev/null || echo "0")
        echo "命中率: ${hit_rate}%"
    else
        echo "命中率: 0%"
    fi
else
    echo "命中率: 暂无数据"
fi
EOF

chmod +x /root/redis-monitor.sh

# 9. 测试Redis功能
echo "[STEP 8] 测试Redis功能"

# 基本功能测试
redis-cli set test_key "Hello Redis" EX 60
test_value=$(redis-cli get test_key)
if [ "$test_value" = "Hello Redis" ]; then
    echo "[SUCCESS] Redis读写测试成功"
else
    echo "[ERROR] Redis读写测试失败"
fi

# 清理测试数据
redis-cli del test_key

# 10. 显示配置信息
echo ""
echo "=========================================="
echo "Redis配置完成"
echo "=========================================="
echo "Redis服务状态: $(systemctl is-active redis)"
echo "Redis端口: 6379"
echo "Redis配置文件: $REDIS_CONF"
echo "Redis日志: /var/log/redis/redis-server.log"
echo "Redis数据目录: /var/lib/redis"
echo ""
echo "监控命令:"
echo "  查看状态: systemctl status redis"
echo "  查看日志: tail -f /var/log/redis/redis-server.log"
echo "  连接测试: redis-cli ping"
echo "  监控脚本: ./redis-monitor.sh"
echo ""
echo "下一步:"
echo "1. 将 /tmp/RedisConfig.java 复制到项目的 config 包中"
echo "2. 将 /tmp/redis_application_config.yml 内容添加到 application.yml"
echo "3. 在 pom.xml 中添加 spring-boot-starter-data-redis 依赖"
echo "4. 重新构建和部署应用"
echo "5. 在Service类中使用缓存注解"

# 显示需要添加的Maven依赖
echo ""
echo "需要添加的Maven依赖:"
cat << 'EOF'
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
</dependency>
<dependency>
    <groupId>org.apache.commons</groupId>
    <artifactId>commons-pool2</artifactId>
</dependency>
EOF

echo ""
echo "Redis缓存配置完成！"
