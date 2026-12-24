package com.example.ht.imagesearch.es;

import com.example.ht.config.ImageSearchClientConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ImageSearchEsBackfillService {

    private final JdbcTemplate jdbcTemplate;
    private final ImageSearchClientConfig config;
    private final ImageSearchElasticsearchClient elasticsearchClient;

    public Map<String, Object> status() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("associationStore", config.getAssociationStore());
        value.put("projectionEnabled", config.getElasticsearchProjectionEnabled());
        value.put("workerEnabled", config.getElasticsearchWorkerEnabled());
        value.put("reconcileEnabled", config.getElasticsearchReconcileEnabled());
        value.put("fallbackEnabled", config.getElasticsearchFallbackEnabled());
        value.put("alias", config.getElasticsearchAssociationAlias());
        value.put("healthy", elasticsearchClient.isHealthy());
        if (Boolean.TRUE.equals(config.getElasticsearchProjectionEnabled())) {
            List<Map<String, Object>> counts = jdbcTemplate.queryForList(
                    "SELECT status, COUNT(*) AS task_count FROM " +
                            config.getElasticsearchTaskTable() + " GROUP BY status"
            );
            value.put("taskCounts", counts);
        }
        return value;
    }

    public Map<String, Object> enqueueAfter(long afterIndexId, Integer requestedLimit) {
        if (!Boolean.TRUE.equals(config.getElasticsearchProjectionEnabled())) {
            throw new IllegalStateException("ES projection is disabled");
        }
        int configuredLimit = bounded(config.getElasticsearchBackfillBatchSize(), 1000, 1, 10000);
        int limit = requestedLimit == null ? configuredLimit : Math.min(configuredLimit, Math.max(1, requestedLimit));
        List<Long> indexIds = jdbcTemplate.queryForList(
                "SELECT f.index_id FROM " + config.getAssociationTable() + " f " +
                        "WHERE f.index_id>? ORDER BY f.index_id LIMIT ?",
                Long.class,
                Math.max(0L, afterIndexId),
                limit
        );
        enqueueIndexIds(indexIds);
        long nextIndexId = indexIds.isEmpty() ? Math.max(0L, afterIndexId) : indexIds.get(indexIds.size() - 1);
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("enqueued", indexIds.size());
        value.put("nextIndexId", nextIndexId);
        value.put("hasMore", indexIds.size() == limit);
        return value;
    }

    @Scheduled(fixedDelayString = "${image-search.elasticsearch-reconcile-delay-ms:60000}")
    public void reconcileRecentChanges() {
        if (!Boolean.TRUE.equals(config.getElasticsearchProjectionEnabled())
                || !Boolean.TRUE.equals(config.getElasticsearchWorkerEnabled())
                || !Boolean.TRUE.equals(config.getElasticsearchReconcileEnabled())) {
            return;
        }
        int lookbackMinutes = bounded(config.getElasticsearchReconcileLookbackMinutes(), 10, 1, 1440);
        int batchSize = bounded(config.getElasticsearchReconcileBatchSize(), 10000, 1, 10000);
        try {
            List<Long> indexIds = jdbcTemplate.queryForList(
                    "SELECT f.index_id FROM " + config.getAssociationTable() + " f " +
                            "WHERE f.index_update_time>=DATE_SUB(NOW(), INTERVAL ? MINUTE) " +
                            "OR f.sync_time>=DATE_SUB(NOW(), INTERVAL ? MINUTE) " +
                            "OR f.create_time>=DATE_SUB(NOW(), INTERVAL ? MINUTE) " +
                            "ORDER BY f.index_id LIMIT ?",
                    Long.class,
                    lookbackMinutes,
                    lookbackMinutes,
                    lookbackMinutes,
                    batchSize
            );
            enqueueIndexIds(indexIds);
            if (!indexIds.isEmpty()) {
                log.info("ES 关联增量对账已入队: rows={}, lookbackMinutes={}", indexIds.size(), lookbackMinutes);
            }
        } catch (RuntimeException e) {
            log.warn("ES 关联增量对账失败，现有搜索与投影任务不受影响", e);
        }
    }

    private void enqueueIndexIds(List<Long> indexIds) {
        if (indexIds == null || indexIds.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(
                    "INSERT INTO " + config.getElasticsearchTaskTable() + "(" +
                            "task_key, index_id, operation, status, next_retry_time) " +
                            "VALUES (?, ?, 'UPSERT', 0, NOW()) " +
                            "ON DUPLICATE KEY UPDATE operation='UPSERT', event_version=event_version+1, " +
                            "claimed_version=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                            "THEN claimed_version ELSE NULL END, " +
                            "lease_token=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                            "THEN lease_token ELSE NULL END, " +
                            "lease_until=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                            "THEN lease_until ELSE NULL END, " +
                            "retry_count=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                            "THEN retry_count ELSE 0 END, " +
                            "next_retry_time=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                            "THEN next_retry_time ELSE NOW() END, " +
                            "last_error=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                            "THEN last_error ELSE NULL END, " +
                            "status=CASE WHEN status=1 AND lease_until IS NOT NULL AND lease_until>=NOW() " +
                            "THEN 1 ELSE 0 END, update_time=NOW()",
                    new BatchPreparedStatementSetter() {
                        @Override
                        public void setValues(PreparedStatement ps, int index) throws SQLException {
                            Long indexId = indexIds.get(index);
                            ps.setString(1, "index:" + indexId);
                            ps.setLong(2, indexId);
                        }

                        @Override
                        public int getBatchSize() {
                            return indexIds.size();
                        }
                    }
        );
    }

    public Map<String, Object> switchAssociationStore(String requestedMode) {
        String mode = requestedMode == null ? "" : requestedMode.trim().toLowerCase();
        if (!"mysql".equals(mode) && !"shadow".equals(mode) && !"es".equals(mode)) {
            throw new IllegalArgumentException("mode must be mysql, shadow or es");
        }
        if (!"mysql".equals(mode) && !Boolean.TRUE.equals(config.getElasticsearchProjectionEnabled())) {
            throw new IllegalStateException("ES projection is disabled");
        }
        String previousMode = config.getAssociationStore();
        config.setAssociationStore(mode);
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("previousMode", previousMode);
        value.put("associationStore", mode);
        value.put("fallbackEnabled", config.getElasticsearchFallbackEnabled());
        value.put("persistent", false);
        value.put("notice", "运行时切换仅对当前实例有效，重启后恢复环境变量配置");
        return value;
    }

    private int bounded(Integer value, int fallback, int minimum, int maximum) {
        int resolved = value == null ? fallback : value;
        return Math.max(minimum, Math.min(maximum, resolved));
    }
}
