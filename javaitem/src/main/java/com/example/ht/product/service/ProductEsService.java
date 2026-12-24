package com.example.ht.product.service;

import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.entity.Product;
import org.springframework.data.domain.Page;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 商品 Elasticsearch 服务接口
 */
public interface ProductEsService {

    /**
     * 同步单个商品到 ES
     */
    void syncProduct(Product product);

    /**
     * 刷新商品索引，让刚写入的文档立即可见（批量写入默认要等 refresh 间隔）。
     * 开关关闭或刷新失败只记日志，不抛异常。
     */
    void refreshProductIndex();

    /**
     * 批量同步商品到 ES
     *
     * <p><b>不抛异常</b>：内部吞掉全部异常只记日志。Canal 增量、兜底巡检、批量改分类等
     * 调用方都依赖这个语义（ES 失败不能中断它们的主流程）。</p>
     */
    void syncProducts(List<Product> products);

    /**
     * 批量同步商品到 ES，并返回本批的<b>真实结果</b>。
     *
     * <p>存在原因：{@link #syncProducts(List)} 不抛异常、也不返回结果，调用方只能按
     * 「入参条数」估算，一旦批量写入部分失败就会被全部算成成功 —— 失败数恒为 0。
     * 需要精确计数的场景（全量同步）改用本方法。</p>
     *
     * <p><b>只有整批级别的失败才抛出</b>：连接/IO 异常，或 bulk 报告本批文档全部失败。
     * 部分失败<b>不抛</b> —— 否则已写入的那些会被调用方重复算成失败，反而制造新的虚高。</p>
     *
     * @param products 本批商品
     * @return 本批真实结果，见 {@link SyncResult}
     */
    SyncResult syncProductsWithResult(List<Product> products);

    /**
     * 根据分类ID分页查询商品
     */
    Page<ProductDocument> searchProductsByCategoryId(Long userId, Long categoryId, Integer page, Integer size);

    /**
     * 根据分类ID和关键词分页查询商品
     */
    Page<ProductDocument> searchProductsByCategoryIdAndKeyword(Long userId, Long categoryId, String keyword, Integer page, Integer size);

    /**
     * 根据分类ID分页查询商品（使用 categoryIds 模糊匹配）
     */
    Page<ProductDocument> searchProductsByCategoryIds(Long userId, Long categoryId, Integer page, Integer size);

    /**
     * 根据分类ID和关键词分页查询商品（使用 categoryIds 模糊匹配）
     */
    Page<ProductDocument> searchProductsByCategoryIdsAndKeyword(Long userId, Long categoryId, String keyword, Integer page, Integer size);

    /**
     * 从 ES 删除商品
     */
    void deleteProduct(Long productId);

    /**
     * 批量从 ES 删除商品
     */
    void deleteProducts(List<Long> productIds);

    /**
     * 将 ProductDocument 转换为 Product
     */
    Product convertToProduct(ProductDocument document);

    /**
     * 查询所有用户的商品列表（ES 优化版）
     * 支持关键词搜索、排序、时间范围、来源和分类筛选
     */
    Page<ProductDocument> searchProductsList(
            List<Long> userIds,
            String keyword,
            String sortType,
            Boolean priceAscending,
            String startTime,
            String endTime,
            List<String> sourceList,
            List<String> categoryList,
            Integer page,
            Integer size
    );

    /**
     * 批量统计指定用户的多个分类的商品数量
     * @param userId 用户ID
     * @param categoryIds 分类ID列表
     * @return Map<分类ID, 商品数量>
     */
    java.util.Map<Long, Long> countProductsByCategoryIds(Long userId, java.util.List<Long> categoryIds);

    /**
     * 根据用户ID列表查询商品（用于关注用户商品流）
     * @param userIds 用户ID列表
     * @param page 页码
     * @param size 每页大小
     * @return 商品分页结果
     */
    Page<ProductDocument> searchProductsByUserIds(List<Long> userIds, Integer page, Integer size);

    /**
     * 查询用户商品中的供应商ID列表（从sourceUserId中提取）
     * @param userId 用户ID
     * @return 供应商ID列表（已去重）
     */
    List<Long> getSupplierIdsByUserId(Long userId);

