package com.example.ht.imagesearch.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.common.PageResult;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.imagesearch.dto.VectorSyncFailItem;
import com.example.ht.imagesearch.dto.VectorSyncProductDetail;
import com.example.ht.imagesearch.dto.VectorSyncProductItem;
import com.example.ht.imagesearch.dto.VectorSyncSummary;
import com.example.ht.imagesearch.service.ImageSearchSyncStatsService;
import com.example.ht.imagesearch.service.UserVectorSyncStatusService;
import com.example.ht.imagesearch.support.ProductDisplayNameSupport;
import com.example.ht.imagesearch.support.VectorSyncQuerySupport;
import com.example.ht.product.mapper.ProductCategoryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 小程序端「搜图 wor 向量同步状态 · 本人(卖家)商品」查询实现（需求 10.1 后端部分）。
 *
 * <h3>数据源：聚合全部在 Elasticsearch(search_stat)，MySQL 只做有界回填</h3>
 * <p><b>变更背景：</b>原实现用一条 MySQL 全量聚合 SQL（{@code buildAggregateSql}：
 * {@code sys_product LEFT JOIN sys_product_doc_index LEFT JOIN 事实表/任务表} 再
 * {@code GROUP BY product_id}）算商品维度计数。百万级商品账号上该查询 40 秒以上，
 * CDN 524，旧代码里 {@code catch (DataAccessException) → 按空统计降级} 就把页面
 * 显示成一片 0（甲方反馈的正是这个现象）。<b>现改为：</b></p>
 * <ol>
 *   <li><b>聚合走 ES</b>：Python {@code GET /stats/products}（search_stat 上的
 *       {@code product_id} 复合聚合 + {@code sync_status} 子聚合）给出每个商品的
 *       图片总数/成功/失败/待同步/同步中与最近同步时间；微信端列表与详情都走它。</li>
 *   <li><b>汇总走 ES</b>：Python {@code GET /stats/users?ownerUserIds=}（cardinality
 *       聚合）给出该卖家的商品数与分状态商品数。</li>
 *   <li><b>MySQL 只做有界回填</b>：用 ES 返回的 productId 做一次
 *       {@code WHERE id IN (...)}（最多 size 个 id，走主键）补商品名/封面/分类/
 *       上下架状态/创建时间，以及失败明细。这正是"聚合在 ES、名称按 id 回填"的设计：
 *       商品名不在 search_stat 里（实测 mapping 无 product_name），但按主键批量取
 *       几十行是 O(size) 的开销，和原来的全量聚合完全不是一个量级。</li>
 * </ol>
 *
 * <h3>口径（与旧实现不同之处都写明）</h3>
 * <ul>
 *   <li><b>不再有任何静默降级</b>：统计读取失败一律抛
 *       {@link IllegalStateException}，由 Controller 转成明确错误码让前端能识别，
 *       <b>绝不</b>把失败伪装成"全 0"。</li>
 *   <li>{@code syncingCount}：ES 没有"任务已认领/处理中"状态，改为
 *       「{@code last_attempt_time} 有值且 {@code sync_time} 为空」的图片数估算
 *       （Python 侧注释与响应里的 {@code syncingCountDefinition} 同口径）。</li>
 *   <li>{@code retryCount}：search_stat 没有 retry_count 字段，列表统一给 0；
 *       详情里的重试次数仍取 {@code vector_sync_failed_item}（按 product_id 有界查）。</li>
 *   <li>汇总卡片的 6 个格子在 ES 口径下重新配平（否则会出现格子之和 ≠ 商品总数）：
 *       商品总数取 MySQL 商品数（{@code sys_product} 的普通 COUNT，不是聚合），
 *       未同步 = 总数 − ES 的"有图商品数"，待同步/成功/失败取 ES 的"含某状态图片的
 *       商品数"并扣掉失败与待同步的重叠集合。<b>同步中恒为 0</b>：ES 不区分"部分成功"
 *       与"待同步"，部分成功的商品会落在待同步里（旧实现把它算作同步中）。</li>
 *   <li>汇总卡片是<b>整个账号</b>的口径，不再随 keyword/时间过滤收窄（旧实现会收窄）；
 *       列表的过滤不受影响。</li>
 *   <li>时间过滤(startDate/endDate)仍按 {@code sys_product.create_time} 口径，但作用在
 *       返回页的回填查询上（ES 侧窗口不按时间过滤），因此时间过滤下当前页可能少于 size。</li>
 *   <li>{@code sortType} 参数保留（接口不改），但 ES 路径统一按
 *       {@code COALESCE(最后同步时间, 创建时间) DESC} 排序：这是旧 SQL 的默认排序，
 *       也是小程序固定传的 {@code lastSyncTimeDesc}；{@code createTimeAsc} 这类
 *       非默认值在 ES 路径下不生效（跨窗口全局排序需要商品维度汇总索引，见下面风险）。</li>
 * </ul>
 *
 * <p><b>遗留风险（已实测、待后续改造）：</b>ES 侧聚合范围收敛到"当前页窗口"
 * （最近同步文档流 ∪ 最新创建商品）。带 status 过滤时窗口有上限
 * （{@code PRODUCT_WINDOW_STATUS_MAX}），超大账号下 status 过滤后的 total 可能
 * 小于真实值，Python 响应里以 {@code totalExact=false}/{@code windowCapped=true}
 * 如实标注。要做到"全账号精确分状态分页"，需要额外落一个"商品维度汇总索引"
 * （一商品一行），而不是在关联行上现算。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserVectorSyncStatusServiceImpl implements UserVectorSyncStatusService {

    /** 失败明细条数上限（与共用支持类同源；明细查询已外移到 {@link VectorSyncQuerySupport}）。 */
    private static final int DETAIL_FAIL_LIMIT = VectorSyncQuerySupport.DETAIL_FAIL_LIMIT;
    /** ES 侧单页最多允许的条数（与 Python 侧 _safe_page_size 的 100 上限一致）。 */
    private static final int MAX_PAGE_SIZE = 100;
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            VectorSyncQuerySupport.DATE_TIME_FORMATTER;

    private final JdbcTemplate jdbcTemplate;
    private final ProductCategoryMapper productCategoryMapper;
    private final SysDocService sysDocService;
    /** ES 统计代理（唯一数据源是 Python /stats/*，内部不做 MySQL 降级）。 */
    private final ImageSearchSyncStatsService imageSearchSyncStatsService;
    /**
     * 失败明细/表探测的共用有界查询（与 admin 商品同步统计共用同一份 SQL）。
     * 从本类私有实现原样外移，C 端行为不变。
     */
    private final VectorSyncQuerySupport vectorSyncQuerySupport;

    // ------------------------------------------------------------------
    // 对外接口
    // ------------------------------------------------------------------

    @Override
    public PageResult<VectorSyncProductItem> pageProducts(Long userId, int page, int size,
                                                          String keyword, String status,
                                                          String startDate, String endDate,
                                                          String sortType) {
        if (userId == null) {
            throw new IllegalArgumentException("未登录");
        }
        int pageNumber = Math.max(1, page);
        int pageSize = size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);

        String esStatus = normalizeStatusParam(status);
        Map<String, Object> stats = imageSearchSyncStatsService.productStats(
                userId, pageNumber, pageSize, esStatus, keyword);

        List<Map<String, Object>> records = objectList(stats.get("records"));
        long total = longValue(stats.get("total"), records.size());
        List<ProductEsRow> rows = toRows(records);

        // 有界回填：只查当前页这些 id（最多 size 个），走主键。
        List<Long> ids = new ArrayList<>(rows.size());
        for (ProductEsRow row : rows) {
            if (row.productId != null) {
                ids.add(row.productId);
            }
        }
        Map<Long, ProductRow> productRows = loadProductRows(
                userId, ids, parseBound(startDate, false), parseBound(endDate, true));
        List<ProductEsRow> visible = new ArrayList<>(rows.size());
        for (ProductEsRow row : rows) {
            if (row.productId != null && productRows.containsKey(row.productId)) {
                visible.add(row);
            }
        }
        List<VectorSyncProductItem> items = buildItems(visible, productRows);

        // 交叉校验：ES 说该卖家一件商品都没有，但 MySQL 有商品 → 商品索引/统计不可用。
        // 这种情况必须报错，不能把"索引没数据"显示成"你没有商品"（那就是另一种全 0 假象）。
        if (total <= 0L && !StringUtils.hasText(keyword) && esStatus == null) {
            long mysqlProducts = countMyProducts(userId);
            if (mysqlProducts > 0L) {
                throw new IllegalStateException(
                        "统计服务返回该卖家 0 件商品，但商品表有 " + mysqlProducts
                                + " 件：search_stat/商品索引 不可用，拒绝按空结果返回");
            }
        }
        return new PageResult<>(items, total, pageNumber, pageSize);
    }

    @Override
    public VectorSyncProductDetail productDetail(Long userId, Long productId) {
        if (userId == null) {
            throw new IllegalArgumentException("未登录");
        }
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("商品ID非法");
        }
        // 单商品：ES 侧按 product_id 精确定位（keyword 传商品 id，窗口就是这一个商品），
        // 实测 ~30ms，不再依赖那条慢聚合 SQL。
        Map<String, Object> stats = imageSearchSyncStatsService.productStats(
                userId, 1, 1, null, String.valueOf(productId));
        List<ProductEsRow> rows = toRows(objectList(stats.get("records")));
        ProductEsRow row = null;
        for (ProductEsRow candidate : rows) {
            if (productId.equals(candidate.productId)) {
                row = candidate;
                break;
            }
        }
        if (row == null) {
            // 商品可能确实没有任何图片（search_stat 无关联行），或不属于该用户。
            // 用 MySQL 主键行确认归属：不存在 → 404；存在 → 用全 0 计数返回（真实结果）。
            Map<Long, ProductRow> owned = loadProductRows(
                    userId, Collections.singletonList(productId), null, null);
            ProductRow productRow = owned.get(productId);
            if (productRow == null) {
                return null;
            }
            row = new ProductEsRow();
            row.productId = productId;
            row.imageTotal = 0;
            row.synced = 0;
            row.failed = 0;
            row.pending = 0;
            row.syncing = 0;
            row.syncStatus = STATE_NOT_SYNCED;
        }
        return buildDetail(row, productRowFor(userId, productId));
    }

    @Override
    public VectorSyncSummary summary(Long userId, String keyword, String startDate, String endDate) {
        if (userId == null) {
            throw new IllegalArgumentException("未登录");
        }
        Map<String, Object> es = imageSearchSyncStatsService.singleOwnerStats(userId);
        long productsWithImages = longValue(es.get("imageSearchProducts"), 0L);
        long successProducts = longValue(es.get("successProducts"), 0L);
        long pendingProducts = longValue(es.get("pendingProducts"), 0L);
        long failedProducts = longValue(es.get("failedProducts"), 0L);
        // unfinishedProducts = "至少有一张图未完成（待同步或失败）的商品数"，
        // ES 侧 successProducts = 有图商品数 − unfinished，反推即可复用同一口径。
        long unfinishedProducts = Math.max(0L, productsWithImages - successProducts);

        long totalProducts = countMyProducts(userId);
        VectorSyncSummary summary = new VectorSyncSummary();
        summary.setTotalProducts(totalProducts);
        summary.setNotSyncedCount(Math.max(0L, totalProducts - productsWithImages));
        // 待同步与失败的商品集合可能重叠（同一商品既有待同步图又有失败图）。
        // 旧实现里失败优先，这里保持同一优先级：重叠部分算"失败"，从待同步里扣掉，
        // 这样 6 个格子相加正好等于商品总数。
        long overlap = Math.max(0L, pendingProducts + failedProducts - unfinishedProducts);
        summary.setPendingCount(Math.max(0L, pendingProducts - overlap));
        summary.setFailedCount(failedProducts);
        summary.setSuccessCount(successProducts);
        // ES 没有"同步中"状态，见类注释。恒为 0，不做猜测。
        summary.setSyncingCount(0L);
        // 甲方需求6：「自己的图片数量 / 已同步图片数量」。
        // 口径不新造：直接取 /stats/users（Python singleOwnerStats）里同一批 ES 聚合字段，
        // 都是「owner_user_id = 当前登录用户」的图片级计数（按用户，不按店铺 ——
        // search_stat 只有 owner_user_id，没有 shopId 维度）。
        // totalImages 只含已经进入 search_stat 的图片，未进索引的图片不在其中，
        // 因此它不是"我上传的图片总数"，而是"已进入搜图索引的我的图片数"。
        summary.setTotalImages(longValue(es.get("totalImages"), 0L));
        summary.setSuccessImages(longValue(es.get("successImages"), 0L));
        summary.setPendingImages(longValue(es.get("pendingImages"), 0L));
        summary.setFailedImages(longValue(es.get("failedImages"), 0L));
        return summary;
    }

    // ------------------------------------------------------------------
    // ES 记录 → 商品行
    // ------------------------------------------------------------------

    private List<ProductEsRow> toRows(List<Map<String, Object>> records) {
        List<ProductEsRow> rows = new ArrayList<>(records.size());
        for (Map<String, Object> record : records) {
            ProductEsRow row = new ProductEsRow();
            row.productId = nullableLong(record.get("productId"));
            row.imageTotal = intValue(record.get("imageTotal"));
            row.synced = intValue(record.get("syncedCount"));
            row.failed = intValue(record.get("failedCount"));
            row.pending = intValue(record.get("pendingCount"));
            row.syncing = intValue(record.get("syncingCount"));
            row.lastSyncTime = parseEsDateTime(record.get("lastSyncTime"));
            row.lastAttemptTime = parseEsDateTime(record.get("lastAttemptTime"));
            String state = asText(record.get("syncStatus"));
            row.syncStatus = state == null ? productStateOf(
                    row.imageTotal, row.synced, row.failed, row.syncing) : state;
            String reason = asText(record.get("lastErrorMessage"));
            if (!StringUtils.hasText(reason)) {
                reason = asText(record.get("lastErrorType"));
            }
            row.lastFailReason = reason;
            row.esCreateTime = parseEsDateTime(record.get("createTime"));
            rows.add(row);
        }
        return rows;
    }

    private List<VectorSyncProductItem> buildItems(List<ProductEsRow> rows,
                                                   Map<Long, ProductRow> productRows) {
        if (rows == null || rows.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, String> covers = resolveCovers(rows, productRows);
        Map<Long, String> categoryNames = resolveCategoryNames(rows, productRows);
        // 甲方需求2：多图展示（复用批量分享页的展示口径）。
        Map<Long, List<String>> itemImages = resolveItemImages(rows, productRows);

        List<VectorSyncProductItem> items = new ArrayList<>(rows.size());
        for (ProductEsRow row : rows) {
            ProductRow product = productRows.get(row.productId);
            VectorSyncProductItem item = new VectorSyncProductItem();
            item.setProductId(row.productId);
            item.setProductName(product == null ? null : product.productName);
            item.setCover(covers.get(row.productId));
            item.setImages(fallbackToCover(itemImages.get(row.productId), covers.get(row.productId)));
            item.setCategory(categoryNames.get(row.productId));
            item.setStatus(product == null ? null : product.productStatus);
            item.setSyncStatus(row.syncStatus);
            item.setSyncStatusText(stateText(row.syncStatus));
            item.setImageTotalCount(row.imageTotal);
            item.setSyncedCount(row.synced);
            item.setSyncingCount(row.syncing);
            item.setFailedCount(row.failed);
            item.setPendingCount(row.pending);
            item.setLastSyncTime(row.lastSyncTime);
            item.setLastAttemptTime(row.lastAttemptTime);
            // search_stat 没有 retry_count：列表给 0（详情里仍取失败明细表）。
            item.setRetryCount(0);
            item.setLastFailReason(row.lastFailReason);
            item.setCreateTime(product != null && product.createTime != null
                    ? product.createTime
                    : row.esCreateTime);
            items.add(item);
        }
        return items;
    }

    private VectorSyncProductDetail buildDetail(ProductEsRow row, ProductRow product) {
        List<ProductEsRow> rows = Collections.singletonList(row);
        Map<Long, ProductRow> productRows = new HashMap<>();
        if (product != null) {
            productRows.put(row.productId, product);
        }
        Map<Long, String> covers = resolveCovers(rows, productRows);
        Map<Long, String> categoryNames = resolveCategoryNames(rows, productRows);
        Map<Long, List<String>> itemImages = resolveItemImages(rows, productRows);
        boolean useFailed = vectorSyncQuerySupport.tableExists(VectorSyncQuerySupport.FAILED_ITEM_TABLE);
        List<VectorSyncFailItem> failedItems = loadFailItems(row.productId, useFailed);

        VectorSyncProductDetail detail = new VectorSyncProductDetail();
        detail.setProductId(row.productId);
        detail.setProductName(product == null ? null : product.productName);
        detail.setCover(covers.get(row.productId));
        detail.setImages(fallbackToCover(itemImages.get(row.productId), covers.get(row.productId)));
        detail.setCategory(categoryNames.get(row.productId));
        detail.setStatus(product == null ? null : product.productStatus);
        detail.setSyncStatus(row.syncStatus);
        detail.setSyncStatusText(stateText(row.syncStatus));
        detail.setImageTotalCount(row.imageTotal);
        detail.setSyncedCount(row.synced);
        detail.setSyncingCount(row.syncing);
        detail.setPendingCount(row.pending);
        detail.setFailedCount(row.failed);
        // 失败明细条数取自明细表（按 product_id 有界查）；拿不到就退回 ES 的失败图片数。
        detail.setFailedItemCount(useFailed ? countFailedItems(row.productId) : row.failed);
        int retryTotal = 0;
        for (VectorSyncFailItem failedItem : failedItems) {
            if (failedItem.getRetryCount() != null) {
                retryTotal += failedItem.getRetryCount();
            }
        }
        detail.setRetryCount(retryTotal);
        detail.setLastSyncTime(row.lastSyncTime);
        detail.setLastAttemptTime(row.lastAttemptTime);
        detail.setFailedItems(failedItems);
        detail.setCreateTime(product != null && product.createTime != null
                ? product.createTime
                : row.esCreateTime);
        return detail;
    }

    private ProductRow productRowFor(Long userId, Long productId) {
        return loadProductRows(userId, Collections.singletonList(productId), null, null).get(productId);
    }

    // ------------------------------------------------------------------
    // 有界 MySQL 回填（仅当前页 id，走主键）
    // ------------------------------------------------------------------

    /** 当前页商品名/封面/分类/状态/创建时间：{@code WHERE id IN (...)} + 归属校验，最多 size 行。 */
    private Map<Long, ProductRow> loadProductRows(Long userId, List<Long> productIds,
                                                 LocalDateTime start, LocalDateTime end) {
        Map<Long, ProductRow> result = new LinkedHashMap<>();
        if (productIds == null || productIds.isEmpty()) {
            return result;
        }
        Set<Long> ids = new LinkedHashSet<>(productIds);
        StringBuilder sql = new StringBuilder(
                "SELECT id, name, description, main_image, image_list, main_image_doc_id, image_doc_ids, "
                        + "category_list, status, create_time FROM sys_product "
                        + "WHERE create_user_id = ? AND deleted = 0 AND id IN ("
                        + placeholders(ids.size()) + ")");
        List<Object> args = new ArrayList<>();
        args.add(userId);
        args.addAll(ids);
        if (start != null) {
            sql.append(" AND create_time >= ?");
            args.add(start.format(DATE_TIME_FORMATTER));
        }
        if (end != null) {
            sql.append(" AND create_time <= ?");
            args.add(end.format(DATE_TIME_FORMATTER));
        }
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), args.toArray());
            for (Map<String, Object> row : rows) {
                ProductRow product = new ProductRow(row);
                result.put(product.productId, product);
            }
        } catch (DataAccessException e) {
            // 回填失败不能静默：商品名/封面缺失会让列表不可用，如实抛出去。
            throw new IllegalStateException("读取本人商品信息失败: " + e.getMessage(), e);
        }
        return result;
    }

    /** 该卖家商品总数（普通 COUNT，走 create_user_id 索引；绝不是原来的聚合 SQL）。 */
    private long countMyProducts(Long userId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_product WHERE create_user_id = ? AND deleted = 0",
                Long.class, userId);
        return count == null ? 0L : count;
    }

    // ------------------------------------------------------------------
    // 封面 / 分类（沿用原有展示口径，只是数据来源换成回填行）
    // ------------------------------------------------------------------

    private Map<Long, String> resolveCovers(List<ProductEsRow> rows, Map<Long, ProductRow> productRows) {
        Map<Long, String> covers = new LinkedHashMap<>();
        Set<Long> docIds = new LinkedHashSet<>();
        for (ProductEsRow row : rows) {
            ProductRow product = productRows.get(row.productId);
            String cover = product == null ? null : pickStoredCover(product);
            if (cover == null && product != null) {
                Long docId = coverDocId(product);
                if (docId != null) {
                    docIds.add(docId);
                }
            }
            covers.put(row.productId, cover);
        }
        if (docIds.isEmpty()) {
            return covers;
        }
        Map<Long, String> urlMap;
        try {
            urlMap = sysDocService.resolveAccessUrlByIds(docIds);
        } catch (RuntimeException e) {
            log.warn("封面docId解析失败，封面留空: {}", docIds, e);
            urlMap = Collections.emptyMap();
        }
        for (ProductEsRow row : rows) {
            if (covers.get(row.productId) != null) {
                continue;
            }
            ProductRow product = productRows.get(row.productId);
            Long docId = product == null ? null : coverDocId(product);
            if (docId != null && urlMap.containsKey(docId)) {
                covers.put(row.productId, urlMap.get(docId));
            }
        }
        return covers;
    }

    /** 优先 main_image，其次 image_list 首项（image_list 存 URL 的假设同现有商品列表读法）。 */
    private String pickStoredCover(ProductRow product) {
        if (StringUtils.hasText(product.mainImage)) {
            return product.mainImage.trim();
        }
        List<String> images = jsonStringArray(product.imageList);
        for (String image : images) {
            if (StringUtils.hasText(image)) {
                return image.trim();
            }
        }
        return null;
    }

    /** 列表每行最多展示的图片数：与批量分享页 {@code ImageCardComponent} 的 5 图布局一致。 */
    private static final int MAX_ITEM_IMAGES = 5;

    /**
     * 甲方需求2：商品多图展示。
     *
     * <p>展示口径与「批量分享」页 {@code ImageCardComponent} 保持一致（最多 5 张，
     * 第 5 张出「+N」遮罩），图片取值顺序也与批量分享/现有商品列表一致：
     * 先 {@code sys_product.image_list}（JSON 数组，存 URL），为空再用
     * {@code image_doc_ids} 经 {@code sysDocService} 解析访问地址，最后退回
     * {@code main_image} 封面。</p>
     *
     * <p>只处理<b>当前页</b>返回的商品（最多 size 行），docId 解析一次批量完成，
     * 不引入额外全量查询。</p>
     */
    private Map<Long, List<String>> resolveItemImages(List<ProductEsRow> rows,
                                                      Map<Long, ProductRow> productRows) {
        Map<Long, List<String>> result = new LinkedHashMap<>();
        Map<Long, List<Long>> pendingDocIds = new LinkedHashMap<>();
        Set<Long> docIds = new LinkedHashSet<>();
        for (ProductEsRow row : rows) {
            ProductRow product = productRows.get(row.productId);
            List<String> urls = imagesFromStoredUrls(product);
            result.put(row.productId, urls);
            if (urls.size() >= MAX_ITEM_IMAGES) {
                continue;
            }
            List<Long> ids = product == null ? new ArrayList<>() : jsonLongArray(product.imageDocIds);
            if (!ids.isEmpty()) {
                pendingDocIds.put(row.productId, ids);
                docIds.addAll(ids);
            }
        }
        if (docIds.isEmpty()) {
            return result;
        }
        Map<Long, String> urlMap;
        try {
            urlMap = sysDocService.resolveAccessUrlByIds(docIds);
        } catch (RuntimeException e) {
            // 多图解析失败只影响展示，退化为封面单图，不阻断列表（与封面解析同一策略）。
            log.warn("商品多图 docId 解析失败，退化为封面单图: {}", docIds, e);
            return result;
        }
        for (Map.Entry<Long, List<Long>> entry : pendingDocIds.entrySet()) {
            List<String> urls = result.get(entry.getKey());
            for (Long docId : entry.getValue()) {
                if (urls.size() >= MAX_ITEM_IMAGES) {
                    break;
                }
                String url = urlMap.get(docId);
                if (StringUtils.hasText(url) && !urls.contains(url.trim())) {
                    urls.add(url.trim());
                }
            }
        }
        return result;
    }

    /** image_list 里存的是 URL，按原序去重取前 MAX_ITEM_IMAGES 张。 */
    private List<String> imagesFromStoredUrls(ProductRow product) {
        List<String> urls = new ArrayList<>();
        if (product == null) {
            return urls;
        }
        for (String image : jsonStringArray(product.imageList)) {
            if (urls.size() >= MAX_ITEM_IMAGES) {
                break;
            }
            if (StringUtils.hasText(image) && !urls.contains(image.trim())) {
                urls.add(image.trim());
            }
        }
        return urls;
    }

    /** 多图为空时至少给封面一张，避免列表行出现空白图片位。 */
    private List<String> fallbackToCover(List<String> images, String cover) {
        if (images != null && !images.isEmpty()) {
            return images;
        }
        List<String> fallback = new ArrayList<>(1);
        if (StringUtils.hasText(cover)) {
            fallback.add(cover);
        }
        return fallback;
    }

    /** main_image_doc_id 优先，其次 image_doc_ids 首项（仅当存储的 URL 为空时才需要解析）。 */
    private Long coverDocId(ProductRow product) {
        if (product.mainImageDocId != null) {
            return product.mainImageDocId;
        }
        List<Long> docIds = jsonLongArray(product.imageDocIds);
        return docIds.isEmpty() ? null : docIds.get(0);
    }

    private Map<Long, String> resolveCategoryNames(List<ProductEsRow> rows,
                                                   Map<Long, ProductRow> productRows) {
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (ProductEsRow row : rows) {
            ProductRow product = productRows.get(row.productId);
            if (product != null) {
                categoryIds.addAll(parseCategoryIds(product.categoryList));
            }
        }
        Map<Long, String> categoryNameById = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            try {
                List<Map<String, Object>> categories =
                        productCategoryMapper.selectByIds(new ArrayList<>(categoryIds));
                for (Map<String, Object> category : categories) {
                    Object id = category.get("id");
                    Object name = category.get("category_name");
                    if (id != null && name != null) {
                        categoryNameById.put(Long.valueOf(id.toString()), String.valueOf(name));
                    }
                }
            } catch (RuntimeException e) {
                // 分类表读取失败只影响展示文案，不阻断列表。
                log.warn("解析商品分类名失败，分类留空", e);
            }
        }
        Map<Long, String> result = new LinkedHashMap<>();
        for (ProductEsRow row : rows) {
            ProductRow product = productRows.get(row.productId);
            List<Long> ids = product == null ? new ArrayList<>() : parseCategoryIds(product.categoryList);
            List<String> names = new ArrayList<>();
            for (Long id : ids) {
                String name = categoryNameById.get(id);
                if (name != null) {
                    names.add(name);
                }
            }
            result.put(row.productId, names.isEmpty() ? null : String.join("/", names));
        }
        return result;
    }

    // ------------------------------------------------------------------
    // 失败明细（仍是按 product_id 的有界查询，不参与商品级计数）
    // ------------------------------------------------------------------

    /**
     * 单商品失败明细（来源 vector_sync_failed_item；表不存在则返回空）。
     *
     * <p>查询本身已抽到 {@link VectorSyncQuerySupport}（与 admin 商品明细共用同一份 SQL）；
     * 这里只做"原始行 → {@link VectorSyncFailItem}"的映射，映射字段与顺序保持原样。</p>
     */
    private List<VectorSyncFailItem> loadFailItems(Long productId, boolean useFailed) {
        List<VectorSyncFailItem> items = new ArrayList<>();
        if (!useFailed) {
            return items;
        }
        List<Map<String, Object>> rows = vectorSyncQuerySupport.loadFailedItemRows(productId);
        for (Map<String, Object> row : rows) {
            VectorSyncFailItem item = new VectorSyncFailItem();
            item.setSource(VectorSyncQuerySupport.FAILED_ITEM_TABLE);
            item.setIndexId(toLong(row.get("index_id")));
            item.setDocId(toLong(row.get("doc_id")));
            item.setErrorType(toStringValue(row.get("error_type")));
            item.setErrorMessage(toStringValue(row.get("error_message")));
            item.setRetryCount(row.get("retry_count") == null
                    ? 0 : ((Number) row.get("retry_count")).intValue());
            item.setFirstFailTime(VectorSyncQuerySupport.toLocalDateTime(row.get("first_fail_time")));
            item.setLastFailTime(VectorSyncQuerySupport.toLocalDateTime(row.get("last_fail_time")));
            items.add(item);
        }
        return items;
    }

    private int countFailedItems(Long productId) {
        return vectorSyncQuerySupport.countFailedItems(productId);
    }

    // ------------------------------------------------------------------
    // 状态/工具
    // ------------------------------------------------------------------

    /** 小程序/Controller 的 status 参数 → ES 侧编码；未识别一律 400，不静默当"全部"。 */
    private String normalizeStatusParam(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String value = raw.trim();
        String upper = value.toUpperCase();
        if (STATE_NOT_SYNCED.equals(upper) || TEXT_NOT_SYNCED.equals(value)) {
            return STATE_NOT_SYNCED;
        }
        if (STATE_PENDING.equals(upper) || TEXT_PENDING.equals(value)) {
            return STATE_PENDING;
        }
        if (STATE_SYNCING.equals(upper) || TEXT_SYNCING.equals(value)) {
            return STATE_SYNCING;
        }
        if (STATE_SUCCESS.equals(upper) || TEXT_SUCCESS.equals(value)) {
            return STATE_SUCCESS;
        }
        if (STATE_FAILED.equals(upper) || TEXT_FAILED.equals(value)) {
            return STATE_FAILED;
        }
        throw new IllegalArgumentException("不支持的同步状态: " + value
                + "，可选: " + STATE_NOT_SYNCED + "/" + STATE_PENDING + "/" + STATE_SYNCING
                + "/" + STATE_SUCCESS + "/" + STATE_FAILED + " 或对应中文");
    }

    private String productStateOf(long imageTotal, long synced, long failed, long syncing) {
        if (imageTotal <= 0) {
            return STATE_NOT_SYNCED;
        }
        if (failed > 0) {
            return STATE_FAILED;
        }
        if (synced == imageTotal) {
            return STATE_SUCCESS;
        }
        if (syncing > 0 || synced > 0) {
            return STATE_SYNCING;
        }
        return STATE_PENDING;
    }

    private String stateText(String state) {
        if (STATE_NOT_SYNCED.equals(state)) {
            return TEXT_NOT_SYNCED;
        }
        if (STATE_PENDING.equals(state)) {
            return TEXT_PENDING;
        }
        if (STATE_SYNCING.equals(state)) {
            return TEXT_SYNCING;
        }
        if (STATE_SUCCESS.equals(state)) {
            return TEXT_SUCCESS;
        }
        if (STATE_FAILED.equals(state)) {
            return TEXT_FAILED;
        }
        return state == null ? "" : state;
    }

    private LocalDateTime parseBound(String value, boolean endOfDay) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String text = value.trim();
        try {
            if (text.length() <= 10) {
                LocalDate date = LocalDate.parse(text);
                return endOfDay ? date.atTime(23, 59, 59) : date.atStartOfDay();
            }
            return LocalDateTime.parse(text, DATE_TIME_FORMATTER);
        } catch (Exception e) {
            throw new IllegalArgumentException("日期格式不正确(应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss): " + text);
        }
    }

    /** ES 的 {@code value_as_string}（ISO-8601，可能带 Z/毫秒）→ LocalDateTime（UTC 墙上时间）。 */
    private LocalDateTime parseEsDateTime(Object value) {
        String text = asText(value);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            String normalized = text.trim();
            if (normalized.endsWith("Z")) {
                normalized = normalized.substring(0, normalized.length() - 1);
            } else if (normalized.contains("+")) {
                normalized = normalized.substring(0, normalized.indexOf('+'));
            }
            if (normalized.length() > 19) {
                normalized = normalized.substring(0, 19);
            }
            if (normalized.length() == 10) {
                return LocalDate.parse(normalized).atStartOfDay();
            }
            return LocalDateTime.parse(normalized.replace(' ', 'T'));
        } catch (Exception e) {
            log.warn("解析统计时间失败，按空处理: {}", text);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> objectList(Object value) {
        if (!(value instanceof List)) {
            return new ArrayList<>();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object element : (List<Object>) value) {
            if (element instanceof Map) {
                result.add((Map<String, Object>) element);
            }
        }
        return result;
    }

    private List<String> jsonStringArray(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            JSONArray array = JSONUtil.parseArray(json);
            List<String> values = new ArrayList<>();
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
            List<Long> values = new ArrayList<>();
            for (int i = 0; i < array.size(); i++) {
                Object value = array.get(i);
                if (value != null) {
                    values.add(Long.valueOf(value.toString()));
                }
            }
            return values;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** category_list 形如 [{"id":69},{"id":70}]，仅取 id 集合。 */
    private List<Long> parseCategoryIds(String categoryList) {
        if (!StringUtils.hasText(categoryList)) {
            return new ArrayList<>();
        }
        try {
            JSONArray array = JSONUtil.parseArray(categoryList);
            List<Long> ids = new ArrayList<>();
            for (int i = 0; i < array.size(); i++) {
                JSONObject obj = array.getJSONObject(i);
                Long id = obj == null ? null : obj.getLong("id");
                if (id != null) {
                    ids.add(id);
                }
            }
            return ids;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String placeholders(int size) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < size; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append('?');
        }
        return builder.toString();
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof Number ? ((Number) value).longValue() : Long.valueOf(value.toString());
    }

    private Long nullableLong(Object value) {
        try {
            return value == null ? null : Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private long longValue(Object value, long fallback) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return value == null ? fallback : Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private int intValue(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return value == null ? 0 : Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String asText(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private String toStringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /** Python /stats/products 的一条商品记录（聚合结果）。 */
    private static final class ProductEsRow {
        private Long productId;
        private int imageTotal;
        private int synced;
        private int failed;
        private int pending;
        private int syncing;
        private String syncStatus;
        private LocalDateTime lastSyncTime;
        private LocalDateTime lastAttemptTime;
        private LocalDateTime esCreateTime;
        private String lastFailReason;
    }

    /** MySQL 按 id 回填的一行商品（只用主键 IN 查询取到）。 */
    private static final class ProductRow {
        private final Long productId;
        private final String productName;
        private final String mainImage;
        private final String imageList;
        private final Long mainImageDocId;
        private final String imageDocIds;
        private final String categoryList;
        private final Integer productStatus;
        private final LocalDateTime createTime;

        private ProductRow(Map<String, Object> row) {
            Object id = row.get("id");
            this.productId = id == null ? null : Long.valueOf(id.toString());
            // 商品名口径与管理端统一：走 ProductDisplayNameSupport（description 首行优先、name 兜底）。
            // 原来这里直接取 sys_product.name —— 该列 756,123 行里仅 24 行非空，
            // 等于商品名永远是空的（甲方需求第 10 条）。
            this.productName = ProductDisplayNameSupport.displayName(
                    row.get("description") == null ? null : String.valueOf(row.get("description")),
                    row.get("name") == null ? null : String.valueOf(row.get("name")));
            this.mainImage = row.get("main_image") == null ? null : String.valueOf(row.get("main_image"));
            this.imageList = row.get("image_list") == null ? null : String.valueOf(row.get("image_list"));
            Object mainDocId = row.get("main_image_doc_id");
            this.mainImageDocId = mainDocId == null ? null : Long.valueOf(mainDocId.toString());
            this.imageDocIds = row.get("image_doc_ids") == null ? null : String.valueOf(row.get("image_doc_ids"));
            this.categoryList = row.get("category_list") == null ? null : String.valueOf(row.get("category_list"));
            Object status = row.get("status");
            this.productStatus = status == null ? null : Integer.valueOf(status.toString());
            this.createTime = toLocalDateTime(row.get("create_time"));
        }

        private static LocalDateTime toLocalDateTime(Object value) {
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
            return null;
        }
    }
}
