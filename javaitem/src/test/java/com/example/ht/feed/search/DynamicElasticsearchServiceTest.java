package com.example.ht.feed.search;

import com.example.ht.config.ImageSearchClientConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DynamicElasticsearchServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void cursorPreservesTimeSortAndTieBreaker() throws Exception {
        DynamicElasticsearchService service = service();
        JsonNode sort = objectMapper.readTree("[\"2026-08-18T02:40:00Z\",987654321]");

        String token = service.encodeCursor(sort);
        List<Object> decoded = service.decodeCursor(token, false);

        assertEquals("2026-08-18T02:40:00Z", decoded.get(0));
        assertEquals(987654321, ((Number) decoded.get(1)).intValue());
    }

    @Test
    void cursorRejectsWrongSortShape() throws Exception {
        DynamicElasticsearchService service = service();
        String timeCursor = service.encodeCursor(objectMapper.readTree("[\"2026-08-18T02:40:00Z\",1]"));

        assertThrows(IllegalArgumentException.class, () -> service.decodeCursor(timeCursor, true));
    }

    private DynamicElasticsearchService service() {
        DynamicFeedSearchProperties properties = new DynamicFeedSearchProperties();
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setElasticsearchUrl("http://127.0.0.1:19200");
        return new DynamicElasticsearchService(properties, config, objectMapper);
    }
}
