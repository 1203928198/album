package com.example.ht.imagesearch.es;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.entity.Product;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

class ShopProductElasticsearchClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ShopProductElasticsearchClient client = new ShopProductElasticsearchClient(
            new ImageSearchClientConfig(),
            mock(ImageSearchElasticsearchClient.class),
            objectMapper
    );

    @Test
    void mapsSnakeCaseProductProjectionWithoutCopyingUnrelatedFields() throws Exception {
        Product product = client.toProduct(objectMapper.readTree("{"
                + "\"id\":42,\"name\":\"test\",\"status\":1,\"deleted\":0,"
                + "\"create_user_id\":7,\"image_list\":[\"a.jpg\"],"
                + "\"price_num\":\"12.50\",\"inventory\":3,"
                + "\"create_time\":\"2026-08-15 12:00:00\"}"
        ));

        assertEquals(42L, product.getId());
        assertEquals("test", product.getName());
        assertEquals(1, product.getStatus());
        assertEquals(0, product.getDeleted());
        assertEquals(7L, product.getCreateUserId());
        assertEquals("[\"a.jpg\"]", product.getImageList());
        assertEquals(new BigDecimal("12.50"), product.getPriceNum());
        assertEquals(3, product.getInventory());
        assertEquals(2026, product.getCreateTime().getYear());
    }

    @Test
    void acceptsCommonCamelCaseProductProjection() throws Exception {
        Product product = client.toProduct(objectMapper.readTree("{"
                + "\"productId\":43,\"status\":1,\"createUserId\":8,"
                + "\"mainImageDocId\":99,\"priceType\":1,\"updateTime\":\"2026-08-15T12:30:00\"}"
        ));

        assertEquals(43L, product.getId());
        assertEquals(8L, product.getCreateUserId());
        assertEquals(99L, product.getMainImageDocId());
        assertEquals(1, product.getPriceType());
        assertEquals(30, product.getUpdateTime().getMinute());
    }

    @Test
    @SuppressWarnings("unchecked")
    void filterProjectionDoesNotFetchLargeDisplayFields() throws Exception {
        ImageSearchElasticsearchClient elasticsearchClient = mock(ImageSearchElasticsearchClient.class);
        when(elasticsearchClient.searchIndex(anyString(), org.mockito.ArgumentMatchers.anyMap()))
                .thenReturn(objectMapper.readTree("{\"hits\":{\"hits\":[]}}"));
        ShopProductElasticsearchClient projectionClient = new ShopProductElasticsearchClient(
                new ImageSearchClientConfig(), elasticsearchClient, objectMapper);

        projectionClient.findFilterProjectionByIds(java.util.Collections.singletonList(42L));

        ArgumentCaptor<Map<String, Object>> request = ArgumentCaptor.forClass(Map.class);
        verify(elasticsearchClient).searchIndex(anyString(), request.capture());
        List<String> source = (List<String>) request.getValue().get("_source");
        assertTrue(source.contains("id"));
        assertTrue(source.contains("status"));
        assertTrue(source.contains("deleted"));
        assertFalse(source.contains("description"));
        assertFalse(source.contains("imageList"));
    }
}
