package com.example.ht.imagesearch.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「搜图向量同步」查询的共用有界工具（C 端 {@code /user/vector-sync/*} 与管理端
 * {@code /admin/image-search-services/sync/products} 共用同一份 SQL 与降级语义）。
 *
 * <p><b>为什么抽出来：</b>失败明细表 {@code vector_sync_failed_item} 与游标表
 * {@code vector_sync_state} 的读取口径、表存在性探测（60s 缓存）、时间字段转换，
 * 在 C 端卖家视图与管理端商品视图里必须完全一致；两处各写一份 SQL 迟早会漂移。
 * 这里的 SQL 与异常语义<b>逐字沿用</b>原
 * {@code UserVectorSyncStatusServiceImpl} 的私有实现，只是换了存放位置，
 * C 端调用路径的入参/出参语义完全不变（见 {@code #loadFailedItemRows} 的注释）。</p>
 *
 * <p>所有查询都是<b>按商品/单表的有界查询</b>，不含任何全量聚合 SQL。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VectorSyncQuerySupport {

    /** 失败明细表（Python worker 写入，DDL 见 doc/sql/ht_db.sql，本仓库侧维护）。 */
    public static final String FAILED_ITEM_TABLE = "vector_sync_failed_item";

    /** 向量同步任务游标水位表（job 级，非商品专属）。 */
    public static final String STATE_TABLE = "vector_sync_state";

    /** 单个商品的失败明细最多返回多少条（与原实现一致）。 */
    public static final int DETAIL_FAIL_LIMIT = 50;

    /** 表存在性探测缓存时长。 */
    private static final long TABLE_PROBE_TTL_MS = 60_000L;

    public static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbcTemplate;

    private final Map<String, TablePresence> tablePresenceCache = new ConcurrentHashMap<>();

    /**
     * 运行期探测表是否存在（60s 缓存）。
     *
     * <p>语义与原 {@code UserVectorSyncStatusServiceImpl#tableExists} 完全一致：
     * 探测本身失败时按"不存在"处理并只打 warn，不抛出。</p>
     */
    public boolean tableExists(String table) {
        if (!StringUtils.hasText(table)) {
            return false;
        }
        long now = System.currentTimeMillis();
        TablePresence cached = tablePresenceCache.get(table);
        if (cached != null && now - cached.checkedAt < TABLE_PROBE_TTL_MS) {
            return cached.exists;
        }
        boolean exists = false;
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.TABLES "
                            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?",
                    Integer.class, table);
            exists = count != null && count > 0;
        } catch (DataAccessException e) {
            log.warn("探测同步状态表是否存在失败，按不存在处理: table={}", table, e);
        }
        tablePresenceCache.put(table, new TablePresence(exists, now));
        return exists;
    }

    /**
     * 单商品失败明细原始行（来源 {@code vector_sync_failed_item}，按 {@code last_fail_time}
     * 倒序最多 {@value #DETAIL_FAIL_LIMIT} 行）。
     *
     * <p>返回的列名与 C 端原实现读取的列一致：{@code index_id}、{@code doc_id}、
     * {@code job_name}、{@code error_type}、{@code error_message}、{@code retry_count}、
     * {@code first_fail_time}、{@code last_fail_time}。表不存在或读取失败时返回空列表
     * （与原实现的"失败原因列表留空"降级一致）。</p>
     */
    public List<Map<String, Object>> loadFailedItemRows(Long productId) {
        if (productId == null || !tableExists(FAILED_ITEM_TABLE)) {
            return new ArrayList<>();
        }
        try {
            return jdbcTemplate.queryForList(
                    "SELECT index_id, doc_id, job_name, error_type, error_message, retry_count, "
                            + "first_fail_time, last_fail_time "
                            + "FROM " + FAILED_ITEM_TABLE + " WHERE product_id = ? "
                            + "ORDER BY last_fail_time DESC LIMIT " + DETAIL_FAIL_LIMIT,
                    productId);
        } catch (DataAccessException e) {
            log.warn("读取失败明细失败，失败原因列表留空: productId={}", productId, e);
            return new ArrayList<>();
        }
    }

    /** 单商品失败明细行数（表不存在或读取失败时为 0）。 */
    public int countFailedItems(Long productId) {
        if (productId == null || !tableExists(FAILED_ITEM_TABLE)) {
            return 0;
        }
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM " + FAILED_ITEM_TABLE + " WHERE product_id = ?",
                    Integer.class, productId);
            return count == null ? 0 : count;
        } catch (DataAccessException e) {
            return 0;
        }
    }

    /**
     * 向量同步任务水位（{@code vector_sync_state}，job 级）。
     *
     * <p>管理端商品明细抽屉的"向量同步任务推进"表格直接展示这张表：它是<b>全局</b>
     * 游标水位，不是单个商品的数据，前端文案已注明"仅供参考"。</p>
     */
    public List<Map<String, Object>> loadVectorSyncStateRows() {
        if (!tableExists(STATE_TABLE)) {
            return new ArrayList<>();
        }
        try {
            return jdbcTemplate.queryForList(
                    "SELECT job_name, last_id, last_update_time, update_time "
                            + "FROM " + STATE_TABLE + " ORDER BY job_name ASC");
        } catch (DataAccessException e) {
            log.warn("读取向量同步任务水位失败，按空列表处理", e);
            return new ArrayList<>();
        }
    }

    /** 表存在性探测缓存条目。 */
    private static final class TablePresence {
        private final boolean exists;
        private final long checkedAt;

        private TablePresence(boolean exists, long checkedAt) {
            this.exists = exists;
            this.checkedAt = checkedAt;
        }
    }

    /** JDBC 时间字段 → {@code LocalDateTime}（纯函数，与原实现一致）。 */
    public static LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime();
        }
        if (value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        if (value instanceof java.sql.Date) {
            return ((java.sql.Date) value).toLocalDate().atStartOfDay();
        }
        return LocalDateTime.parse(String.valueOf(value), DATE_TIME_FORMATTER);
    }

    /** {@code IN} 占位符串（与原实现一致）。 */
    public static String placeholders(int size) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < size; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append('?');
        }
        return builder.toString();
    }

}
