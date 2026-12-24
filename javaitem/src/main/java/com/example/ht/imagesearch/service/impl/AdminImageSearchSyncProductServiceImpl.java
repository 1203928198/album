package com.example.ht.imagesearch.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.example.ht.config.ImageSearchClientConfig;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.imagesearch.dto.AdminSyncProductDetail;
import com.example.ht.imagesearch.dto.AdminSyncProductFailure;
import com.example.ht.imagesearch.dto.AdminSyncProductImage;
import com.example.ht.imagesearch.dto.AdminSyncProductItem;
import com.example.ht.imagesearch.dto.AdminSyncProductJob;
import com.example.ht.imagesearch.service.AdminImageSearchSyncProductService;
import com.example.ht.imagesearch.support.ImageSizeMetricsSupport;
import com.example.ht.imagesearch.support.ProductDisplayNameSupport;
import com.example.ht.imagesearch.support.VectorSyncQuerySupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理端「搜图同步统计 · 商品维度」实现。
 *
 * <h3>数据源与口径（全部为真实数据，查不到就留空并写明，绝不编造）</h3>
 * <ul>
 *   <li><b>商品骨架 / 分页 / total</b>：MySQL {@code sys_product}（{@code deleted=0}），
 *       关键词（名称模糊或纯数字按 ID）、商品状态、创建时间窗都在这里过滤；
 *       排序固定 {@code id DESC}（≈最新创建在前，走主键，避免大账号上的 filesort）。</li>
 *   <li><b>候选图</b>：{@code sys_product_doc_index} 中该商品的索引行数
 *       （前端 tooltip："同步候选图片数（商品文档索引行数）"）。</li>
 *   <li><b>向量 / 已同步 / 失败</b>：{@code image_search_image_fact}（Python worker 写入的同库表，
 *       表名取配置 {@code image-search.association-table}，测试环境可能带表后缀）
 *       按 {@code f.index_id = pdi.id} 左连接：
 *       向量=有 fact 行的图片数；已同步={@code sync_status=1 AND doc_deleted=0}；
 *       失败={@code error_type/error_message} 非空；待处理=候选图−已同步−失败（不小于 0，
 *       候选图少于已有向量行时以向量行数为准，见 {@link #resolvePendingImages}）。</li>
 *   <li><b>计数只查当前页商品</b>（{@code WHERE pdi.product_id IN (当前页 id)}）：这是
 *       "聚合在 ES、MySQL 只做有界回填"的同一思路——C 端旧实现的全账号聚合 SQL 在百万级
 *       商品账号上 40 秒+（已废弃），而按商品 id 走 {@code idx_product} 取几十行是 O(size)。</li>
 *   <li><b>失败明细与任务水位</b>：{@code vector_sync_failed_item} / {@code vector_sync_state}，
 *       与 C 端共用 {@link VectorSyncQuerySupport} 的同一份 SQL；表不存在时返回空列表并写明。</li>
 *   <li><b>同步状态过滤</b>（{@code syncState}）：商品级状态由上面几个计数推出，
 *       无法用一条 MySQL 语句在分页前精确过滤，因此在"最近 {@value #STATE_FILTER_WINDOW}
 *       个商品"的窗口内过滤后分页（与 Python {@code /stats/products} 的
 *       {@code PRODUCT_WINDOW_STATUS_MAX} 同量级），响应里用
 *       {@code totalExact=false} + {@code note} 如实标注窗口截断。</li>
 * </ul>
 *
 * <h3>为什么不直接复用 C 端的 ES/Python 路径来实现"全部用户"</h3>
 * <p>C 端 {@code productStats} 走 Python {@code GET /stats/products}，而该接口的
 * {@code userId} 是<b>必填</b>（Python 侧 {@code userId: int = Query(...)}，
 * 缺失/≤0 直接 400），没有"全部卖家"的取值；且管理端页面的字段名与 tooltip
 * （"无 fact 行为待同步"、"{@code sync_status=1 且未删除}"、"{@code error_type/error_message} 非空"、
 * "job 级水位 {@code vector_sync_state}"）本身就是按 MySQL 事实表口径写的。
 * 因此 admin 侧走同库的有界 MySQL 查询，C 端路径一行未改。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminImageSearchSyncProductServiceImpl implements AdminImageSearchSyncProductService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    /** syncState 过滤时的商品窗口上限（与 Python 侧 PRODUCT_WINDOW_STATUS_MAX 同量级）。 */
    private static final int STATE_FILTER_WINDOW = 500;
    /** 明细抽屉一次最多返回的索引行数。 */
    private static final int DETAIL_IMAGE_LIMIT = 500;
    /** 商品图缩略条最多返回的 URL 数。 */
    private static final int PRODUCT_IMAGE_LIMIT = 30;

    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            VectorSyncQuerySupport.DATE_TIME_FORMATTER;

    private static final Map<String, String> SYNC_STATE_LABELS = new LinkedHashMap<>();

    static {
        SYNC_STATE_LABELS.put(STATE_NO_IMAGE, "无图片/无索引候选");
        SYNC_STATE_LABELS.put(STATE_PENDING, "待向量同步");
        SYNC_STATE_LABELS.put(STATE_PARTIAL, "部分完成");
        SYNC_STATE_LABELS.put(STATE_FAILED, "同步失败");
        SYNC_STATE_LABELS.put(STATE_SYNCED, "已同步");
    }

    private static final String PRODUCT_SELECT_SQL =
            "SELECT p.id, p.name, p.description, p.main_image, p.image_list, p.main_image_doc_id, p.image_doc_ids, "
                    + "p.status, p.create_user_id, p.create_time, p.update_time FROM sys_product p";

    private static final String COUNT_NOTE =
            "口径：候选图=sys_product_doc_index 索引行数；向量=已有 image_search_image_fact 行的图片数；"
                    + "已同步=fact.sync_status=1 且 doc_deleted=0；失败=fact.error_type/error_message 非空；"
                    + "待处理=候选图-已同步-失败（不小于 0；候选图少于已有向量行时以向量行数为准，"
                    + "即「还没有同步完成的图片数」，含尚未产出向量、fact 里还没有行的图片）；排序=商品ID倒序；"
                    + "图片大小=Worker 实测的 fact.image_bytes/image_width/image_height，"
                    + "「已缩略」=原图超 IMAGE_MAX_EMBED_PIXELS 被等比缩略（fact.embed_width 非空）";

    private final JdbcTemplate jdbcTemplate;
    private final SysDocService sysDocService;
    private final ImageSearchClientConfig imageSearchClientConfig;
    /** 失败明细 / 任务水位的共用有界查询（与 C 端同一个实现）。 */
    private final VectorSyncQuerySupport vectorSyncQuerySupport;
    /** 图片大小优化可见性（fact 上的图片大小采集列读取与展示口径）。 */
    private final ImageSizeMetricsSupport imageSizeMetricsSupport;

    // ------------------------------------------------------------------
    // 列表
    // ------------------------------------------------------------------

    @Override
    public Map<String, Object> pageProducts(int page, int size, String keyword, Long productId, Integer status,
                                            String syncState, String sizeOptimized, String dateType,
                                            String startDate, String endDate,
                                            Long ownerUserId) {
        int pageNumber = Math.max(1, page);
        int pageSize = size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        String state = normalizeSyncState(syncState);
        SizeFilter sizeFilter = SizeFilter.of(sizeOptimized);
        TimeWindow window = resolveWindow(dateType, startDate, endDate);
        boolean windowFiltered = state != null || sizeFilter != null;

        List<String> notes = new ArrayList<>();
        notes.add(COUNT_NOTE);
        if (state != null) {
            notes.add("同步状态过滤（" + state + "→" + stateLabel(state) + "）在最近 "
                    + STATE_FILTER_WINDOW + " 个商品的窗口内计算，totalExact=false");
        }
        if (sizeFilter != null) {
            notes.add("图片大小优化过滤（" + sizeFilter.raw + "→" + sizeFilter.label + "）同样在最近 "
                    + STATE_FILTER_WINDOW + " 个商品的窗口内计算，totalExact=false");
            if (!imageSizeMetricsSupport.columnsAvailable(factTableName())) {
                notes.add("图片大小尚未采集（" + factTableName() + " 缺 image_bytes/image_width/embed_width 等列，"
                        + "需执行 tu/migrations/002_image_fact_image_size.sql 并重新同步）："
                        + "本次过滤不会命中任何商品，计数列也为空，不代表真的没有超限大图");
            }
        }

        boolean factAvailable = factTableAvailable(notes);
        ProductFilter filter = buildProductFilter(keyword, productId, status, ownerUserId,
                window.start, window.end);

        List<AdminSyncProductItem> records = new ArrayList<>();
        long total = 0L;
        boolean totalExact = true;

        if (!windowFiltered) {
            total = countProducts(filter);
            List<ProductRow> rows = selectProducts(filter, pageSize,
                    (long) (pageNumber - 1) * pageSize);
            records = buildItems(rows, factAvailable, notes);
        } else if (!factAvailable) {
            // 计数不可用时无法按商品级状态过滤：如实返回空 + 说明，绝不按"全 0"假装筛出了结果。
            notes.add("image_search_image_fact 不可用，无法计算商品级同步状态/图片大小优化，已跳过过滤后的对账");
            totalExact = false;
        } else {
            long offset = (long) (pageNumber - 1) * pageSize;
            if (offset >= STATE_FILTER_WINDOW) {
                notes.add("已越过过滤窗口（最多 " + STATE_FILTER_WINDOW + " 个商品），当前页为空");
                totalExact = false;
            } else {
                List<ProductRow> windowRows = selectProducts(filter, STATE_FILTER_WINDOW, 0L);
                List<AdminSyncProductItem> matched = new ArrayList<>();
                for (AdminSyncProductItem item : buildItems(windowRows, true, notes)) {
                    if (state != null && !state.equals(item.getSyncState())) {
                        continue;
                    }
                    if (sizeFilter != null && !sizeFilter.matches(item)) {
                        continue;
                    }
                    matched.add(item);
                }
                total = matched.size();
                totalExact = windowRows.size() < STATE_FILTER_WINDOW;
                int from = (int) Math.min(offset, matched.size());
                int to = (int) Math.min(offset + pageSize, matched.size());
                records = new ArrayList<>(matched.subList(from, to));
                if (!totalExact) {
                    notes.add("窗口内命中 " + total + " 条（窗口上限 " + STATE_FILTER_WINDOW
                            + "，真实命中数可能更大）");
                }
            }
        }

        String statsSource = "mysql_bounded(sys_product+sys_product_doc_index+"
                + factTableName() + ")"
                + (factAvailable ? "" : "[fact_unavailable]");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("records", records);
        payload.put("total", total);
        payload.put("page", pageNumber);
        payload.put("size", pageSize);
        payload.put("totalExact", totalExact);
        payload.put("statsSource", statsSource);
        payload.put("timeRange", timeRangePayload(window));
        payload.put("note", String.join("；", notes));
        return payload;
    }

    // ------------------------------------------------------------------
    // 明细
    // ------------------------------------------------------------------

    @Override
    public AdminSyncProductDetail productDetail(Long productId) {
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("商品ID非法");
        }
        List<String> notes = new ArrayList<>();
        notes.add(COUNT_NOTE);

        ProductRow product = loadProduct(productId);
        if (product == null) {
            return null;
        }
        boolean factAvailable = factTableAvailable(notes);

        Map<Long, SyncCounts> counts = loadCounts(Collections.singletonList(productId), factAvailable, notes);
        SyncCounts count = counts.get(productId);
        if (count == null) {
            // 该商品在 sys_product_doc_index 里没有任何索引行（无候选图）——是真实结果。
            count = new SyncCounts();
            count.productId = productId;
            count.candidateImages = 0;
            if (factAvailable) {
                count.vectorImages = 0;
                count.syncedImages = 0;
                count.failedImages = 0;
                count.pendingImages = 0;
            }
            notes.add("该商品在 sys_product_doc_index 中没有索引行：没有候选图，未参与向量同步");
        }

        List<AdminSyncProductImage> images = loadImages(productId, factAvailable, notes);
        List<AdminSyncProductFailure> failures = loadFailures(productId);
        List<AdminSyncProductJob> jobs = loadJobs();
        if (!vectorSyncQuerySupport.tableExists(VectorSyncQuerySupport.FAILED_ITEM_TABLE)) {
            notes.add("vector_sync_failed_item 表不存在：最近失败记录为空（这是「查不到」，不代表没有失败）");
        }
        if (!vectorSyncQuerySupport.tableExists(VectorSyncQuerySupport.STATE_TABLE)) {
            notes.add("vector_sync_state 表不存在：任务水位为空");
        }

        AdminSyncProductDetail detail = new AdminSyncProductDetail();
        detail.setProductId(product.productId);
        detail.setProductName(product.productName);
        detail.setProductNameSource(product.productNameSource);
        detail.setProductStatus(product.status);
        detail.setProductStatusLabel(productStatusLabel(product.status));
        detail.setOwnerUserId(product.ownerUserId);
        detail.setMainImage(pickStoredCover(product));
        detail.setCandidateImages(count.candidateImages);
        detail.setVectorImages(count.vectorImages);
        detail.setSyncedImages(count.syncedImages);
        detail.setFailedImages(count.failedImages);
        detail.setPendingImages(count.pendingImages);
        // 图片大小优化可见性（甲方需求）：事实来自 Python worker 实测的 fact 列，
        // 未采集（迁移未执行/历史行）时为 null，前端按"—"展示。
        detail.setOptimizedImages(count.optimizedImages);
        detail.setOriginalSizeImages(count.originalSizeImages);
        detail.setSizeMeasuredImages(count.sizeMeasuredImages);
        String state = resolveSyncState(count.candidateImages, count.vectorImages,
                count.syncedImages, count.failedImages);
        detail.setSyncState(state);
        detail.setSyncStateLabel(state == null ? "统计不可用" : stateLabel(state));
        detail.setLastSyncTime(count.lastSyncTime);
        detail.setLastActivityTime(latest(count.lastSyncTime, count.lastAttemptTime,
                count.indexUpdateTime, product.updateTime));
        detail.setProductCreateTime(product.createTime);
        detail.setProductUpdateTime(product.updateTime);
        detail.setProductImageList(loadProductImages(product));
        detail.setImages(images);
        detail.setImageTotal(count.candidateImages);
        detail.setImagesTruncated(images.size() < (count.candidateImages == null ? 0 : count.candidateImages));
        detail.setRecentFailures(failures);
        detail.setVectorSyncJobs(jobs);
        detail.setStatsSource("mysql_bounded(sys_product+sys_product_doc_index+" + factTableName() + ")");

        if (detail.getVectorImages() != null && detail.getVectorImages() == 0
                && count.candidateImages != null && count.candidateImages > 0) {
            notes.add("有候选图但没有任何 image_search_image_fact 结果行：这些图片尚未产出向量（待同步）");
        }
        if (detail.getFailedImages() != null && detail.getFailedImages() > 0) {
            notes.add("有 " + detail.getFailedImages() + " 张图片的 error_type/error_message 非空（失败）");
        }
        if (Boolean.TRUE.equals(detail.getImagesTruncated())) {
            notes.add("图片明细仅显示前 " + DETAIL_IMAGE_LIMIT + " 行（共 " + count.candidateImages + " 行）");
        }
        detail.setCandidateNote(String.join("；", notes));
        detail.setNote(detail.getCandidateNote());
        return detail;
    }

    // ------------------------------------------------------------------
    // 商品骨架（sys_product，有界）
    // ------------------------------------------------------------------

    private long countProducts(ProductFilter filter) {
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM sys_product p" + filter.where,
                    Long.class, filter.args.toArray());
            return count == null ? 0L : count;
        } catch (DataAccessException e) {
            throw new IllegalStateException("统计商品数失败: " + e.getMessage(), e);
        }
    }

    private List<ProductRow> selectProducts(ProductFilter filter, int limit, long offset) {
        String sql = PRODUCT_SELECT_SQL + filter.where
                + " ORDER BY p.id DESC LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0L, offset);
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, filter.args.toArray());
            List<ProductRow> products = new ArrayList<>(rows.size());
            for (Map<String, Object> row : rows) {
                products.add(new ProductRow(row));
            }
            return products;
        } catch (DataAccessException e) {
            throw new IllegalStateException("读取商品列表失败: " + e.getMessage(), e);
        }
    }

    private ProductRow loadProduct(Long productId) {
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    PRODUCT_SELECT_SQL + " WHERE p.id = ? AND p.deleted = 0", productId);
            return rows.isEmpty() ? null : new ProductRow(rows.get(0));
        } catch (DataAccessException e) {
            throw new IllegalStateException("读取商品信息失败: " + e.getMessage(), e);
        }
    }

    private ProductFilter buildProductFilter(String keyword, Long productId, Integer status, Long ownerUserId,
                                             LocalDateTime start, LocalDateTime end) {
        StringBuilder where = new StringBuilder(" WHERE p.deleted = 0");
        List<Object> args = new ArrayList<>();
        if (ownerUserId != null && ownerUserId > 0L) {
            where.append(" AND p.create_user_id = ?");
            args.add(ownerUserId);
        }
        if (productId != null && productId > 0L) {
            where.append(" AND p.id = ?");
            args.add(productId);
        }
        if (StringUtils.hasText(keyword)) {
            String text = keyword.trim();
            if (text.matches("\\d{1,19}")) {
                // 纯数字关键词按商品ID精确匹配（前端占位符："商品名模糊 / 纯数字按商品ID"）。
                where.append(" AND p.id = ?");
                args.add(toLong(text));
            } else {
                // 商品名的真实来源是 description：导入链路（MoveService:237-238）把
                // sys_product.name 显式置为空串、把源平台商品标题写进 description，
                // 自动同步/一键转发复制过来的商品同样 name 为空。
                // 只搜 p.name 会让「按商品关键字搜新上架商品」恒为 0 条
                // （甲方输入 sjsnns 得到 Total 0 的直接原因），因此一并搜描述/货号/条码。
                where.append(" AND (p.name LIKE ? OR p.description LIKE ?"
                        + " OR p.product_code LIKE ? OR p.barcode LIKE ?)");
                String like = "%" + escapeLike(text) + "%";
                args.add(like);
                args.add(like);
                args.add(like);
                args.add(like);
            }
        }
        if (status != null) {
            where.append(" AND p.status = ?");
            args.add(status);
        }
        if (start != null) {
            where.append(" AND p.create_time >= ?");
            args.add(start.format(DATE_TIME_FORMATTER));
        }
        if (end != null) {
            where.append(" AND p.create_time <= ?");
            args.add(end.format(DATE_TIME_FORMATTER));
        }
        return new ProductFilter(where.toString(), args);
    }

    // ------------------------------------------------------------------
    // 计数（sys_product_doc_index + fact，按当前页商品 id 有界）
    // ------------------------------------------------------------------

    private Map<Long, SyncCounts> loadCounts(Collection<Long> productIds, boolean factAvailable,
                                             List<String> notes) {
        Map<Long, SyncCounts> result = new LinkedHashMap<>();
        if (productIds == null || productIds.isEmpty()) {
            return result;
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (Long id : productIds) {
            if (id != null) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            return result;
        }
        String placeholders = VectorSyncQuerySupport.placeholders(ids.size());
        String factTable = factTableName();
        // 图片大小采集列（可选列，见 ImageSizeMetricsSupport）：不可用时整段为 ""，
        // SQL 与改动前逐字一致，保证"没跑迁移"的环境行为不变。
        String sizeColumns = imageSizeMetricsSupport.selectColumns("f", factTable);
        String sizeAggregates = sizeColumns.isEmpty()
                ? ""
                : ", SUM(CASE WHEN f.image_bytes IS NOT NULL OR f.image_width IS NOT NULL THEN 1 ELSE 0 END) "
                        + "AS size_measured_images, "
                        + "SUM(CASE WHEN f.embed_width IS NOT NULL AND f.embed_height IS NOT NULL THEN 1 ELSE 0 END) "
                        + "AS optimized_images, "
                        + "SUM(CASE WHEN f.image_width IS NOT NULL AND f.image_height IS NOT NULL "
                        + "AND f.embed_width IS NULL THEN 1 ELSE 0 END) AS original_size_images";
        String sql;
        if (factAvailable) {
            sql = "SELECT pdi.product_id AS product_id, COUNT(*) AS candidate_images, "
                    + "SUM(CASE WHEN f.index_id IS NOT NULL THEN 1 ELSE 0 END) AS vector_images, "
                    + "SUM(CASE WHEN f.sync_status = 1 AND f.doc_deleted = 0 THEN 1 ELSE 0 END) AS synced_images, "
                    + "SUM(CASE WHEN (f.error_type IS NOT NULL AND f.error_type <> '') "
                    + "OR (f.error_message IS NOT NULL AND f.error_message <> '') THEN 1 ELSE 0 END) AS failed_images, "
                    + "MAX(f.sync_time) AS last_sync_time, MAX(f.last_attempt_time) AS last_attempt_time, "
                    + "MAX(pdi.update_time) AS index_update_time "
                    + sizeAggregates + " "
                    + "FROM sys_product_doc_index pdi "
                    + "LEFT JOIN " + factTable + " f ON f.index_id = pdi.id "
                    + "WHERE pdi.product_id IN (" + placeholders + ") "
                    + "GROUP BY pdi.product_id";
        } else {
            sql = "SELECT pdi.product_id AS product_id, COUNT(*) AS candidate_images, "
                    + "MAX(pdi.update_time) AS index_update_time "
                    + "FROM sys_product_doc_index pdi "
                    + "WHERE pdi.product_id IN (" + placeholders + ") "
                    + "GROUP BY pdi.product_id";
        }
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, ids.toArray());
            for (Map<String, Object> row : rows) {
                SyncCounts counts = new SyncCounts();
                counts.productId = toLong(row.get("product_id"));
                counts.candidateImages = intValue(row.get("candidate_images"));
                counts.indexUpdateTime = VectorSyncQuerySupport.toLocalDateTime(row.get("index_update_time"));
                if (factAvailable) {
                    counts.vectorImages = intValue(row.get("vector_images"));
                    counts.syncedImages = intValue(row.get("synced_images"));
                    counts.failedImages = intValue(row.get("failed_images"));
                    counts.pendingImages = resolvePendingImages(
                            counts.candidateImages, counts.vectorImages,
                            counts.syncedImages, counts.failedImages);
                    counts.lastSyncTime = VectorSyncQuerySupport.toLocalDateTime(row.get("last_sync_time"));
                    counts.lastAttemptTime = VectorSyncQuerySupport.toLocalDateTime(row.get("last_attempt_time"));
                    if (!sizeColumns.isEmpty()) {
                        counts.sizeMeasuredImages = intValue(row.get("size_measured_images"));
                        counts.optimizedImages = intValue(row.get("optimized_images"));
                        counts.originalSizeImages = intValue(row.get("original_size_images"));
                    }
                }
                if (counts.productId != null) {
                    result.put(counts.productId, counts);
                }
            }
        } catch (DataAccessException e) {
            throw new IllegalStateException("读取商品图片索引统计失败: " + e.getMessage(), e);
        }
        return result;
    }

    private boolean factTableAvailable(List<String> notes) {
        String table = factTableName();
        if (!StringUtils.hasText(table)) {
            notes.add("未配置 image-search.association-table：向量/已同步/失败计数无法计算，相关列为空");
            return false;
        }
        boolean exists = vectorSyncQuerySupport.tableExists(table);
        if (!exists) {
            notes.add("image_search_image_fact（关联表名" + table + "）不存在或探测失败："
                    + "向量/已同步/失败计数无法计算，相关列为空（候选图仍为真实索引行数）");
        }
        return exists;
    }

    /**
     * 关联（向量结果）表的实际表名：{@code image-search.association-table} + {@code table-suffix}。
     *
     * <p>worker 侧按 {@code IMAGE_SEARCH_TABLE_SUFFIX} 给 {@code image_search_*} 表加后缀，
     * Java 侧原先只给同步任务表加了后缀、关联表名保持硬编码无后缀，于是本页读的是
     * 一张已停更的表（实测 {@code image_search_image_fact} 最后一行 2026-08-24 22:28，
     * worker 实际写 {@code image_search_image_fact_test}），导致"已同步商品数"是旧数、
     * 新上架商品永远显示未同步。与 {@code syncTaskTableName()} 统一口径。</p>
     */
    private String factTableName() {
        String table = imageSearchClientConfig.associationTableName();
        return table == null ? "" : table.trim();
    }

    // ------------------------------------------------------------------
    // 装配（列表行 / 明细行）
    // ------------------------------------------------------------------

    private List<AdminSyncProductItem> buildItems(List<ProductRow> rows, boolean factAvailable,
                                                  List<String> notes) {
        List<AdminSyncProductItem> items = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return items;
        }
        Map<Long, SyncCounts> counts = loadCounts(productIdsOf(rows), factAvailable, notes);
        Map<Long, String> covers = resolveCovers(rows);
        for (ProductRow row : rows) {
            SyncCounts count = counts.get(row.productId);
            AdminSyncProductItem item = new AdminSyncProductItem();
            item.setProductId(row.productId);
            item.setProductName(row.productName);
            item.setMainImage(covers.get(row.productId));
            item.setProductStatus(row.status);
            item.setProductStatusLabel(productStatusLabel(row.status));
            item.setOwnerUserId(row.ownerUserId);
            item.setCandidateImages(count == null ? 0 : count.candidateImages);
            item.setVectorImages(count == null ? null : count.vectorImages);
            item.setSyncedImages(count == null ? null : count.syncedImages);
            item.setFailedImages(count == null ? null : count.failedImages);
            item.setPendingImages(count == null ? null : count.pendingImages);
            String state = count == null
                    ? (factAvailable ? STATE_NO_IMAGE
                            : resolveSyncState(0, null, null, null))
                    : resolveSyncState(count.candidateImages, count.vectorImages,
                            count.syncedImages, count.failedImages);
            item.setSyncState(state);
            item.setSyncStateLabel(state == null ? "统计不可用" : stateLabel(state));
            item.setLastSyncTime(count == null ? null : count.lastSyncTime);
            item.setLastActivityTime(count == null
                    ? row.updateTime
                    : latest(count.lastSyncTime, count.lastAttemptTime, count.indexUpdateTime, row.updateTime));
            if (count != null) {
                item.setSizeMeasuredImages(count.sizeMeasuredImages);
                item.setOptimizedImages(count.optimizedImages);
                item.setOriginalSizeImages(count.originalSizeImages);
            }
            items.add(item);
        }
        return items;
    }

    /** 列表主图：main_image → image_list 首项 → main_image_doc_id 解析（与 C 端封面口径一致）。 */
    private Map<Long, String> resolveCovers(List<ProductRow> rows) {
        Map<Long, String> covers = new LinkedHashMap<>();
        Set<Long> pendingDocIds = new LinkedHashSet<>();
        for (ProductRow row : rows) {
            String cover = pickStoredCover(row);
            if (cover == null && row.mainImageDocId != null) {
                pendingDocIds.add(row.mainImageDocId);
            }
            covers.put(row.productId, cover);
        }
        if (pendingDocIds.isEmpty()) {
            return covers;
        }
        Map<Long, String> urlMap;
        try {
            urlMap = sysDocService.resolveAccessUrlByIds(new ArrayList<>(pendingDocIds));
        } catch (RuntimeException e) {
            log.warn("主图 docId 解析失败，主图留空: {}", pendingDocIds, e);
            urlMap = Collections.emptyMap();
        }
        for (ProductRow row : rows) {
            if (covers.get(row.productId) != null) {
                continue;
            }
            if (row.mainImageDocId != null) {
                covers.put(row.productId, urlMap.get(row.mainImageDocId));
            }
        }
        return covers;
    }

    private String pickStoredCover(ProductRow row) {
        if (StringUtils.hasText(row.mainImage)) {
            return row.mainImage.trim();
        }
        for (String image : jsonStringArray(row.imageList)) {
            if (StringUtils.hasText(image)) {
                return image.trim();
            }
        }
        return null;
    }

    private List<String> loadProductImages(ProductRow row) {
        List<String> urls = new ArrayList<>();
        if (StringUtils.hasText(row.mainImage)) {
            urls.add(row.mainImage.trim());
        }
        for (String image : jsonStringArray(row.imageList)) {
            if (StringUtils.hasText(image)) {
                String value = image.trim();
                if (!urls.contains(value)) {
                    urls.add(value);
                }
            }
        }
        if (urls.isEmpty() && StringUtils.hasText(row.imageDocIds)) {
            List<Long> docIds = jsonLongArray(row.imageDocIds);
            if (row.mainImageDocId != null) {
                docIds.add(0, row.mainImageDocId);
            }
            if (!docIds.isEmpty()) {
                try {
                    Map<Long, String> urlMap = sysDocService.resolveAccessUrlByIds(docIds);
                    for (Long docId : docIds) {
                        String url = urlMap.get(docId);
                        if (StringUtils.hasText(url) && !urls.contains(url)) {
                            urls.add(url);
                        }
                    }
                } catch (RuntimeException e) {
                    log.warn("商品图 docId 解析失败，商品图列表留空: productId={}", row.productId, e);
                }
            }
        }
        return urls.size() > PRODUCT_IMAGE_LIMIT ? new ArrayList<>(urls.subList(0, PRODUCT_IMAGE_LIMIT)) : urls;
    }

    private List<AdminSyncProductImage> loadImages(Long productId, boolean factAvailable, List<String> notes) {
        String factTable = factTableName();
        String sql;
        // 图片大小采集列（可选列）：列不存在时整段为 ""，SQL 与改动前一致。
        String sizeColumns = imageSizeMetricsSupport.selectColumns("f", factTable);
        if (!sizeColumns.isEmpty() && !factAvailable) {
            // fact 表不可用时连列都读不到，保持"无 fact 行"的既有降级。
            sizeColumns = "";
        }
        // 排序口径与 ES 侧 tu /stats/images（image_search_image_items，sort = index_id desc）对齐：
        // sort_num 相同的行按 pdi.id 倒序，使新索引行排在前（原先 ASC 会把今天的新行排到 6 月旧行之后）。
        if (factAvailable) {
            sql = "SELECT pdi.id AS index_id, pdi.doc_id AS doc_id, pdi.role AS role, "
                    + "pdi.sort_num AS sort_num, pdi.update_time AS index_update_time, "
                    + "f.embedding_id AS embedding_id, f.embedding_status AS embedding_status, "
                    + "f.sync_status AS sync_status, f.qdrant_point_id AS qdrant_point_id, "
                    + "f.sync_time AS sync_time, f.last_attempt_time AS last_attempt_time, "
                    + "f.error_type AS error_type, f.error_message AS error_message, "
                    + "f.doc_deleted AS doc_deleted"
                    + sizeColumns + " "
                    + "FROM sys_product_doc_index pdi "
                    + "LEFT JOIN " + factTable + " f ON f.index_id = pdi.id "
                    + "WHERE pdi.product_id = ? "
                    + "ORDER BY pdi.sort_num ASC, pdi.id DESC LIMIT " + DETAIL_IMAGE_LIMIT;
        } else {
            sql = "SELECT pdi.id AS index_id, pdi.doc_id AS doc_id, pdi.role AS role, "
                    + "pdi.sort_num AS sort_num, pdi.update_time AS index_update_time "
                    + "FROM sys_product_doc_index pdi "
                    + "WHERE pdi.product_id = ? "
                    + "ORDER BY pdi.sort_num ASC, pdi.id DESC LIMIT " + DETAIL_IMAGE_LIMIT;
        }
        List<AdminSyncProductImage> images = new ArrayList<>();
        List<Map<String, Object>> rows;
        try {
            rows = jdbcTemplate.queryForList(sql, productId);
        } catch (DataAccessException e) {
            throw new IllegalStateException("读取商品图片索引明细失败: " + e.getMessage(), e);
        }
        Set<Long> docIds = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Long docId = toLong(row.get("doc_id"));
            if (docId != null) {
                docIds.add(docId);
            }
        }
        Map<Long, String> urlMap = Collections.emptyMap();
        if (!docIds.isEmpty()) {
            try {
                urlMap = sysDocService.resolveAccessUrlByIds(new ArrayList<>(docIds));
            } catch (RuntimeException e) {
                log.warn("图片访问地址解析失败，accessUrl 留空: productId={}", productId, e);
                notes.add("图片访问地址解析失败（sys_doc 读取异常）：访问地址列为空");
            }
        }
        for (Map<String, Object> row : rows) {
            Long docId = toLong(row.get("doc_id"));
            AdminSyncProductImage image = new AdminSyncProductImage();
            image.setIndexId(toLong(row.get("index_id")));
            image.setDocId(docId);
            Integer role = intValue(row.get("role"));
            image.setRole(role);
            image.setRoleLabel(roleLabel(role));
            image.setSortNum(intValue(row.get("sort_num")));
            if (factAvailable) {
                image.setEmbeddingId(toLong(row.get("embedding_id")));
                image.setEmbeddingStatus(intValue(row.get("embedding_status")));
                image.setSyncStatus(intValue(row.get("sync_status")));
                image.setQdrantPointId(asText(row.get("qdrant_point_id")));
                image.setSyncTime(VectorSyncQuerySupport.toLocalDateTime(row.get("sync_time")));
                image.setLastAttemptTime(VectorSyncQuerySupport.toLocalDateTime(row.get("last_attempt_time")));
                image.setErrorType(asText(row.get("error_type")));
                image.setErrorMessage(asText(row.get("error_message")));
                image.setFactDocDeleted(intValue(row.get("doc_deleted")));
                // 图片大小优化可见性：实测值来自 Python worker（迁移后新同步的行才有）。
                ImageSizeMetricsSupport.Metrics metrics = imageSizeMetricsSupport.metricsOf(row);
                if (metrics != null) {
                    image.setImageBytes(metrics.getSizeBytes());
                    image.setImageWidth(metrics.getWidth());
                    image.setImageHeight(metrics.getHeight());
                    image.setImagePixels(metrics.getPixels());
                    image.setEmbedWidth(metrics.getEmbedWidth());
                    image.setEmbedHeight(metrics.getEmbedHeight());
                    image.setEmbedMaxPixels(metrics.getMaxPixels());
                    image.setSizeOptimized(metrics.getOptimized());
                    image.setSizeOptimizedLabel(ImageSizeMetricsSupport.optimizeLabel(metrics));
                    image.setImageSizeLabel(ImageSizeMetricsSupport.sizeLabel(metrics));
                }
            }
            // 访问地址按 docId 走 sys_doc 现有解析规则（文档已删除/失效时为空，前端显示"无（文档删除/失效）"）。
            image.setAccessUrl(docId == null ? null : urlMap.get(docId));
            images.add(image);
        }
        return images;
    }

    private List<AdminSyncProductFailure> loadFailures(Long productId) {
        List<AdminSyncProductFailure> failures = new ArrayList<>();
        for (Map<String, Object> row : vectorSyncQuerySupport.loadFailedItemRows(productId)) {
            AdminSyncProductFailure failure = new AdminSyncProductFailure();
            failure.setIndexId(toLong(row.get("index_id")));
            failure.setDocId(toLong(row.get("doc_id")));
            failure.setJobName(asText(row.get("job_name")));
            failure.setErrorType(asText(row.get("error_type")));
            failure.setErrorMessage(asText(row.get("error_message")));
            failure.setRetryCount(intValue(row.get("retry_count")));
            failure.setFirstFailTime(VectorSyncQuerySupport.toLocalDateTime(row.get("first_fail_time")));
            failure.setLastFailTime(VectorSyncQuerySupport.toLocalDateTime(row.get("last_fail_time")));
            failures.add(failure);
        }
        return failures;
    }

    private List<AdminSyncProductJob> loadJobs() {
        List<AdminSyncProductJob> jobs = new ArrayList<>();
        for (Map<String, Object> row : vectorSyncQuerySupport.loadVectorSyncStateRows()) {
            AdminSyncProductJob job = new AdminSyncProductJob();
            job.setJobName(asText(row.get("job_name")));
            job.setLastId(toLong(row.get("last_id")));
            job.setLastUpdateTime(VectorSyncQuerySupport.toLocalDateTime(row.get("last_update_time")));
            job.setUpdateTime(VectorSyncQuerySupport.toLocalDateTime(row.get("update_time")));
            jobs.add(job);
        }
        return jobs;
    }

    // ------------------------------------------------------------------
    // 状态机 / 时间窗 / 工具
    // ------------------------------------------------------------------

    /**
     * 商品级同步状态（管理端页面 syncStateOptions 的取值）：
     *
     * <pre>
     * 候选图 = 0                      → no_image  无图片/无索引候选
     * 有失败且无一张成功               → failed    同步失败
     * 成功数 = 候选图 且 无失败        → synced    已同步
     * 有失败或有成功但未全部完成        → partial   部分完成
     * 其余（有候选图、尚无任何结果）    → pending   待向量同步
     * </pre>
     *
     * <p>计数不可用（fact 表缺失）时入参非空判定为 null，返回 null（前端显示"统计不可用"），
     * 不用 0 冒充状态。</p>
     */
    private String resolveSyncState(Integer candidate, Integer vector, Integer synced, Integer failed) {
        if (candidate == null || vector == null || synced == null || failed == null) {
            return null;
        }
        if (candidate <= 0) {
            return STATE_NO_IMAGE;
        }
        if (failed > 0 && synced <= 0) {
            return STATE_FAILED;
        }
        if (synced > 0 && synced.equals(candidate) && failed == 0) {
            return STATE_SYNCED;
        }
        if (failed > 0 || synced > 0) {
            return STATE_PARTIAL;
        }
        return STATE_PENDING;
    }

    /**
     * 「待处理」图片数 = <b>还没有同步完成的图片张数</b>。
     *
     * <pre>
     * pending = max(0, max(候选图, 向量行数) − 已同步 − 失败)
     * </pre>
     *
     * <p><b>为什么不用「向量 − 已同步 − 失败」（2026-09-30 甲方反馈修复）</b>：
     * 旧口径把"尚未产出向量、{@code image_search_image_fact} 里还没有行"的图片排除在外 ——
     * 而那正是队列里绝大多数（全库 {@code sync_status=0} 有 54 万+ 行）。于是
     * "有 16 张候选图、状态=待向量同步"的商品，待处理却显示 0，甲方看到的就是
     * 「待处理没统计」。现在只要候选图比"已同步+失败"多，差额就算待处理。</p>
     *
     * <p>取 {@code max(候选图, 向量行数)}：候选图少于向量行数时（历史遗留/重复 fact 行）
     * 以向量行数为基数，避免把已经产出向量的图片漏掉；计数不可用时按 0 处理。
     * 与 {@link #resolveSyncState} 的口径一致 —— 该状态机本来就把"有候选图但没有任何
     * fact 行"判为 {@code pending 待向量同步}，只是旧的计数没跟上这个判定。</p>
     */
    static int resolvePendingImages(Integer candidate, Integer vector, Integer synced, Integer failed) {
        int candidates = candidate == null ? 0 : candidate;
        int vectors = vector == null ? 0 : vector;
        int completed = (synced == null ? 0 : synced) + (failed == null ? 0 : failed);
        return Math.max(0, Math.max(candidates, vectors) - completed);
    }

    private String normalizeSyncState(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String value = raw.trim().toLowerCase();
        if (!SYNC_STATE_LABELS.containsKey(value)) {
            throw new IllegalArgumentException("不支持的同步状态: " + raw
                    + "，可选: no_image/pending/partial/failed/synced");
        }
        return value;
    }

    private String stateLabel(String state) {
        String label = SYNC_STATE_LABELS.get(state);
        return label == null ? state : label;
    }

    private String productStatusLabel(Integer status) {
        if (status == null) {
            return null;
        }
        if (status == 0) {
            return "草稿";
        }
        if (status == 1) {
            return "已发布";
        }
        if (status == 2) {
            return "已下架";
        }
        return "未知(" + status + ")";
    }

    private String roleLabel(Integer role) {
        if (role == null) {
            return null;
        }
        if (role == 1) {
            return "主图";
        }
        if (role == 2) {
            return "轮播图";
        }
        if (role == 3) {
            return "详情图";
        }
        return "其他(" + role + ")";
    }

    private TimeWindow resolveWindow(String dateType, String startDate, String endDate) {
        String type = StringUtils.hasText(dateType) ? dateType.trim().toLowerCase() : "total";
        LocalDate today = LocalDate.now();
        switch (type) {
            case "total":
                return window(null, null, "全部");
            case "today":
                return window(today, today, "今日");
            case "yesterday":
                return window(today.minusDays(1), today.minusDays(1), "昨日");
            case "recent7":
                return window(today.minusDays(6), today, "近7日");
            case "recent30":
                return window(today.minusDays(29), today, "近30日");
            case "custom":
                if (!StringUtils.hasText(startDate) || !StringUtils.hasText(endDate)) {
                    throw new IllegalArgumentException(
                            "dateType=custom 时必须同时传 startDate 与 endDate（yyyy-MM-dd，含当天）");
                }
                LocalDate from = parseDay(startDate, "startDate");
                LocalDate to = parseDay(endDate, "endDate");
                if (from.isAfter(to)) {
                    throw new IllegalArgumentException("startDate 不能晚于 endDate");
                }
                return window(from, to, "自定义");
            default:
                throw new IllegalArgumentException("不支持的 dateType: " + dateType
                        + "，可选: total/today/yesterday/recent7/recent30/custom");
        }
    }

    private TimeWindow window(LocalDate from, LocalDate to, String label) {
        TimeWindow window = new TimeWindow();
        window.label = label;
        // 时间窗按 sys_product.create_time 口径；结束日含当天（23:59:59）。
        window.start = from == null ? null : from.atStartOfDay();
        window.end = to == null ? null : to.atTime(23, 59, 59);
        return window;
    }

    private LocalDate parseDay(String value, String field) {
        try {
            return LocalDate.parse(value.trim(), DAY_FORMATTER);
        } catch (Exception e) {
            throw new IllegalArgumentException(field + " 格式不正确(应为 yyyy-MM-dd): " + value);
        }
    }

    private Map<String, String> timeRangePayload(TimeWindow window) {
        Map<String, String> timeRange = new LinkedHashMap<>();
        timeRange.put("start", window.start == null ? null : window.start.format(DATE_TIME_FORMATTER));
        timeRange.put("end", window.end == null ? null : window.end.format(DATE_TIME_FORMATTER));
        return timeRange;
    }

    private List<Long> productIdsOf(List<ProductRow> rows) {
        List<Long> ids = new ArrayList<>(rows.size());
        for (ProductRow row : rows) {
            if (row.productId != null) {
                ids.add(row.productId);
            }
        }
        return ids;
    }

    private static LocalDateTime latest(LocalDateTime... values) {
        LocalDateTime result = null;
        for (LocalDateTime value : values) {
            if (value != null && (result == null || value.isAfter(result))) {
                result = value;
            }
        }
        return result;
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private List<String> jsonStringArray(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            JSONArray array = JSONUtil.parseArray(json);
            List<String> values = new ArrayList<>(array.size());
            for (int i = 0; i < array.size(); i++) {
                values.add(String.valueOf(array.get(i)));
            }
            return values;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private List<Long> jsonLongArray(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            JSONArray array = JSONUtil.parseArray(json);
            List<Long> values = new ArrayList<>(array.size());
            for (int i = 0; i < array.size(); i++) {
                Long value = toLong(array.get(i));
                if (value != null) {
                    values.add(value);
                }
            }
            return values;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private Long toLong(Object value) {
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

    private Integer intValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return Integer.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String asText(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    // ------------------------------------------------------------------
    // 内部结构
    // ------------------------------------------------------------------

    /** 商品列表过滤条件（SQL + 参数）。 */
    private static final class ProductFilter {
        private final String where;
        private final List<Object> args;

        private ProductFilter(String where, List<Object> args) {
            this.where = where;
            this.args = args;
        }
    }

    /** 商品时间窗（按 sys_product.create_time，结束日含当天）。 */
    private static final class TimeWindow {
        private LocalDateTime start;
        private LocalDateTime end;
        private String label;
    }

    /**
     * 「图片大小优化」过滤条件（商品级派生条件，与 {@code syncState} 同属窗口内过滤）。
     *
     * <ul>
     *   <li>{@code optimized}：该商品至少有一张图被大小优化缩略（原来的图超像素预算）；</li>
     *   <li>{@code original}：该商品至少有一张图是原图直接向量化（未触发缩略）。</li>
     * </ul>
     *
     * <p>未采集图片大小的商品（迁移未执行 / 只有历史行）在两个条件下都不命中，
     * 避免用 0 冒充"没被优化过"。
     */
    private static final class SizeFilter {
        private final String raw;
        private final String label;
        private final boolean optimized;

        private SizeFilter(String raw, String label, boolean optimized) {
            this.raw = raw;
            this.label = label;
            this.optimized = optimized;
        }

        static SizeFilter of(String value) {
            if (!StringUtils.hasText(value)) {
                return null;
            }
            String normalized = value.trim().toLowerCase();
            if ("optimized".equals(normalized) || "true".equals(normalized) || "1".equals(normalized)) {
                return new SizeFilter(normalized, "已被大小优化缩略", true);
            }
            if ("original".equals(normalized) || "false".equals(normalized) || "0".equals(normalized)) {
                return new SizeFilter(normalized, "原图直接向量化", false);
            }
            throw new IllegalArgumentException("不支持的图片大小优化过滤: " + value
                    + "，可选: optimized/original");
        }

        boolean matches(AdminSyncProductItem item) {
            if (item == null) {
                return false;
            }
            Integer count = optimized ? item.getOptimizedImages() : item.getOriginalSizeImages();
            return count != null && count > 0;
        }
    }

    /** 一个商品的有界计数（fact 表不可用时 vector/synced/failed/pending 为 null）。 */
    private static final class SyncCounts {
        private Long productId;
        private Integer candidateImages;
        private Integer vectorImages;
        private Integer syncedImages;
        private Integer failedImages;
        private Integer pendingImages;
        private LocalDateTime lastSyncTime;
        private LocalDateTime lastAttemptTime;
        private LocalDateTime indexUpdateTime;
        /** 已采集图片大小的图片数（fact.image_bytes/image_width 非空） */
        private Integer sizeMeasuredImages;
        /** 已被大小优化缩略的图片数（fact.embed_width/embed_height 非空） */
        private Integer optimizedImages;
        /** 原图直接向量化的图片数（有尺寸但未缩略） */
        private Integer originalSizeImages;
    }

    /** sys_product 的一行（只用页面需要的列）。 */
    private static final class ProductRow {
        private final Long productId;
        private final String productName;
        /** 商品名来源：description / name / null（见 {@link ProductDisplayNameSupport}）。 */
        private final String productNameSource;
        private final String mainImage;
        private final String imageList;
        private final Long mainImageDocId;
        private final String imageDocIds;
        private final Integer status;
        private final Long ownerUserId;
        private final LocalDateTime createTime;
        private final LocalDateTime updateTime;

        private ProductRow(Map<String, Object> row) {
            this.productId = row.get("id") == null ? null : Long.valueOf(String.valueOf(row.get("id")));
            this.productName = resolveDisplayName(row);
            this.productNameSource = resolveDisplayNameSource(row);
            this.mainImage = row.get("main_image") == null ? null : String.valueOf(row.get("main_image"));
            this.imageList = row.get("image_list") == null ? null : String.valueOf(row.get("image_list"));
            this.mainImageDocId = row.get("main_image_doc_id") == null
                    ? null : Long.valueOf(String.valueOf(row.get("main_image_doc_id")));
            this.imageDocIds = row.get("image_doc_ids") == null ? null : String.valueOf(row.get("image_doc_ids"));
            this.status = row.get("status") == null
                    ? null : Integer.valueOf(String.valueOf(row.get("status")));
            this.ownerUserId = row.get("create_user_id") == null
                    ? null : Long.valueOf(String.valueOf(row.get("create_user_id")));
            this.createTime = VectorSyncQuerySupport.toLocalDateTime(row.get("create_time"));
            this.updateTime = VectorSyncQuerySupport.toLocalDateTime(row.get("update_time"));
        }

        /**
         * 展示用商品名 —— 转发到「商品名口径」单一来源
         * {@link ProductDisplayNameSupport}（甲方需求第 10 条：商品昵称取商品描述）。
         *
         * <p>口径：{@code sys_product.description} 首行优先，为空才回退 {@code name}。
         * 本库 {@code name} 实测 756,123 行里仅 24 行非空（导入链路 {@code MoveService}
         * 显式置空、真实标题写进 {@code description}；{@code title} 列 100% 为空），
         * 所以 description 才是商品名的真实来源。</p>
         *
         * <p>商品列表（{@code AdminSyncProductItem}）与单商品明细（{@code AdminSyncProductDetail}）
         * 都经由本方法取名字，因此两处天然一致 —— 这正是"单一来源"要解决的问题。</p>
         */
        private static String resolveDisplayName(Map<String, Object> row) {
            return ProductDisplayNameSupport.displayName(
                    text(row.get("description")),
                    text(row.get("name")));
        }

        /** 商品名来源：{@code description} / {@code name} / null（未取到名字）。 */
        private static String resolveDisplayNameSource(Map<String, Object> row) {
            return ProductDisplayNameSupport.resolve(
                    text(row.get("description")),
                    text(row.get("name"))).getSource();
        }

        private static String text(Object value) {
            return value == null ? null : String.valueOf(value);
        }
    }
}