    /**
     * 查询店铺最新商品（用于获取商品图片）
     * @param userId 用户ID
     * @param limit 限制数量
     * @return 商品列表
     */
    List<ProductDocument> getLatestProducts(Long userId, Integer limit);

    /**
     * 查询新上架商品（分页）
     * @param page 页码
     * @param size 每页大小
     * @return 商品分页结果
     */
    Page<ProductDocument> searchNewProducts(Integer page, Integer size);

    /**
     * 统计用户今日推送的商品数量
     * @param userId 用户ID
     * @param todayStart 今日开始时间
     * @param todayEnd 今日结束时间
     * @return 推送数量
     */
    long countTodayPushProducts(Long userId, String todayStart, String todayEnd);

    /**
     * 查询"我的店铺"商品（支持关键词、时间范围、来源、分类筛选）
     * @param userId 用户ID
     * @param keyword 关键词
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param sourceList 来源列表
     * @param categoryList 分类列表
     * @param page 页码
     * @param size 每页大小
     * @return 商品分页结果
     */
    Page<ProductDocument> searchMyShopProducts(Long userId, String keyword,
                                               String startTime, String endTime,
                                               List<String> sourceList, List<String> categoryList,
                                               Integer page, Integer size);

    /**
     * 查询"我的店铺"商品（含置顶），按<b>更新时间</b>全局倒序：置顶优先 → updateTime 倒序 → createTime 决胜。
     *
     * <p>访客（分享）店铺页列表式"按更新时间排序"专用：与店主侧
     * {@link #searchMyShopProductsExcludePinnedByUpdateTime} 同一套口径，只是这里不排除置顶商品。
     * 全局按 updateTime 完整重排，"更新日期"分组键与排序主键同源，日期组不会错乱。</p>
     *
     * <p>时间范围过滤按 updateTime 字段（与"按更新时间排序"的语义一致）。</p>
     */
    Page<ProductDocument> searchMyShopProductsByUpdateTime(Long userId, String keyword,
                                                          String startTime, String endTime,
                                                          List<String> sourceList, List<String> categoryList,
                                                          Integer page, Integer size);

    /**
     * 查询"我的店铺"商品（排除置顶商品）
     *
     * <p>置顶商品改由 {@code /product/user/{userId}/pinned} 单独分页下发给置顶区，
     * 这里只返回非置顶商品，避免置顶挤占普通区的分页坑位导致每页条数达不到配置值。
     *
     * @param orderByCreated true=按创建时间(createTime)倒序；false=按更新时间(updateTime)倒序。
     *                       按发布时间排序的列表式（风格4，带左侧日期列）必须传 true：前端日期分组、
     *                       日期分组落地页与服务端时间范围过滤都以 createTime 为基准，排序若用 updateTime，
     *                       被编辑/刷新过的商品会插到别的日期组中间，左侧日期列出现回跳。
     *                       按<b>更新时间</b>排序的列表式不走本方法，改走
     *                       {@link #searchMyShopProductsExcludePinnedByUpdateTime}（日期列改按更新日期分组）。
     * @return 非置顶商品分页结果，total 为排除置顶后的真实总数
     */
    Page<ProductDocument> searchMyShopProductsExcludePinned(Long userId, String keyword,
                                                           String startTime, String endTime,
                                                           List<String> sourceList, List<String> categoryList,
                                                           Integer page, Integer size,
                                                           boolean orderByCreated);

    /**
     * 查询"我的店铺"非置顶商品，按<b>更新时间</b>全局倒序：updateTime 倒序 → createTime 决胜。
     *
     * <p>列表式（风格4，带左侧日期列）"按更新时间排序"专用：日期列的分组键改为"更新日期"
     * （updateTime 的天，前端同步调整），与服务端排序主键同源，服务端一次给出全局全序——
     * 日期组顺序不会错乱，同一日期组跨页时组内顺序也不会被分页边界打断，前端无需本地重排。</p>
     *
     * <p>时间范围过滤按 updateTime 字段。</p>
     *
     * @return 非置顶商品分页结果，total 为排除置顶后的真实总数
     */
    Page<ProductDocument> searchMyShopProductsExcludePinnedByUpdateTime(Long userId, String keyword,
                                                                       String startTime, String endTime,
                                                                       List<String> sourceList, List<String> categoryList,
                                                                       Integer page, Integer size);

