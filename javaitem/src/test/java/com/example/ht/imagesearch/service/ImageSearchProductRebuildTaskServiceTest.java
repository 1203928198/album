package com.example.ht.imagesearch.service;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductDocIndexService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageSearchProductRebuildTaskServiceTest {

    private JdbcTemplate jdbcTemplate;
    private ImageSearchClientConfig config;
    private ProductMapper productMapper;
    private ProductDocIndexService productDocIndexService;
    private ImageSearchProductRebuildTaskService service;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        config = new ImageSearchClientConfig();
        productMapper = mock(ProductMapper.class);
        productDocIndexService = mock(ProductDocIndexService.class);
        service = new ImageSearchProductRebuildTaskService(
                jdbcTemplate,
                config,
                productMapper,
                productDocIndexService
        );
    }

    @AfterEach
    void tearDown() {
        service.shutdownLeaseHeartbeat();
    }

    @Test
    void shouldCoalesceProductRebuildIntoOnePendingTask() {
        config.setProductRebuildTaskEnabled(true);

        service.enqueue(42L);

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> firstArg = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Object> secondArg = ArgumentCaptor.forClass(Object.class);
        verify(jdbcTemplate).update(sql.capture(), firstArg.capture(), secondArg.capture());
        assertTrue(sql.getValue().contains("'product_rebuild'"));
        assertEquals("product_rebuild:42", firstArg.getValue());
        assertEquals(42L, secondArg.getValue());
        assertTrue(sql.getValue().contains("ON DUPLICATE KEY UPDATE"));
        assertTrue(sql.getValue().contains("event_version=event_version+1"));
        assertTrue(sql.getValue().contains("THEN lease_token ELSE NULL"));
    }

    @Test
    void shouldNotPollWhenWorkerFlagIsDisabled() {
        config.setProductRebuildTaskEnabled(true);
        config.setProductRebuildWorkerEnabled(false);

        service.processPendingTasks();

        verify(jdbcTemplate, never()).query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), any());
    }

    @Test
    void shouldRebuildAndCompleteClaimedTask() {
        config.setProductRebuildTaskEnabled(true);
        service.shutdownLeaseHeartbeat();
        jdbcTemplate = mock(JdbcTemplate.class, invocation ->
                "update".equals(invocation.getMethod().getName()) ? 1 : org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation)
        );
        service = new ImageSearchProductRebuildTaskService(
                jdbcTemplate,
                config,
                productMapper,
                productDocIndexService
        );
        Product product = new Product();
        product.setId(42L);
        product.setStatus(1);
        when(productMapper.selectById(42L)).thenReturn(product);
        ImageSearchProductRebuildTaskService.RebuildTask task =
                new ImageSearchProductRebuildTaskService.RebuildTask(7L, "task-7", 42L, 0);

        service.processClaimedTask(task, "lease-token");

        verify(productDocIndexService).rebuildByProduct(product);
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.contains("claimed_version=event_version THEN 2 ELSE 0"),
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.eq("task-7"),
                org.mockito.ArgumentMatchers.eq("lease-token")
        );
    }

    @Test
    void shouldAllowAnExpiredLeaseToBeReclaimed() {
        config.setProductRebuildTaskEnabled(true);
        config.setProductRebuildWorkerEnabled(true);
        when(jdbcTemplate.query(
                anyString(),
                any(org.springframework.jdbc.core.RowMapper.class),
                any()
        )).thenReturn(java.util.Collections.emptyList());

        service.processPendingTasks();

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(sql.capture(), any(), any(), any());
        assertTrue(sql.getValue().contains("status=1 AND lease_until<NOW()"));
    }
}
