package com.example.ht.imagesearch.service.impl;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageSearchSyncStatsEsOnlyTest {

    @Test
    void acceptsOnlySearchStatSources() {
        assertDoesNotThrow(() -> ImageSearchSyncStatsServiceImpl.requireSearchStatSource(
                "/stats/overview",
                Collections.<String, Object>singletonMap("statsSource", "search_stat")
        ));
        assertDoesNotThrow(() -> ImageSearchSyncStatsServiceImpl.requireSearchStatSource(
                "/stats/overview",
                Collections.<String, Object>singletonMap("statsSource", "search_stat_reconciled")
        ));
    }

    @Test
    void rejectsMysqlOrMissingSources() {
        Map<String, Object> mysql = new HashMap<String, Object>();
        mysql.put("statsSource", "mysql");

        IllegalStateException mysqlError = assertThrows(
                IllegalStateException.class,
                () -> ImageSearchSyncStatsServiceImpl.requireSearchStatSource("/stats/users", mysql)
        );
        IllegalStateException missingError = assertThrows(
                IllegalStateException.class,
                () -> ImageSearchSyncStatsServiceImpl.requireSearchStatSource(
                        "/stats/images",
                        Collections.<String, Object>emptyMap()
                )
        );

        assertTrue(mysqlError.getMessage().contains("mysql"));
        assertTrue(missingError.getMessage().contains("missing"));
    }
}
