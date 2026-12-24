package com.example.ht.canal;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessagesSummary;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

class CanalEsDeadLetterQueueTest {

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Test
    void pollAcknowledgesAndDeletesTheConsumedStreamRecord() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        StreamOperations streamOperations = mock(StreamOperations.class);
        when(redisTemplate.opsForStream()).thenReturn(streamOperations);

        RecordId recordId = RecordId.of("10-0");
        Map<String, Object> values = new HashMap<>();
        values.put("payload", "{\"operation\":\"PRODUCT_SYNC\",\"id\":1,\"submittedAt\":1}");
        MapRecord<String, Object, Object> record = (MapRecord<String, Object, Object>) (MapRecord<?, ?, ?>)
                MapRecord.create(CanalEsDeadLetterQueue.DLQ_STREAM_KEY, values).withId(recordId);
        when(streamOperations.read(any(Consumer.class), any(), any()))
                .thenReturn(Collections.singletonList(record));

        CanalEsDeadLetterQueue queue = new CanalEsDeadLetterQueue(redisTemplate, new ObjectMapper());

        assertNotNull(queue.poll());

        verify(streamOperations).acknowledge(CanalEsDeadLetterQueue.DLQ_STREAM_KEY,
                CanalEsDeadLetterQueue.DLQ_GROUP, recordId);
        verify(streamOperations).delete(CanalEsDeadLetterQueue.DLQ_STREAM_KEY, recordId);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Test
    void pollDoesNotDeleteWhenAcknowledgementFails() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        StreamOperations streamOperations = mock(StreamOperations.class);
        when(redisTemplate.opsForStream()).thenReturn(streamOperations);

        RecordId recordId = RecordId.of("11-0");
        Map<String, Object> values = new HashMap<>();
        values.put("payload", "{\"operation\":\"PRODUCT_SYNC\",\"id\":2,\"submittedAt\":1}");
        MapRecord<String, Object, Object> record = (MapRecord<String, Object, Object>) (MapRecord<?, ?, ?>)
                MapRecord.create(CanalEsDeadLetterQueue.DLQ_STREAM_KEY, values).withId(recordId);
        when(streamOperations.read(any(Consumer.class), any(), any()))
                .thenReturn(Collections.singletonList(record));
        doThrow(new RuntimeException("redis unavailable"))
                .when(streamOperations)
                .acknowledge(CanalEsDeadLetterQueue.DLQ_STREAM_KEY, CanalEsDeadLetterQueue.DLQ_GROUP, recordId);

        CanalEsDeadLetterQueue queue = new CanalEsDeadLetterQueue(redisTemplate, new ObjectMapper());

        assertNotNull(queue.poll());

        verify(streamOperations, never()).delete(CanalEsDeadLetterQueue.DLQ_STREAM_KEY, recordId);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Test
    void sizeReportsPendingMessagesInsteadOfRetainedStreamLength() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        StreamOperations streamOperations = mock(StreamOperations.class);
        when(redisTemplate.opsForStream()).thenReturn(streamOperations);
        when(streamOperations.size(CanalEsDeadLetterQueue.DLQ_STREAM_KEY)).thenReturn(100_000L);

        PendingMessagesSummary pending = mock(PendingMessagesSummary.class);
        when(pending.getTotalPendingMessages()).thenReturn(0L);
        when(streamOperations.pending(CanalEsDeadLetterQueue.DLQ_STREAM_KEY,
                CanalEsDeadLetterQueue.DLQ_GROUP)).thenReturn(pending);

        CanalEsDeadLetterQueue queue = new CanalEsDeadLetterQueue(redisTemplate, new ObjectMapper());

        assertEquals(0L, queue.size());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Test
    void sizeReportsPendingAndUndeliveredMessages() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        StreamOperations streamOperations = mock(StreamOperations.class);
        when(redisTemplate.opsForStream()).thenReturn(streamOperations);

        PendingMessagesSummary pending = mock(PendingMessagesSummary.class);
        when(pending.getTotalPendingMessages()).thenReturn(3L);
        when(streamOperations.pending(CanalEsDeadLetterQueue.DLQ_STREAM_KEY,
                CanalEsDeadLetterQueue.DLQ_GROUP)).thenReturn(pending);

        Object groupInfo = Arrays.asList(
                "name".getBytes(StandardCharsets.UTF_8),
                CanalEsDeadLetterQueue.DLQ_GROUP.getBytes(StandardCharsets.UTF_8),
                "lag".getBytes(StandardCharsets.UTF_8),
                "5".getBytes(StandardCharsets.UTF_8)
        );
        Object xinfoGroups = Collections.singletonList(groupInfo);
        when(redisTemplate.execute(any(RedisCallback.class))).thenReturn(xinfoGroups);

        CanalEsDeadLetterQueue queue = new CanalEsDeadLetterQueue(redisTemplate, new ObjectMapper());

        assertEquals(8L, queue.size());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Test
    void sizeSafelyFallsBackToZeroWhenRedisIsUnavailable() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        StreamOperations streamOperations = mock(StreamOperations.class);
        when(redisTemplate.opsForStream()).thenReturn(streamOperations);
        when(streamOperations.pending(CanalEsDeadLetterQueue.DLQ_STREAM_KEY,
                CanalEsDeadLetterQueue.DLQ_GROUP)).thenThrow(new RuntimeException("redis unavailable"));

        CanalEsDeadLetterQueue queue = new CanalEsDeadLetterQueue(redisTemplate, new ObjectMapper());

        assertEquals(0L, queue.size());
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    @Test
    void sizeKeepsPendingCountWhenLagCommandIsUnavailable() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        StreamOperations streamOperations = mock(StreamOperations.class);
        when(redisTemplate.opsForStream()).thenReturn(streamOperations);

        PendingMessagesSummary pending = mock(PendingMessagesSummary.class);
        when(pending.getTotalPendingMessages()).thenReturn(3L);
        when(streamOperations.pending(CanalEsDeadLetterQueue.DLQ_STREAM_KEY,
                CanalEsDeadLetterQueue.DLQ_GROUP)).thenReturn(pending);
        when(redisTemplate.execute(any(RedisCallback.class)))
                .thenThrow(new RuntimeException("XINFO unavailable"));

        CanalEsDeadLetterQueue queue = new CanalEsDeadLetterQueue(redisTemplate, new ObjectMapper());

        assertEquals(3L, queue.size());
    }

}
