package com.example.ht.imagesearch.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「图片大小优化」在管理端的可见性支撑（甲方需求原文：
 * 「搜图同步向量图片大小优化最低（目前每个图片同步向量大小是多少kb）」）。
 *
 * <p><b>这里解决的是什么：</b>向量化前"超限大图先等比缩略"的阈值是 Python 侧
 * {@code IMAGE_MAX_EMBED_PIXELS}（默认 4,000,000 ≈ 2000×2000，代码位置
 * {@code tu/vector-service/app/embedding.py}），而 Java 管理端要能回答
 * 「这张图同步向量时多大 / 有没有被缩略」。为此 Python worker 在**既有取图/解码
 * 流程**里把实测值写进 {@code image_search_image_fact}（见
 * {@code tu/vector-service/app/image_size.py} 与
 * {@code tu/migrations/002_image_fact_image_size.sql}），本类负责读取与展示口径。</p>
 *
 * <p><b>可选列语义（关键）：</b>这 6 列是**后加的**，迁移没执行时表里没有它们。
 * 因此所有读取都先探测列是否存在（{@value #PROBE_TTL_MS} ms 缓存，与
 * {@link VectorSyncQuerySupport#tableExists(String)} 同一套降级风格）：
 * 缺列时 {@link #selectColumns} 返回空串、{@link #metricsOf} 返回 {@code null}，
 * 接口按"未采集"如实展示，**绝不因为缺列让管理端 500**。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImageSizeMetricsSupport {

    /**
     * 落库列清单（与 tu/vector-service/app/image_size.py::IMAGE_SIZE_COLUMNS 逐字一致）。
     * 注：此处用 {@link Arrays#asList} 而非 {@code List.of}，以兼容 JDK 8 编译环境。
     */
    public static final List<String> COLUMNS = Collections.unmodifiableList(Arrays.asList(
            "image_bytes", "image_width", "image_height",
            "embed_width", "embed_height", "embed_max_pixels"));

    /** 列存在性探测缓存时长（迁移后最迟 1 分钟内被识别，无需重启 Java）。 */
    private static final long PROBE_TTL_MS = 60_000L;

    private final JdbcTemplate jdbcTemplate;

    private final Map<String, ColumnPresence> columnPresenceCache = new ConcurrentHashMap<>();

    /**
     * {@code image_search_image_fact}（含表名后缀）是否已具备图片大小采集列。
     * 探测失败按"不可用"处理并只打 warn，不抛出。
     */
    public boolean columnsAvailable(String factTable) {
        if (!StringUtils.hasText(factTable)) {
            return false;
        }
        long now = System.currentTimeMillis();
        ColumnPresence cached = columnPresenceCache.get(factTable);
        if (cached != null && now - cached.checkedAt < PROBE_TTL_MS) {
            return cached.available;
        }
        boolean available = false;
        try {
            StringBuilder where = new StringBuilder();
            List<Object> args = new ArrayList<>();
            args.add(factTable);
            for (String column : COLUMNS) {
                if (where.length() > 0) {
                    where.append(',');
                }
                where.append('?');
                args.add(column);
            }
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.COLUMNS "
                            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? "
                            + "AND COLUMN_NAME IN (" + where + ")",
                    Integer.class,
                    args.toArray());
            available = count != null && count >= COLUMNS.size();
        } catch (DataAccessException e) {
            log.warn("探测图片大小采集列失败，按未采集处理: table={}", factTable, e);
        }
        columnPresenceCache.put(factTable, new ColumnPresence(available, now));
        return available;
    }

    /**
     * SELECT 片段：{@code f.image_bytes AS image_bytes, ...}。
     * 列不存在或表名为空时返回空串，调用方可直接拼进 SQL（语义 = 不返回该列）。
     */
    public String selectColumns(String alias, String factTable) {
        if (!columnsAvailable(factTable)) {
            return "";
        }
        String prefix = StringUtils.hasText(alias) ? alias.trim() + "." : "";
        StringBuilder builder = new StringBuilder();
        for (String column : COLUMNS) {
            builder.append(", ").append(prefix).append(column).append(" AS ").append(column);
        }
        return builder.toString();
    }

    /** 是否有任意一行采集值（判定"未采集"用）。 */
    public static boolean hasAnyValue(Map<String, Object> row) {
        if (row == null) {
            return false;
        }
        for (String column : COLUMNS) {
            if (asLong(row.get(column)) != null) {
                return true;
            }
        }
        return false;
    }

    /** 从一行查询结果解析采集值；一个值都没有时返回 {@code null}（= 未采集）。 */
    public Metrics metricsOf(Map<String, Object> row) {
        if (!hasAnyValue(row)) {
            return null;
        }
        return new Metrics(
                asLong(row.get("image_bytes")),
                asInt(row.get("image_width")),
                asInt(row.get("image_height")),
                asInt(row.get("embed_width")),
                asInt(row.get("embed_height")),
                asInt(row.get("embed_max_pixels")));
    }

    /** 把采集值补进一个对外返回的记录（ES 明细行是原始 Map，字段名与前端列一一对应）。 */
    public void applyToRecord(Map<String, Object> record, Metrics metrics) {
        if (record == null || metrics == null) {
            return;
        }
        record.put("imageBytes", metrics.getSizeBytes());
        record.put("imageWidth", metrics.getWidth());
        record.put("imageHeight", metrics.getHeight());
        record.put("imagePixels", metrics.getPixels());
        record.put("embedWidth", metrics.getEmbedWidth());
        record.put("embedHeight", metrics.getEmbedHeight());
        record.put("embedMaxPixels", metrics.getMaxPixels());
        record.put("sizeOptimized", metrics.getOptimized());
        record.put("sizeOptimizedLabel", optimizeLabel(metrics));
        record.put("imageSizeLabel", sizeLabel(metrics));
    }

    /** 展示用尺寸+大小文案：{@code 4000×3000 · 230.5 KB}；无数据返回 {@code null}。 */
    public static String sizeLabel(Metrics metrics) {
        if (metrics == null) {
            return null;
        }
        String dimension = metrics.getWidth() != null && metrics.getHeight() != null
                ? metrics.getWidth() + "×" + metrics.getHeight()
                : null;
        String bytes = formatBytes(metrics.getSizeBytes());
        if (dimension == null) {
            return bytes;
        }
        return bytes == null ? dimension : dimension + " · " + bytes;
    }

    /**
     * 「是否被图片大小优化缩略」的中文标签。
     *
     * <ul>
     *   <li>{@code 已缩略（大小优化生效）}：原图像素 > 向量化像素预算，
     *       推理前被等比缩略到 {@code embedWidth×embedHeight}；</li>
     *   <li>{@code 原图直接向量化}：原图未超预算，未触发缩略；</li>
     *   <li>{@code null}：未采集（历史行 / 迁移前的行），前端显示 {@code —}。</li>
     * </ul>
     */
    public static String optimizeLabel(Metrics metrics) {
        if (metrics == null || metrics.getWidth() == null || metrics.getHeight() == null) {
            return null;
        }
        if (metrics.getEmbedWidth() != null && metrics.getEmbedHeight() != null) {
            return "已缩略（大小优化生效）";
        }
        return "原图直接向量化";
    }

    /** 字节数 → 人类可读文案（B / KB / MB，保留 1~2 位小数）。 */
    public static String formatBytes(Long bytes) {
        if (bytes == null || bytes < 0) {
            return null;
        }
        if (bytes < 1024L) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024L) {
            return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0));
    }

    private static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer asInt(Object value) {
        Long parsed = asLong(value);
        return parsed == null ? null : parsed.intValue();
    }

    /** 一行图片的"同步向量时图片大小"事实（全部为 Python worker 实测，不是估算）。 */
    public static final class Metrics {

        private final Long sizeBytes;
        private final Integer width;
        private final Integer height;
        private final Integer embedWidth;
        private final Integer embedHeight;
        private final Integer maxPixels;

        Metrics(Long sizeBytes, Integer width, Integer height,
                Integer embedWidth, Integer embedHeight, Integer maxPixels) {
            this.sizeBytes = sizeBytes;
            this.width = width;
            this.height = height;
            this.embedWidth = embedWidth;
            this.embedHeight = embedHeight;
            this.maxPixels = maxPixels;
        }

        public Long getSizeBytes() {
            return sizeBytes;
        }

        public Integer getWidth() {
            return width;
        }

        public Integer getHeight() {
            return height;
        }

        public Integer getEmbedWidth() {
            return embedWidth;
        }

        public Integer getEmbedHeight() {
            return embedHeight;
        }

        public Integer getMaxPixels() {
            return maxPixels;
        }

        /** 原图像素总数（宽高未知时为 {@code null}）。 */
        public Long getPixels() {
            if (width == null || height == null) {
                return null;
            }
            return (long) width * (long) height;
        }

        /** {@code TRUE}=已被大小优化缩略，{@code FALSE}=原图直接向量化，{@code null}=未采集。 */
        public Boolean getOptimized() {
            if (width == null || height == null) {
                return null;
            }
            return embedWidth != null && embedHeight != null;
        }
    }

    /** 列存在性缓存条目。 */
    private static final class ColumnPresence {
        private final boolean available;
        private final long checkedAt;

        private ColumnPresence(boolean available, long checkedAt) {
            this.available = available;
            this.checkedAt = checkedAt;
        }
    }

    /** {@code index_id → Metrics} 的有界批量读取（供 ES 明细页按当前页补齐图片大小）。 */
    public Map<Long, Metrics> loadByIndexIds(String factTable, Set<Long> indexIds) {
        Map<Long, Metrics> result = new java.util.LinkedHashMap<>();
        if (!StringUtils.hasText(factTable) || indexIds == null || indexIds.isEmpty()) {
            return result;
        }
        if (!columnsAvailable(factTable)) {
            return result;
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Long id : indexIds) {
            if (id != null && id > 0L) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            return result;
        }
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT index_id" + selectColumns("", factTable)
                            + " FROM " + factTable
                            + " WHERE index_id IN (" + VectorSyncQuerySupport.placeholders(ids.size()) + ")",
                    ids.toArray());
            for (Map<String, Object> row : rows) {
                Long indexId = asLong(row.get("index_id"));
                Metrics metrics = metricsOf(row);
                if (indexId != null && metrics != null) {
                    result.put(indexId, metrics);
                }
            }
        } catch (DataAccessException e) {
            log.warn("读取图片大小明细失败，相关列留空: table={}", factTable, e);
        }
        return result;
    }
}