    /**
     * 统计"我的店铺"商品总数
     * @param userId 用户ID
     * @param keyword 关键词
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param sourceList 来源列表
     * @param categoryList 分类列表
     * @return 商品总数
     */
    long countMyShopProducts(Long userId, String keyword,
                           String startTime, String endTime,
                           List<String> sourceList, List<String> categoryList);

    /**
     * 查询用户置顶商品（分页）
     * @param userId 用户ID
     * @param page 页码
     * @param size 每页大小
     * @return 商品分页结果
     */
    Page<ProductDocument> searchPinnedProducts(Long userId, Integer page, Integer size);

    /**
     * 根据第三方商品旧ID列表批量查询已搬家的商品
     * @param productOldIds 第三方商品ID列表
     * @param userId 当前用户ID
     * @return Map<productOldId, ProductDocument>
     */
    Map<String, ProductDocument> findMigratedProducts(List<String> productOldIds, Long userId);

    /**
     * 按分类统计指定用户的商品数量（一次 terms 聚合，替代逐分类 count 的 N+1 写法）。
     *
     * <p>聚合字段为 {@code categoryId}（Long，末级分类），过滤条件
     * {@code createUserId + deleted=0}。不抛异常。</p>
     *
     * <p><b>返回值约定（用于区分「ES 挂了」与「真的是空」）</b>：
     * {@code null} = ES 不可用（未启用 / 查询异常），调用方应降级到 MySQL；
     * 空 Map = 查询成功但该用户没有分类数据。</p>
     *
     * @param userId 用户ID
     * @return key=分类ID，value=该分类下商品数（按商品数倒序）；ES 不可用时返回 {@code null}
     */
    Map<Long, Long> countProductsByCategoryIdTerms(Long userId);

    /**
     * 统计指定用户的「新品」与「更新」商品数（一次 size=0 查询 + 6 个 filter 聚合，1 次网络往返）。
     *
     * <p>口径：
     * <ul>
     *   <li>{@code newToday} / {@code new7d} / {@code new30d}：createTime 在今日 / 近 7 日 / 近 30 日内创建的商品；</li>
     *   <li>{@code updatedToday} / {@code updated7d} / {@code updated30d}：updateTime 落在对应窗口内，
     *       <b>且 createTime 早于该窗口起点</b>的存量商品（即「窗口内被改动过的老商品」）。</li>
     * </ul>
     * 加 {@code createTime < 窗口起点} 是为了排除「窗口内新建、之后未再修改」的商品 ——
     * 这类商品 updateTime 通常等于 createTime，若只按 updateTime 过滤会让「更新数」≈「商品总数」。
     *
     * <p><b>返回值约定（用于区分「ES 挂了」与「真的是 0」）</b>：
     * {@code null} = ES 不可用（未启用 / 查询异常），调用方应降级到 MySQL；
     * 非 null（即使全为 0）= 查询成功。</p>
     *
     * @param userId 用户ID
     * @return 固定包含 newToday / new7d / new30d / updatedToday / updated7d / updated30d 六个 key 的 Map；ES 不可用时返回 {@code null}
     */
    Map<String, Long> countNewAndUpdated(Long userId);

    /**
     * 统计指定用户商品的精确总数（走 count API，不受 track_total_hits 默认 1 万上限影响）。
     *
     * <p>{@code searchXxx} 系列用 {@code SearchHits#getTotalHits()}，超过 1 万会被截断成 10000，
     * 因此商品总数必须走本方法单独取一次 count。</p>
     *
     * <p><b>返回值约定（用于区分「ES 挂了」与「真的是 0」）</b>：
     * {@code null} = ES 不可用（未启用 / 查询异常），调用方应降级到 MySQL；
     * 非 null（即使为 0）= 查询成功。</p>
     *
     * @param userId 用户ID
     * @return 商品总数；ES 不可用时返回 {@code null}
     */
    Long countMyProductsExact(Long userId);

