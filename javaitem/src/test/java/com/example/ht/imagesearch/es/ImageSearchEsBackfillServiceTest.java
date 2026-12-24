package com.example.ht.imagesearch.es;

import com.example.ht.config.ImageSearchClientConfig;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class ImageSearchEsBackfillServiceTest {

    @Test
    void runtimeModeSwitchIsExplicitlyNonPersistent() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        config.setElasticsearchProjectionEnabled(true);
        ImageSearchEsBackfillService service = new ImageSearchEsBackfillService(
                mock(JdbcTemplate.class),
                config,
                mock(ImageSearchElasticsearchClient.class)
        );

        Map<String, Object> result = service.switchAssociationStore("shadow");

        assertEquals("mysql", result.get("previousMode"));
        assertEquals("shadow", result.get("associationStore"));
        assertFalse((Boolean) result.get("persistent"));
    }

    @Test
    void esModeIsRejectedWhenProjectionIsDisabled() {
        ImageSearchClientConfig config = new ImageSearchClientConfig();
        ImageSearchEsBackfillService service = new ImageSearchEsBackfillService(
                mock(JdbcTemplate.class),
                config,
                mock(ImageSearchElasticsearchClient.class)
        );

        assertThrows(IllegalStateException.class, () -> service.switchAssociationStore("es"));
    }
}
