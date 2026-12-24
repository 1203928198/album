package com.example.ht.imagesearch.es;

import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.imagesearch.es.ImageSearchElasticsearchClient.ProjectionDocument;
import com.example.ht.imagesearch.service.SyncHotConfigService;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImageSearchEsProjectionWorker {

    private final JdbcTemplate jdbcTemplate;
    private final ImageSearchClientConfig config;
    private final ImageSearchElasticsearchClient elasticsearchClient;

    /** 单条批量 UPDATE 承载的最大任务数：保持参数量可控（1+2*500=1001 个占位符）。 */
    private static final int MAX_TASKS_PER_STATEMENT = 500;

    /** 心跳节流：下一轮实际轮询允许的最早时间戳（热更轮询间隔改库即时生效） */
    private volatile long nextPollAtMillis;

    /**
     * 搜图同步/统计参数热更配置（需求 9-1）。测试直接 new 本类时为 null，
     * 相关取值自动回退到 {@code ImageSearchClientConfig}/env 默认，语义不变。
     */
    @Autowired
    private SyncHotConfigService syncHotConfigService;

    /**
     * 心跳调度（固定 1s）：实际轮询按热更间隔 {@code sync_es_projection_poll_delay_ms}
     * 节流执行（缺省回退 env image-search.elasticsearch-task-poll-delay-ms=5000），
     * 从而实现"轮询间隔改库即时生效、无需重启"。
     */
    @Scheduled(fixedDelay = 1000)
    public void scheduledPollTick() {
        if (!Boolean.TRUE.equals(config.getElasticsearchProjectionEnabled())
                || !Boolean.TRUE.equals(config.getElasticsearchWorkerEnabled())) {
            return;
        }
        long pollDelayMs = resolvePollDelayMs();
        long now = System.currentTimeMillis();
        if (now < nextPollAtMillis) {
            return;
        }
        try {
            processPendingTasks();
        } finally {
            nextPollAtMillis = System.currentTimeMillis() + pollDelayMs;
        }
    }

    /**
     * 单轮轮询：每次轮询读取热更批大小（需求 9-1），
     * 由 {@link #scheduledPollTick} 节流调用，也可手动触发。
     */
    public void processPendingTasks() {
        if (!Boolean.TRUE.equals(config.getElasticsearchProjectionEnabled())
                || !Boolean.TRUE.equals(config.getElasticsearchWorkerEnabled())) {
            return;
        }
        elasticsearchClient.ensureAssociationIndex();
        int batchSize = resolveBatchSize();
        int leaseSeconds = bounded(config.getElasticsearchTaskLeaseSeconds(), 120, 30, 3600);
        String token = UUID.randomUUID().toString().replace("-", "");
        String taskTable = config.getElasticsearchTaskTable();
        jdbcTemplate.update(
                "UPDATE " + taskTable + " SET status=1, claimed_version=event_version, " +
                        "lease_token=?, lease_until=DATE_ADD(NOW(), INTERVAL ? SECOND), update_time=NOW() " +
                        "WHERE ((status IN (0,3) AND (next_retry_time IS NULL OR next_retry_time<=NOW()) " +
                        "AND (lease_until IS NULL OR lease_until<NOW())) OR (status=1 AND lease_until<NOW())) " +
                        "ORDER BY id LIMIT ?",
                token,
                leaseSeconds,
                batchSize
        );
        List<ProjectionTask> tasks = jdbcTemplate.query(
                "SELECT id, task_key, index_id, operation, retry_count " +
                        "FROM " + taskTable + " " +
                        "WHERE status=1 AND lease_token=? ORDER BY id",
                (rs, rowNum) -> new ProjectionTask(
                        rs.getLong("id"),
                        rs.getString("task_key"),
                        rs.getLong("index_id"),
                        rs.getString("operation"),
                        rs.getInt("retry_count")
                ),
                token
        );
        if (tasks.isEmpty()) {
            cleanupCompletedTasks();
            return;
        }
        try {
            applyTasks(tasks);
            completeTasks(tasks, token);
        } catch (RuntimeException e) {
            failTasks(tasks, token, e);
            log.error("ES 投影批次执行失败: taskCount={}", tasks.size(), e);
        }
        cleanupCompletedTasks();
    }

    void applyTasks(List<ProjectionTask> tasks) {
        List<Long> upsertIds = tasks.stream()
                .filter(task -> !"DELETE".equalsIgnoreCase(task.getOperation()))
                .map(ProjectionTask::getIndexId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, ProjectionDocument> documents = loadDocuments(upsertIds);
        List<ProjectionDocument> upserts = new ArrayList<>();
        List<Long> deletes = new ArrayList<>();
        for (ProjectionTask task : tasks) {
            ProjectionDocument document = documents.get(task.getIndexId());
            if ("DELETE".equalsIgnoreCase(task.getOperation()) || document == null) {
                deletes.add(task.getIndexId());
            } else {
                upserts.add(document);
            }
        }
        elasticsearchClient.bulkUpsert(upserts);
        elasticsearchClient.bulkDelete(deletes);
    }

    private Map<Long, ProjectionDocument> loadDocuments(List<Long> indexIds) {
        if (indexIds.isEmpty()) {
            return Collections.emptyMap();
        }
        String placeholders = indexIds.stream().map(id -> "?").collect(Collectors.joining(","));
        List<ProjectionDocument> rows = jdbcTemplate.query(
                "SELECT f.embedding_id, f.index_id, f.product_id, f.owner_user_id, f.doc_id, " +
                        "pdi.role, f.source_type, f.ext, f.is_video, f.doc_deleted, f.content_sha256, " +
                        "f.embedding_status, f.sync_status, f.qdrant_point_id, f.index_update_time, " +
                        "f.doc_update_time, f.sync_time, f.last_attempt_time, f.error_type, f.error_message, " +
                        "d.original_name, d.mime_type, d.local_key, d.cos_key, d.oss_key, f.create_time, f.update_time " +
                        "FROM " + config.getAssociationTable() + " f " +
                        "LEFT JOIN sys_product_doc_index pdi ON pdi.id=f.index_id " +
                        "LEFT JOIN sys_doc d ON d.id=f.doc_id " +
                        "WHERE f.index_id IN (" + placeholders + ") ",
                (rs, rowNum) -> new ProjectionDocument(
                        nullableLong(rs, "embedding_id"),
                        nullableLong(rs, "index_id"),
                        nullableLong(rs, "product_id"),
                        nullableLong(rs, "owner_user_id"),
                        nullableLong(rs, "doc_id"),
                        nullableInteger(rs, "role"),
                        nullableInteger(rs, "source_type"),
                        rs.getString("ext"),
                        nullableInteger(rs, "is_video"),
                        nullableInteger(rs, "doc_deleted"),
                        rs.getString("content_sha256"),
                        nullableInteger(rs, "embedding_status"),
                        nullableInteger(rs, "sync_status"),
                        rs.getString("qdrant_point_id"),
                        isoTime(rs.getTimestamp("index_update_time")),
                        isoTime(rs.getTimestamp("doc_update_time")),
                        isoTime(rs.getTimestamp("sync_time")),
                        isoTime(rs.getTimestamp("last_attempt_time")),
                        rs.getString("error_type"),
                        rs.getString("error_message"),
                        rs.getString("original_name"),
                        rs.getString("mime_type"),
                        rs.getString("local_key"),
                        rs.getString("cos_key"),
                        rs.getString("oss_key"),
                        isoTime(rs.getTimestamp("create_time")),
                        isoTime(rs.getTimestamp("update_time"))
                ),
                indexIds.toArray()
        );
        Map<Long, ProjectionDocument> result = new LinkedHashMap<>();
        for (ProjectionDocument row : rows) {
            if (row.getIndexId() != null) {
                result.put(row.getIndexId(), row);
            }
        }
        return result;
    }

    /**
     * 批量完成任务（替代原逐条 {@code complete}）：把"每条任务 1 次 UPDATE"合并为
     * "每 {@value #MAX_TASKS_PER_STATEMENT} 条任务 1 次 UPDATE"。
     *
     * <p><b>语义等价性</b>：SET 的 CASE 表达式与 WHERE 守卫逐字沿用逐条版本
     * （{@code status=1 AND lease_token=? AND (id,task_key) IN ((?,?),...)}），
     * 所以"哪条任务满足完成条件""被写成什么值"与逐条版本完全一致，
     * 区别只有语句数量：批 200 从 200 次 UPDATE 降到 1 次。
     *
     * <p><b>异常语义</b>：守卫未命中（租约被其它 worker 抢走 / id 被重新绑定到别的 task_key）
     * 时与逐条版本一样抛 {@link IllegalStateException}，由 {@link #processPendingTasks()}
     * 的 catch 走整批失败分支——已经完成的行因为守卫不再命中，{@link #failTasks} 对它们是空操作，
     * 因此不会把"已算成功"的任务改写成失败。
     *
     * <p><b>已知差异</b>：逐条版本在第一条守卫未命中时会中断循环，后续仍持租约的行会被
     * 置为失败并计一次退避；批量版本已经把"守卫命中"的行全部完成，若之后才检测到
     * 某行守卫未命中，那些行保持"完成"状态（它们的 ES 写入确实已整批成功）。
     * 该分支只在租约竞争窗口内出现，且结果只会更少一次幂等的重复 upsert，不影响数据正确性。
     */
    void completeTasks(List<ProjectionTask> tasks, String token) {
        for (List<ProjectionTask> chunk : partition(tasks)) {
            int updated = jdbcTemplate.update(completeSql(chunk.size()), completeArgs(chunk, token));
            if (updated != chunk.size()) {
                throw new IllegalStateException("ES projection task completion lease check failed");
            }
        }
    }

    /**
     * 批量置失败（替代原逐条 {@code fail}）：按"认领时读到的 retry_count"分组，
     * 每组 1 条 UPDATE，组内再按 {@value #MAX_TASKS_PER_STATEMENT} 分片。
     *
     * <p><b>分组键为什么是 retry_count</b>：逐条版本每条任务写入的三个值
     * （目标 status、retry_count、退避秒数）完全由该任务认领时的 retry_count 决定，
     * 而 last_error 整批相同（同一个异常对象），所以同组任务的目标行列值逐条一致，
     * 合并成一条 UPDATE 后每行的计算结果不变。真实重试次数上限为 8 时最多 9 组，
     * 即批 200 从 200 次 UPDATE 降到 ≤9 次（通常 1~3 组）。
     *
     * <p><b>语义等价性</b>：退避仍是 {@code min(3600, 30 * 2^min(认领retry_count,7))} 秒，
     * 终态判定仍是 {@code 认领retry_count+1 >= maxRetries ? 4 : 3}（逐行求值，分组不改变任何一条的判定），
     * WHERE 守卫（含 {@code claimed_version<>event_version} 的 CASE 分支）逐字沿用，
     * 且逐条版本本身不回查影响行数、不抛异常，所以"哪些行被更新""更新成什么"一致。
     *
     * <p><b>唯一差异</b>：逐条版本若某次 UPDATE 抛 SQLException 会中断循环，剩余任务这轮不被置失败；
     * 批量版本按组原子，组内不留半成品。属于更小的一次性失败面，不改变状态机取值。
     */
    void failTasks(List<ProjectionTask> tasks, String token, RuntimeException error) {
        String lastError = abbreviate(error);
        int maxRetries = bounded(config.getElasticsearchTaskMaxRetries(), 8, 1, 100);
        Map<Integer, List<ProjectionTask>> groups = new LinkedHashMap<>();
        for (ProjectionTask task : tasks) {
            groups.computeIfAbsent(task.getRetryCount(), key -> new ArrayList<>()).add(task);
        }
        for (Map.Entry<Integer, List<ProjectionTask>> group : groups.entrySet()) {
            int claimedRetryCount = group.getKey();
            int retryCount = claimedRetryCount + 1;
            int targetStatus = retryCount >= maxRetries ? 4 : 3;
            int retryAfterSeconds = Math.min(3600, 30 * (1 << Math.min(claimedRetryCount, 7)));
            for (List<ProjectionTask> chunk : partition(group.getValue())) {
                jdbcTemplate.update(
                        failSql(chunk.size()),
                        failArgs(chunk, token, targetStatus, retryCount, retryAfterSeconds, lastError)
                );
            }
        }
    }

    private String completeSql(int taskCount) {
        return "UPDATE " + config.getElasticsearchTaskTable() + " SET " +
                "status=CASE WHEN claimed_version=event_version THEN 2 ELSE 0 END, " +
                "next_retry_time=CASE WHEN claimed_version=event_version THEN next_retry_time ELSE NOW() END, " +
                "retry_count=CASE WHEN claimed_version=event_version THEN retry_count ELSE 0 END, " +
                "lease_token=NULL, lease_until=NULL, claimed_version=NULL, last_error=NULL, update_time=NOW() " +
                "WHERE status=1 AND lease_token=? AND " + taskKeyPairs(taskCount);
    }

    private Object[] completeArgs(List<ProjectionTask> chunk, String token) {
        Object[] args = new Object[1 + chunk.size() * 2];
        args[0] = token;
        for (int i = 0; i < chunk.size(); i++) {
            args[1 + i * 2] = chunk.get(i).getId();
            args[2 + i * 2] = chunk.get(i).getTaskKey();
        }
        return args;
    }

    private String failSql(int taskCount) {
        return "UPDATE " + config.getElasticsearchTaskTable() + " SET " +
                "status=CASE WHEN claimed_version<>event_version THEN 0 ELSE ? END, " +
                "retry_count=CASE WHEN claimed_version<>event_version THEN 0 ELSE ? END, " +
                "next_retry_time=CASE WHEN claimed_version<>event_version THEN NOW() " +
                "ELSE DATE_ADD(NOW(), INTERVAL ? SECOND) END, " +
                "lease_token=NULL, lease_until=NULL, claimed_version=NULL, " +
                "last_error=CASE WHEN claimed_version<>event_version THEN NULL ELSE ? END, update_time=NOW() " +
                "WHERE status=1 AND lease_token=? AND " + taskKeyPairs(taskCount);
    }

    private Object[] failArgs(List<ProjectionTask> chunk, String token, int targetStatus,
                             int retryCount, int retryAfterSeconds, String lastError) {
        Object[] args = new Object[5 + chunk.size() * 2];
        args[0] = targetStatus;
        args[1] = retryCount;
        args[2] = retryAfterSeconds;
        args[3] = lastError;
        args[4] = token;
        for (int i = 0; i < chunk.size(); i++) {
            args[5 + i * 2] = chunk.get(i).getId();
            args[6 + i * 2] = chunk.get(i).getTaskKey();
        }
        return args;
    }

    /**
     * 生成 {@code (id, task_key) IN ((?,?),(?,?),...)} 守卫片段：把逐条版本的
     * {@code id=? AND task_key=?} 身份校验整批表达出来（不放松任何一行）。
     *
     * <p>该表有 {@code idx_es_projection_lease(lease_token, status)} 与
     * {@code uk_es_projection_task_key(task_key)}，主过滤走"本轮刚认领的租约"索引，
     * 行构造器只在该小结果集上做过滤，不会退化为全表扫描。
     */
    private String taskKeyPairs(int taskCount) {
        StringBuilder builder = new StringBuilder("(id, task_key) IN (");
        for (int i = 0; i < taskCount; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append("(?,?)");
        }
        return builder.append(')').toString();
    }

    /** 按 {@link #MAX_TASKS_PER_STATEMENT} 把任务列表切成若干可放进单条语句的分片。 */
    private List<List<ProjectionTask>> partition(List<ProjectionTask> tasks) {
        List<List<ProjectionTask>> chunks = new ArrayList<>();
        for (int start = 0; start < tasks.size(); start += MAX_TASKS_PER_STATEMENT) {
            chunks.add(tasks.subList(start, Math.min(tasks.size(), start + MAX_TASKS_PER_STATEMENT)));
        }
        return chunks;
    }

    private void cleanupCompletedTasks() {
        int days = bounded(config.getElasticsearchTaskRetentionDays(), 14, 1, 365);
        jdbcTemplate.update(
                "DELETE FROM " + config.getElasticsearchTaskTable() + " " +
                        "WHERE status=2 AND update_time<DATE_SUB(NOW(), INTERVAL ? DAY) LIMIT 1000",
                days
        );
    }

    private Long nullableLong(java.sql.ResultSet rs, String field) throws java.sql.SQLException {
        long value = rs.getLong(field);
        return rs.wasNull() ? null : value;
    }

    private Integer nullableInteger(java.sql.ResultSet rs, String field) throws java.sql.SQLException {
        int value = rs.getInt(field);
        return rs.wasNull() ? null : value;
    }

    private String isoTime(Timestamp value) {
        return value == null ? null : value.toLocalDateTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }

    private String abbreviate(RuntimeException error) {
        String value = error.getClass().getSimpleName() + ": " + String.valueOf(error.getMessage());
        return value.length() <= 500 ? value : value.substring(0, 500);
    }

    // ==================== 热更配置读取（需求 9-1：每次轮询直查 DB，未配置回退 env/config） ====================

    /** ES 投影批大小：DB 热更 > env/config 默认（200），范围 [1,500] */
    private int resolveBatchSize() {
        if (syncHotConfigService != null) {
            return syncHotConfigService.getEsProjectionBatchSize();
        }
        return bounded(config.getElasticsearchTaskBatchSize(), 200, 1, 500);
    }

    /** ES 投影轮询间隔(ms)：DB 热更 > env 默认（5000），范围 [1000,3600000] */
    private long resolvePollDelayMs() {
        return syncHotConfigService != null
                ? syncHotConfigService.getEsProjectionPollDelayMs()
                : 5000L;
    }

    private int bounded(Integer value, int fallback, int minimum, int maximum) {
        int resolved = value == null ? fallback : value;
        return Math.max(minimum, Math.min(maximum, resolved));
    }

    @Value
    public static class ProjectionTask {
        long id;
        String taskKey;
        long indexId;
        String operation;
        int retryCount;
    }
}