    /**
     * 统计指定用户「全部未删除商品数」（{@code createUserId + deleted=0}，不带 {@code status} 过滤）。
     *
     * <p>用于「店铺统计」页「全部数量」：原为 MySQL 直查
     * {@code sys_product}（{@code create_user_id=? AND deleted=0}），现改为只读 ES，
     * 口径与之一致（含下架商品，仅排除已删除）。</p>
     *
     * <p><b>返回值约定（用于区分「ES 挂了」与「真的是 0」）</b>：
     * {@code null} = ES 不可用（未启用 / 查询异常）；非 null（即使为 0）= 查询成功。</p>
     *
     * @param userId 用户ID
     * @return 全部未删除商品数；ES 不可用时返回 {@code null}
     */
    Long countMyProductsAllStatusExact(Long userId);

    /**
     * 查询指定用户「已同步」商品的 id 列表（按 id 倒序分页；id 为数值型带 doc_values，可排序/聚合）。
     * 带 {@code maxProductId} 上界：ES 可能残留超出业务库 id 空间的文档，不挡会占满分页前几页（实测存在）；
     * 刻意不过滤 status（要展示含下架的全部商品）。
     *
     * @param userId       用户ID
     * @param maxProductId 业务库当前最大商品 id，可为 null（不加范围限制）
     * @param from         起始偏移（必须是 size 的整数倍，内部以 page = from / size 表达）
     * @param size         每批条数（≤ 1000，与 ES 单次返回上限一致）
     * @return 商品 id 列表（按 id 倒序）；ES 不可用 / 查询失败返回 {@code null}
     */
    List<Long> searchSyncedProductIds(Long userId, Long maxProductId, int from, int size);

    /**
     * 按 id 倒序取指定用户「已同步」商品的完整文档（条件同 {@link #searchSyncedProductIds}，只多回带 _source）。
     * 用途：本人统计页「已同步」列表整行取自 ES（名称/描述/主图/图列表/状态/分类 id/更新时间）；
     * 分类名与图片 URL 仍来自 sys_product_category / sys_doc；from 必须是 size 的整数倍。
     *
     * @param userId       用户ID
     * @param maxProductId 业务库当前最大商品 id，可为 null（不加范围限制）
     * @param from         起始偏移（必须是 size 的整数倍）
     * @param size         本页条数
     * @return 商品文档（按 id 倒序）；ES 不可用 / 查询失败返回 {@code null}
     */
    List<ProductDocument> searchSyncedProducts(Long userId, Long maxProductId, int from, int size);

    /**
     * 统计指定用户「已同步」商品数（精确值，与 {@link #searchSyncedProductIds} 同条件，保证卡片与列表同源）。
     * 走 ES count API，不受 track_total_hits 默认 1 万上限影响。
     *
     * @param userId       用户ID
     * @param maxProductId 业务库当前最大商品 id，可为 null（不加范围限制）
     * @return 已同步商品数；ES 不可用 / 查询失败返回 {@code null}
     */
    Long countSyncedProducts(Long userId, Long maxProductId);

    /**
     * 「已同步」+ 关键词：在本人已同步文档范围内按关键词检索（完全走 ES，快速，与 searchMyShopProducts 同口径的多字段检索）。
     *
     * @param userId       用户ID
     * @param maxProductId 业务库当前最大商品 id，可为 null（不加范围限制）
     * @param keyword      关键词（走 ES 多字段检索，非 DB ngram 语义）
     * @param from         起始偏移（必须是 size 的整数倍）
     * @param size         本页条数
     * @return 命中文档的商品 id（按 id 倒序）；ES 不可用 / 查询失败返回 {@code null}
     */
    List<Long> searchSyncedProductIds(Long userId, Long maxProductId, String keyword, int from, int size);

