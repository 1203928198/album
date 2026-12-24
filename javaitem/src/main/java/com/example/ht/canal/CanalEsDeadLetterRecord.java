package com.example.ht.canal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.data.redis.connection.stream.RecordId;

/**
 * 死信队列读取记录，包含 Stream 的 recordId 与反序列化后的消息。
 *
 * <p>recordId 用于从 Redis Stream 确认并删除记录。</p>
 */
@Getter
@AllArgsConstructor
public class CanalEsDeadLetterRecord {

    private final RecordId recordId;
    private final CanalEsDeadLetterMessage message;
}
