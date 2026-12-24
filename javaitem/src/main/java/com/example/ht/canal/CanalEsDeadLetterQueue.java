package com.example.ht.canal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessagesSummary;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Canal → ES 同步失败事件的死信队列（基于 Redis Stream）。
 *
 * <p>相比 Redis List，Stream 支持 ACK 与消费组，具备以下优势：
 * <ul>
 *   <li>消息持久化，应用重启不丢失</li>
 *   <li>支持消费组与 ACK，多实例可分摊重试且避免重复消费</li>
 *   <li>消息处理失败后不会被删除，可再次投递</li>
 * </ul>
 * </p>
 *
 * <p>当前实现采用"poll 即确认并删除"语义与异步重试配合：消息被取出后立即 ACK 并从
 * Stream 删除，随后投递到 {@link CanalEsSyncService#asyncRetryFromDeadLetter} 异步重试；
 * 若异步重试仍失败，会再次 {@link #offer(CanalEsDeadLetterMessage)} 入队（retryCount + 1）。
 * 因此业务上不会丢失消息，最多出现重复重试。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CanalEsDeadLetterQueue {

    /** 死信队列 Redis Stream Key */
    public static final String DLQ_STREAM_KEY = "canal:es:dead-letter";
    /** 消费组名 */
    public static final String DLQ_GROUP = "canal-es-consumer";
    /** 消费者名（带实例标识，避免多实例冲突） */
    private static final String DLQ_CONSUMER = "consumer-" + System.currentTimeMillis();

    /** 最大流长度：超过后自动截断最旧消息 */
    private static final int MAX_STREAM_LEN = 100_000;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    @org.springframework.beans.factory.annotation.Autowired
    private RedissonClient redissonClient;

    @PostConstruct
    public void init() {
        try {
            // 兼容历史遗留：若 key 已存在但类型不是 Stream（如旧版误用 string/list 等），删除重建
            DataType type = redisTemplate.type(DLQ_STREAM_KEY);
            if (type != null && type != DataType.STREAM) {
                log.warn("[Canal] 死信队列 key 类型异常({})，删除后重建: key={}", type, DLQ_STREAM_KEY);
                redisTemplate.delete(DLQ_STREAM_KEY);
            }
            redisTemplate.opsForStream().createGroup(DLQ_STREAM_KEY, ReadOffset.from("0"), DLQ_GROUP);
            log.info("创建/确认死信队列消费者组: stream={}, group={}", DLQ_STREAM_KEY, DLQ_GROUP);
        } catch (Exception e) {
            log.debug("死信队列消费者组已存在: {}", e.getMessage());
        }
    }

    /**
     * 入队（序列化失败时丢弃并记录日志，不向上抛异常）。
     * 使用 XADD 并限制流最大长度，防止无限增长。
     */
    public void offer(CanalEsDeadLetterMessage message) {
        try {
            Map<String, String> body = new HashMap<>();
            body.put("payload", objectMapper.writeValueAsString(message));

            // XADD canal:es:dead-letter MAXLEN ~ 100000 * field payload
            redisTemplate.opsForStream().add(MapRecord.create(DLQ_STREAM_KEY, body));

            // 裁剪流长度（非精确，避免频繁 trim）
            trimStreamApprox();

            log.info("[Canal] 事件进入死信队列: operation={}, id={}, retryCount={}",
                    message.getOperation(), message.getId(), message.getRetryCount());
        } catch (JsonProcessingException e) {
            log.error("[Canal] 死信消息序列化失败，丢弃: {}", message, e);
        }
    }

    /**
     * 出队（队列为空或反序列化失败时返回 null）。
     * 消息取出后立即 ACK 并从 Stream 删除，重试失败需再次入队。
     */
    public CanalEsDeadLetterRecord poll() {
        try {
            List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream().read(
                    Consumer.from(DLQ_GROUP, DLQ_CONSUMER),
                    StreamReadOptions.empty().count(1).block(Duration.ofMillis(100)),
                    StreamOffset.create(DLQ_STREAM_KEY, ReadOffset.lastConsumed())
            );
            if (records == null || records.isEmpty()) {
                return null;
            }
            MapRecord<String, Object, Object> record = records.get(0);
            try {
                Object payloadObj = record.getValue().get("payload");
                if (payloadObj == null) {
                    log.error("[Canal] 死信消息缺少 payload，确认消息: recordId={}", record.getId());
                    ackAndDelete(record.getId());
                    return null;
                }
                CanalEsDeadLetterMessage message = objectMapper.readValue(payloadObj.toString(), CanalEsDeadLetterMessage.class);
                ackAndDelete(record.getId());
                return new CanalEsDeadLetterRecord(record.getId(), message);
            } catch (Exception e) {
                log.error("[Canal] 死信消息反序列化失败，确认消息: recordId={}", record.getId(), e);
                ackAndDelete(record.getId());
                return null;
            }
        } catch (Exception e) {
            log.error("[Canal] 死信队列读取异常", e);
            return null;
        }
    }

    /**
     * 向 Redis Stream 确认消息。
     */
    public void ack(RecordId recordId) {
        ackInternal(recordId);
    }

    private boolean ackInternal(RecordId recordId) {
        try {
            redisTemplate.opsForStream().acknowledge(DLQ_STREAM_KEY, DLQ_GROUP, recordId);
            return true;
        } catch (Exception e) {
            log.warn("[Canal] 死信消息 ACK 失败: recordId={}", recordId, e);
            return false;
        }
    }

    /**
     * 从 Redis Stream 删除已确认的原始记录。
     *
     * <p>XACK 只会移除消费组的 Pending 状态，不会删除 Stream 记录；
     * XDEL 与 XACK 配合，避免已消费的死信长期占用 Stream 长度。</p>
     */
    public void delete(RecordId recordId) {
        try {
            redisTemplate.opsForStream().delete(DLQ_STREAM_KEY, recordId);
        } catch (Exception e) {
            log.warn("[Canal] 死信消息删除失败: recordId={}", recordId, e);
        }
    }

    private void ackAndDelete(RecordId recordId) {
        if (ackInternal(recordId)) {
            delete(recordId);
        }
    }

    /**
     * 当前死信队列大小。
     *
     * <p>这里返回消费组真正尚未处理的消息数，而不是 Stream 的保留长度。
     * Stream 会通过 XTRIM 保留最多 {@link #MAX_STREAM_LEN} 条历史记录，因此
     * {@code XLEN} 不能代表实际积压。实际 backlog = pending + lag：</p>
     * <ul>
     *     <li>pending：已投递给消费者但尚未 ACK 的消息</li>
     *     <li>lag：尚未投递给消费组的新消息</li>
     * </ul>
     */
    public Long size() {
        try {
            StreamOperations<String, String, String> streamOperations = redisTemplate.opsForStream();
            PendingMessagesSummary pending = streamOperations.pending(DLQ_STREAM_KEY, DLQ_GROUP);
            long pendingCount = pending == null ? 0L : pending.getTotalPendingMessages();
            return pendingCount + readGroupLag();
        } catch (Exception e) {
            log.warn("[Canal] 获取死信队列长度失败", e);
            return 0L;
        }
    }

    /**
     * 读取 Redis 7 XINFO GROUPS 返回的 lag 字段。
     *
     * <p>Spring Data Redis 2.7 的 {@code XInfoGroup} 没有暴露 lag，因此通过
     * 底层命令读取。旧版 Redis 或未返回 lag 时按 0 处理，pending 仍然有效。</p>
     */
    private long readGroupLag() {
        try {
            Object response = redisTemplate.execute((RedisCallback<Object>) connection ->
                    connection.execute("XINFO",
                            bytes("GROUPS"),
                            bytes(DLQ_STREAM_KEY)));
            if (!(response instanceof Collection)) {
                return 0L;
            }
            for (Object groupEntry : (Collection<?>) response) {
                if (!(groupEntry instanceof Collection)) {
                    continue;
                }
                Map<String, Object> fields = keyValueFields((Collection<?>) groupEntry);
                if (DLQ_GROUP.equals(asString(fields.get("name")))) {
                    return nonNegativeLong(fields.get("lag"));
                }
            }
            return 0L;
        } catch (Exception e) {
            // Redis 6 or ACL-restricted instances may not support XINFO GROUPS/lag;
            // the pending count is still useful and is handled by the caller.
            log.debug("[Canal] 读取死信消费组 lag 失败，按 0 处理", e);
            return 0L;
        }
    }

    private static Map<String, Object> keyValueFields(Collection<?> values) {
        Map<String, Object> fields = new HashMap<>();
        Object[] array = values.toArray();
        for (int i = 0; i + 1 < array.length; i += 2) {
            fields.put(asString(array[i]), array[i + 1]);
        }
        return fields;
    }

    private static String asString(Object value) {
        if (value instanceof byte[]) {
            return new String((byte[]) value, StandardCharsets.UTF_8);
        }
        return value == null ? null : value.toString();
    }

    private static long nonNegativeLong(Object value) {
        try {
            return Math.max(0L, Long.parseLong(asString(value)));
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 近似裁剪 Stream 长度（{@code XTRIM ... MAXLEN ~ 100000}），避免死信无限堆积。
     *
     * <p>先走底层 {@code XTRIM}；spring-data-redis 适配层不可用时抛的是
     * {@code AbstractMethodError}（属 {@link Error}），故 catch 带 {@link LinkageError}，
     * 并退回 Redisson {@code trimNonStrict}。裁剪失败只记日志，不向外抛。</p>
     */
    private void trimStreamApprox() {
        try {
            // XTRIM canal:es:dead-letter MAXLEN ~ 100000
            redisTemplate.execute((RedisCallback<Object>) connection ->
                    connection.execute("XTRIM", bytes(DLQ_STREAM_KEY), bytes("MAXLEN"),
                            bytes("~"), bytes(String.valueOf(MAX_STREAM_LEN))));
        } catch (Exception | LinkageError e) {
            log.debug("[Canal] 死信队列 XTRIM 不可用，改用 Redisson 裁剪: {}", e.toString());
            try {
                // 退路：Redisson 原生 XTRIM MAXLEN ~
                redissonClient.getStream(DLQ_STREAM_KEY).trimNonStrict(MAX_STREAM_LEN);
            } catch (Exception | LinkageError fallbackError) {
                log.warn("[Canal] 死信队列裁剪失败: key={}", DLQ_STREAM_KEY, fallbackError);
            }
        }
    }
}