    /**
     * 「已同步」+ 关键词的精确计数（与上面的检索同条件）。
     *
     * @return 已同步且命中关键词的商品数；ES 不可用 / 查询失败返回 {@code null}
     */
    Long countSyncedProducts(Long userId, Long maxProductId, String keyword);

    // ==================== ES 采集兜底巡检：ES 侧水位 ====================

    /**
     * ES {@code products} 索引的主键水位：{@code max(id)} 聚合。
     *
     * <p>用于「ES 采集兜底巡检」——与 MySQL 侧 {@code ProductMapper#selectMaxId()} 比对，
     * 差值超阈值即说明 Canal 同步停摆（binlog 被清理导致漏事件时的间接信号）。</p>
     *
     * <p>走 doc_values 的 max 聚合，代价极低，可每 60s 调用；<b>不做 COUNT</b>。</p>
     *
     * @return ES 侧最大 id；ES 不可用 / 查询失败 / 索引为空时返回 {@code null}
     */
    Long maxId();

    /**
     * ES {@code products} 索引的更新时间水位：{@code max(updateTime)} 聚合。
     *
     * <p>仅作为「更新被漏掉」的补充信号；由于 MySQL 侧对应查询
     * （{@code ProductMapper#selectMaxUpdateTime()}）在无索引时会全表扫描，
     * 该信号默认不启用，详见 {@code CanalEsFallbackTask}。</p>
     *
     * @return ES 侧最大 updateTime；ES 不可用 / 查询失败 / 为空时返回 {@code null}
     */
    java.time.LocalDateTime maxUpdateTime();

    // ==================== 批量同步的真实结果 ====================

    /**
     * 一批商品同步到 ES 的真实结果，供 {@link #syncProductsWithResult(List)} 返回。
     *
     * <p><b>不变式</b>：{@code requested = indexed + failed}；
     * {@code failed = failedIds.size() + untrackedFailed}。</p>
     *
     * <p><b>字段口径</b>：
     * <ul>
     *   <li>{@code requested}：本批请求同步的商品数；</li>
     *   <li>{@code indexed}：真正写入 ES 的条数；</li>
     *   <li>{@code failedIds}：未写入 ES 的商品ID（转换失败 + bulk 中单条失败的并集）。
     *       可能含 {@code null} —— 表示这条商品连ID都取不到，纯防御性兜底；</li>
     *   <li>{@code untrackedFailed}：失败文档ID无法反查成商品ID的条数（实际不会出现，
     *       单独计数是为了不破坏 {@code requested = indexed + failed}）；</li>
     *   <li>{@code disabled}：ES 商品索引开关已关闭，本批<b>未执行</b>，既不算成功也不算失败。</li>
     * </ul>
     */
    class SyncResult {

        private final int requested;
        private final Set<Long> failedIds;
        private final int untrackedFailed;
        private final boolean disabled;

        private SyncResult(int requested, Set<Long> failedIds, int untrackedFailed, boolean disabled) {
            this.requested = requested;
            this.failedIds = failedIds == null ? Collections.emptySet() : failedIds;
            this.untrackedFailed = Math.max(untrackedFailed, 0);
            this.disabled = disabled;
        }

        /** 本批已执行：失败数来自 failedIds */
        public static SyncResult of(int requested, Set<Long> failedIds) {
            return of(requested, failedIds, 0);
        }

        /** 本批已执行：额外附带无法反查ID的失败条数 */
        public static SyncResult of(int requested, Set<Long> failedIds, int untrackedFailed) {
            return new SyncResult(requested, failedIds, untrackedFailed, false);
        }

        /** 本批未执行（开关关闭）：不计入任何成功 / 失败 */
        public static SyncResult disabled(int requested) {
            return new SyncResult(requested, Collections.emptySet(), 0, true);
        }

        public int getRequested() {
            return requested;
        }

        public int getIndexed() {
            return disabled ? 0 : requested - getFailed();
        }

        public int getFailed() {
            return disabled ? 0 : failedIds.size() + untrackedFailed;
        }

        public Set<Long> getFailedIds() {
            return failedIds;
        }

        public boolean isDisabled() {
            return disabled;
        }
    }
}
