package com.example.ht.productsync.mapper;

import com.example.ht.product.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * ES 同步统计专用查询。
 *
 * <p>设计原则：<b>绝不整表扫描 sys_product</b>（数 GB / 700 万+ 行的核心大表）。
 * 所有对商品表的查询都必须命中索引，并尽量配合缓存使用。</p>
 *
 * <p><b>商品总数的取数说明（2026-09-18 实测后调整）</b>：</p>
 * <p>原先用 {@code shop_stat} 小表求和，但实测该表存在严重漂移（仅靠增量维护，
 * 而纠偏任务依赖未启用的从库）：</p>
 * <pre>
 *   shop_stat 合计 = 5,760,879     真实值 = 7,676,710    偏低约 190 万（25%）
 *   例：userId=1101  shop_stat=1,560,178  真实值=2,893,406  （+133 万）
 *   且 shop_stat.product_total=0 的店铺中有 1 个实际有商品，导致用户列表漏人
 * </pre>
 * <p>故改为直接按 {@code create_user_id} 精确分组统计，并用 {@code FORCE INDEX}
 * 固定走 {@code idx_user_del_status (create_user_id, deleted, status)} 覆盖索引：</p>
 * <pre>
 *   默认执行计划  19,260 ms
 *   FORCE INDEX   3,805 ms   ← 采用的写法
 * </pre>
 * <p>结果由 Service 层缓存（默认 60 秒），翻页/筛选仍为毫秒级。</p>
 */
@Mapper
public interface EsSyncStatsMapper {

    /**
     * 全平台「每个用户的有效商品数」（精确值）。
     *
     * <p>强制走 {@code idx_user_del_status (create_user_id, deleted, status)} 覆盖索引，
     * 实测约 4.5 秒；不强制时优化器会选择更差的计划（19 秒以上），
     * 普通 {@code COUNT(*)} 更是要 16.7 秒。调用方必须配合缓存使用。</p>
     *
     * <p>用途：</p>
     * <ul>
     *   <li>各用户的「商品总数」；</li>
     *   <li>全平台「一共」= 各行之和；</li>
     *   <li>「未同步」= 一共 − 已同步 − 同步失败。</li>
     * </ul>
     *
     * @return 每行 {userId, cnt}，仅包含有商品的用户
     */
    @Select("SELECT create_user_id AS userId, COUNT(*) AS cnt FROM sys_product "
            + "FORCE INDEX (idx_user_del_status) "
            + "WHERE deleted = 0 "
            + "GROUP BY create_user_id")
    List<Map<String, Object>> selectProductCountByUser();

    /**
     * 指定主键集合中的有效商品数（走主键）。
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM sys_product WHERE deleted = 0 AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    long countProductsByIds(@Param("ids") List<Long> ids);

    /**
     * 商品 id → 归属用户 + 所属分类 + 商品类型（走主键，只返回未删除的）。
     *
     * <p>一次 IN 查询同时支撑三件事，避免对 767 万行的表重复打 IN：</p>
     * <ul>
     *   <li>{@code userId} → 用户列表的「同步失败」列；</li>
     *   <li>{@code categoryId} → 同步失败按大/小分类上卷（客户反馈第 4 条）；</li>
     *   <li>{@code sourceType} → 各商品类型的「同步失败」数，使 未同步 = 总数 − 已同步 − 失败 在类型维度自洽。</li>
     * </ul>
     * 失败 id 已限流为 {@code FAILED_ID_LIMIT}（5000），单次 IN 开销可控。
     */
    @Select("<script>"
            + "SELECT id, create_user_id AS userId, category_id AS categoryId, "
            + "source_type AS sourceType FROM sys_product "
            + "WHERE deleted = 0 AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectProductOwnerPairs(@Param("ids") List<Long> ids);

    /**
     * 同步失败的去重商品 id（走 idx_sync_status，取最近若干条避免极端情况拖垮查询）。
     *
     * @param limit 最多返回条数
     * @param start 统计开始时间（可为 null）
     * @param end   统计结束时间（可为 null）
     */
    @Select("<script>"
            + "SELECT product_id FROM product_sync_record "
            + "WHERE sync_status = 'failed' "
            + "<if test='start != null'> AND sync_time &gt;= #{start} </if>"
            + "<if test='end != null'> AND sync_time &lt;= #{end} </if>"
            + "GROUP BY product_id "
            + "ORDER BY MAX(id) DESC "
            + "LIMIT #{limit}"
            + "</script>")
    List<Long> selectFailedProductIds(@Param("limit") int limit,
                                     @Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end);

    /**
     * 同步记录水位（最后一条同步记录）。
     *
     * <p><b>性能关键：不要写成 {@code MAX(id), MAX(sync_time)}。</b></p>
     * <p>实测（2026-09-18，product_sync_record 约 457 万行）：</p>
     * <pre>
     *   SELECT MAX(id), MAX(sync_time) FROM product_sync_record
     *     → EXPLAIN: type=index, key=idx_service_time, rows=4015459, Extra=Using index
     *     → 3,369 ms   （sync_time 没有单列索引，只能全扫 idx_service_time）
     *
     *   SELECT id, sync_time ... ORDER BY id DESC LIMIT 1
     *     → 159 ms     （沿主键倒序取 1 行，快 21 倍）
     * </pre>
     * <p>语义说明：取「最后写入的一条记录」。{@code id} 自增且写入有序，因此它等价于
     * 「最后一次同步时间」；而 {@code MAX(sync_time)} 只是理论上更严格，
     * 为这 3.2 秒的差距不值得。</p>
     */
    @Select("SELECT id AS maxId, sync_time AS maxSyncTime FROM product_sync_record "
            + "ORDER BY id DESC LIMIT 1")
    Map<String, Object> selectSyncRecordWatermark();

    /**
     * 增量同步记录按 (状态, 类型) 二维分组：一次查询同时产出「状态口径」与「类型口径」，
     * 保证「总数 = 各状态之和 = 各类型之和」同源同快照，根除多条 SQL 之间的竞态
     * （成功/失败/待同步、新增/更新/删除 全部自洽）。
     *
     * <p>走 {@code idx_sync_status} 做有序分组；sync_type 非覆盖列，但仅一次索引区间扫描，
     * 成本低于原先两条独立查询之和。</p>
     *
     * @return 每行 {status, syncType, cnt}
     */
    @Select("<script>"
            + "SELECT sync_status AS status, sync_type AS syncType, COUNT(*) AS cnt FROM product_sync_record "
            + "<where>"
            + "<if test='start != null'> AND sync_time &gt;= #{start} </if>"
            + "<if test='end != null'> AND sync_time &lt;= #{end} </if>"
            + "</where>"
            + "GROUP BY sync_status, sync_type"
            + "</script>")
    List<Map<String, Object>> countSyncRecordsByStatusAndType(@Param("start") LocalDateTime start,
                                                              @Param("end") LocalDateTime end);

    /**
     * 一级分类（大分类）数量。
     *
     * <p><b>口径以 {@code level} 表列为准</b>：{@code parent_id = 0} 既表示一级分类，
     * 也表示「尚未关联一级分类的二级分类」（{@code ProductCategoryServiceImpl#validateCategoryLevel}
     * 明确允许二级分类父 ID 为 0）。因此不能用 {@code parent_id} 反推层级 —— 那会把
     * 「未关联的小分类」错算成大分类（真实库曾出现 2542 条此类错位分类）。</p>
     */
    @Select("SELECT COUNT(*) FROM product_category WHERE level = 1")
    long countLevel1Categories();

    /**
     * 二级分类（小分类）数量，口径同 {@link #countLevel1Categories()}（以 {@code level} 表列为准）。
     */
    @Select("SELECT COUNT(*) FROM product_category WHERE level = 2")
    long countLevel2Categories();

    /**
     * 按商品类型（{@code source_type}）分组统计有效商品数。
     *
     * <p>走新增覆盖索引 {@code idx_deleted_source_type (deleted, source_type)}，
     * 全表覆盖索引扫描（不回表），结果集仅 7 行。{@code typeKey} 为 NULL 的行
     * 由 Service 归一为 {@code -1}（未标记），因此这里不做 IFNULL 以便保持索引有序分组。</p>
     *
     * @return 每行 {typeKey, cnt}
     */
    @Select("SELECT source_type AS typeKey, COUNT(*) AS cnt FROM sys_product "
            + "FORCE INDEX (idx_deleted_source_type) "
            + "WHERE deleted = 0 GROUP BY source_type")
    List<Map<String, Object>> selectProductCountBySourceType();

    /**
     * 按所属分类（{@code category_id}）分组统计有效商品数（仅含已归类商品）。
     *
     * <p>走新增覆盖索引 {@code idx_deleted_category (deleted, category_id)}。
     * 结果行数 = 有商品的分类数，用于分类卡片与分类统计列表的商品数。</p>
     *
     * @return 每行 {categoryId, cnt}
     */
    @Select("SELECT category_id AS categoryId, COUNT(*) AS cnt FROM sys_product "
            + "FORCE INDEX (idx_deleted_category) "
            + "WHERE deleted = 0 AND category_id IS NOT NULL AND category_id > 0 "
            + "GROUP BY category_id")
    List<Map<String, Object>> selectProductCountByCategory();

    /**
     * 未归类（{@code category_id} 为空或 0）的有效商品数。
     */
    @Select("SELECT COUNT(*) FROM sys_product FORCE INDEX (idx_deleted_category) "
            + "WHERE deleted = 0 AND (category_id IS NULL OR category_id = 0)")
    long countUncategorizedProducts();

    /**
     * 每个用户的大/小分类数（用户列表新增列用）。
     *
     * <p>{@code product_category} 为千级小表，直接全表分组即可（毫秒级）。
     * 层级直接取表列 {@code level}（1 大分类 / 2 小分类），不用 {@code parent_id} 反推
     * —— {@code parent_id = 0} 也可能是「未关联的小分类」。</p>
     *
     * @return 每行 {userId, level, cnt}
     */
    @Select("SELECT user_id AS userId, level, COUNT(*) AS cnt FROM product_category GROUP BY user_id, level")
    List<Map<String, Object>> selectCategoryCountByUser();

    /**
     * 全量分类层级映射。分类表体量小（千级），一次取回后由 Service 缓存，
     * 用于把「商品分类分布」与「失败商品分类」上卷到一级分类。
     *
     * <p>层级取表列 {@code level}，不用 {@code parent_id} 反推（理由见
     * {@link #countLevel1Categories()}）。</p>
     *
     * @return 每行 {id, userId, parentId, parentIds, categoryName, level}
     */
    @Select("SELECT id, user_id AS userId, parent_id AS parentId, parent_ids AS parentIds, "
            + "category_name AS categoryName, level "
            + "FROM product_category")
    List<Map<String, Object>> selectAllCategoryBrief();

    /**
     * 分类统计列表分页（{@code product_category} 驱动，仅关联小表 {@code sys_user} 与自身父分类）。
     *
     * <p>刻意<b>不</b>在这条 SQL 里 JOIN {@code sys_product} 聚合：那样每翻一页就要重算一次
     * 700 万行的分组聚合。改为分类行单独查询，商品数/已同步数由 Service 从缓存 Map 里取。</p>
     *
     * @param level   1-大分类、2-小分类（取 {@code level} 表列），null 表示全部
     * @param userId  归属用户，可选
     * @param keyword 分类名模糊匹配，可选
     */
    @Select("<script>"
            + "SELECT c.id AS id, c.category_name AS categoryName, c.user_id AS userId, "
            + "c.parent_id AS parentId, c.parent_ids AS parentIds, "
            + "c.status AS status, c.create_time AS createTime, "
            + "c.level AS level, "
            + "u.nickname AS nickname, u.username AS username, p.category_name AS parentName "
            + "FROM product_category c "
            + "LEFT JOIN sys_user u ON u.id = c.user_id "
            + "LEFT JOIN product_category p ON p.id = c.parent_id "
            + "<where>"
            + "<if test='level != null and level == 1'> AND c.level = 1 </if>"
            + "<if test='level != null and level == 2'> AND c.level = 2 </if>"
            + "<if test='userId != null'> AND c.user_id = #{userId} </if>"
            + "<if test='keyword != null and keyword != \"\"'> AND c.category_name LIKE CONCAT('%', #{keyword}, '%') </if>"
            + "</where>"
            + "ORDER BY c.id DESC "
            + "LIMIT #{offset}, #{size}"
            + "</script>")
    List<Map<String, Object>> selectCategoryPage(@Param("level") Integer level,
                                                 @Param("userId") Long userId,
                                                 @Param("keyword") String keyword,
                                                 @Param("offset") int offset,
                                                 @Param("size") int size);

    /**
     * 分类统计列表总行数，筛选条件与 {@link #selectCategoryPage} 完全一致。
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM product_category c "
            + "<where>"
            + "<if test='level != null and level == 1'> AND c.level = 1 </if>"
            + "<if test='level != null and level == 2'> AND c.level = 2 </if>"
            + "<if test='userId != null'> AND c.user_id = #{userId} </if>"
            + "<if test='keyword != null and keyword != \"\"'> AND c.category_name LIKE CONCAT('%', #{keyword}, '%') </if>"
            + "</where>"
            + "</script>")
    long countCategoryPage(@Param("level") Integer level,
                           @Param("userId") Long userId,
                           @Param("keyword") String keyword);

    // ==================== 小程序端「本人视角」专用查询 ====================

    /**
     * 指定用户的有效商品数（本人统计的分母）：create_user_id + deleted 等值，走 idx_user_del_status
     * 覆盖索引区间扫描，毫秒级；与 {@link #selectProductCountByUser()}（全平台分组，秒级）区分。
     *
     * @param userId 归属用户（必填）
     * @return 该用户未删除的商品数
     */
    @Select("SELECT COUNT(*) FROM sys_product FORCE INDEX (idx_user_del_status) "
            + "WHERE create_user_id = #{userId} AND deleted = 0")
    long countProductsByUser(@Param("userId") Long userId);

    /**
     * 指定用户的大/小分类数（product_category 为千级小表，按 user_id 过滤毫秒级，无需全平台缓存）。
     * 层级取表列 level 而非 parent_id 反推：parent_id=0 既是一级分类也是「未关联一级的二级分类」，反推会错算。
     *
     * @return 单行 {level1, level2}，无数据时两者为 null
     */
    @Select("SELECT "
            + "SUM(CASE WHEN level = 1 THEN 1 ELSE 0 END) AS level1, "
            + "SUM(CASE WHEN level = 2 THEN 1 ELSE 0 END) AS level2 "
            + "FROM product_category WHERE user_id = #{userId}")
    Map<String, Object> countCategoriesByUser(@Param("userId") Long userId);

    /**
     * 指定用户的同步失败商品 id（去重）：先命中小表索引 idx_sync_status（实测仅个位数行），
     * 再按主键回表校验归属用户与未删除，因此不扫 sys_product。
     *
     * @param limit 最多返回条数
     */
    @Select("SELECT r.product_id FROM product_sync_record r "
            + "JOIN sys_product p ON p.id = r.product_id "
            + "WHERE r.sync_status = 'failed' AND p.create_user_id = #{userId} AND p.deleted = 0 "
            + "GROUP BY r.product_id ORDER BY MAX(r.id) DESC LIMIT #{limit}")
    List<Long> selectFailedProductIdsByUser(@Param("userId") Long userId,
                                            @Param("limit") int limit);

    /**
     * 按商品 id <b>批量</b>统计同步明细的类型分布（商品列表「变更事件」列）。
     *
     * <p><b>性能</b>：只查本页商品的 id（{@code IN} 20~100 个），走 {@code idx_product_id}
     * 索引区间扫描，<b>不做全表分组</b>，每页一次。</p>
     *
     * <p><b>口径</b>与卡片区「增量同步」段同源同类型：{@code create-新增 / update-更新 /
     * remove-下架}（见 {@code ProductSyncRecord}）。注意「新增/更新」是写入侧按创建时间窗口
     * 推断的，只有「下架」来自 binlog 的真实删除事件。</p>
     *
     * @param ids 商品 id（非空；调用方保证是本页候选商品）
     * @return 每行 {productId, syncType, cnt}
     */
    @Select("<script>"
            + "SELECT product_id AS productId, sync_type AS syncType, COUNT(*) AS cnt "
            + "FROM product_sync_record WHERE product_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + " GROUP BY product_id, sync_type"
            + "</script>")
    List<Map<String, Object>> countSyncRecordsByProductIds(@Param("ids") List<Long> ids);

    /**
     * 指定用户的全部分类（含父分类名），供「本人分类列表」在内存里做层级筛选/关键字/分页：
     * 分类是「每个用户自己一套」（通常几十条），避免对 sys_product 做逐分类 COUNT。
     *
     * @param userId 归属用户（必填）
     * @return 每行 {id, categoryName, parentId, parentIds, status, createTime, updateTime, level, parentName}
     */
    @Select("SELECT c.id AS id, c.category_name AS categoryName, c.parent_id AS parentId, "
            + "c.parent_ids AS parentIds, "
            + "c.status AS status, c.create_time AS createTime, c.update_time AS updateTime, "
            + "c.level AS level, c.category_icon AS categoryIcon, "
            + "p.category_name AS parentName "
            + "FROM product_category c "
            + "LEFT JOIN product_category p ON p.id = c.parent_id "
            + "WHERE c.user_id = #{userId} ORDER BY c.id DESC")
    List<Map<String, Object>> selectAllCategoriesByUser(@Param("userId") Long userId);

    /**
     * 指定分类集合下的有效商品数（category_id 区间扫描）；调用方只传「当前页用到的分类 id」（含大分类下的小分类）。
     * 刻意不写 FORCE INDEX (idx_deleted_category)：该索引属迁移脚本待执行项，未建时会直接报 SQL 1109；
     * 不强制时优化器自选（已建走覆盖索引，未建回落 idx_category_id，慢但不报错）。
     *
     * @return 每行 {categoryId, cnt}
     */
    @Select("<script>"
            + "SELECT category_id AS categoryId, COUNT(*) AS cnt FROM sys_product "
            + "WHERE deleted = 0 AND category_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + " GROUP BY category_id"
            + "</script>")
    List<Map<String, Object>> countProductsByCategoryIds(@Param("ids") List<Long> ids);

    /**
     * 「按同步状态筛选」候选扫描：只取 id（明细由 {@link #selectOwnedProductsByIds} 回填），游标分页 {@code id < lastId}
     * 替代 OFFSET（避免每批重走前面所有行）。关键字条件与 buildUserProductWrapper 一致；必须 FORCE INDEX
     * (idx_create_user_id)，否则优化器沿主键扫全表；该索引已在生产实证存在，被删除会报 SQL 1109。
     *
     * <p>关键字匹配走 ngram FULLTEXT {@code ft_product_search}（见迁移脚本
     * V20261001_2__sys_product_fulltext_index.sql）；关键字过短（&lt; ngram 长度）时由调用方在入口挡掉，
     * 不会以「无关键字条件」调用（否则会退化成不过滤关键字）。</p>
     *
     * @param userId       归属用户（必填）
     * @param keywordId    关键字为纯数字时的精确商品 id，可为空
     * @param keywordQuery FULLTEXT BOOLEAN MODE 查询串（形如 {@code +mo +ov +ve}），为空表示不走全文检索
     * @param lastId       游标：上一批最后一条 id（首批发 null = 从最新一条开始）
     * @param size         本批条数
     */
    @Select("<script>"
            + "SELECT id FROM sys_product "
            + "<if test='keywordId == null and keywordQuery == null'>FORCE INDEX (idx_create_user_id) </if>"
            + "WHERE deleted = 0 AND create_user_id = #{userId} "
            + "<if test='lastId != null'>AND id &lt; #{lastId} </if>"
            + "<if test='keywordId != null or keywordQuery != null'>"
            + "AND ( "
            + "<if test='keywordId != null'>id = #{keywordId}</if>"
            + "<if test='keywordId != null and keywordQuery != null'> OR </if>"
            + "<if test='keywordQuery != null'>MATCH(name, description) AGAINST (#{keywordQuery} IN BOOLEAN MODE)</if>"
            + " ) "
            + "</if>"
            + "ORDER BY id DESC "
            + "LIMIT #{size}"
            + "</script>")
    List<Long> selectUserProductScanIds(@Param("userId") Long userId,
                                        @Param("keywordId") Long keywordId,
                                        @Param("keywordQuery") String keywordQuery,
                                        @Param("lastId") Long lastId,
                                        @Param("size") int size);

    /**
     * 「单字 / 切不出 ngram」关键字的有界 LIKE 扫描：按 id 倒序 keyset 取一批「本人未删除」商品，
     * 只带 LIKE 匹配所需的两列（{@code name / description}）。
     *
     * <p><b>刻意不在 SQL 里写 LIKE</b>：{@code LIKE '%x%'} 会让 {@code LIMIT} 被架空 —— 命中稀少时
     * MySQL 必须一直读到该用户全部商品才有结果可返回（大卖家即秒级~十秒级），Java 侧的时间预算
     * 拦不住单条 SQL。这里每批固定读 {@code size} 行（索引区间扫描 + 主键回表），包含匹配由调用方
     * 在内存里完成，因此单次请求的读行数上限完全由调用方「批次上限 × 批大小」决定。</p>
     *
     * <p>必须 FORCE INDEX (idx_create_user_id)：不强制时优化器会沿主键扫全表再过滤
     * {@code create_user_id}，成本随库大小增长；该索引已在生产实证存在，被删除会报 SQL 1109。</p>
     *
     * @param userId 归属用户（必填）
     * @param lastId 游标：上一批最后一条 id（首批发 null = 从最新一条开始）
     * @param size   本批条数
     */
    @Select("<script>"
            + "SELECT id, name, description FROM sys_product FORCE INDEX (idx_create_user_id) "
            + "WHERE create_user_id = #{userId} AND deleted = 0 "
            + "<if test='lastId != null'>AND id &lt; #{lastId} </if>"
            + "ORDER BY id DESC LIMIT #{size}"
            + "</script>")
    List<Product> selectUserProductScanRowsForLike(@Param("userId") Long userId,
                                                   @Param("lastId") Long lastId,
                                                   @Param("size") int size);

    /**
     * 本人关键字全文检索（ngram {@code ft_product_search}），**强制走 {@code idx_create_user_id}**
     * 并带执行时间上限。
     *
     * <p><b>为什么必须强制索引</b>：不强制时优化器会用全文索引当驱动表 —— 先把「<b>全局</b>命中该关键字」
     * 的文档 id 列出来，再按 {@code create_user_id} 过滤。常见词全局命中数百万行，而属于某个卖家的只占
     * 极小一部分，于是为了凑满一页要把成千上万条别人的商品取回来再丢掉，实测极慢（这也是「2 个字以上
     * 搜索很慢、单字反而很快 —— 单字根本不碰全文索引」的根因）。强制索引后变成「只在该卖家自己的 id 段里
     * 倒序取，边取边用全文索引判断是否命中」，命中常见词时几行就能凑满一页。
     * 索引已在生产实证存在，被删除会报 SQL 1109。</p>
     *
     * <p><b>800ms 上限是兜底</b>：万一某关键字在该卖家商品里几乎不命中，这条查询要扫完他全部商品才结束。
     * 超时由 MySQL 中断并抛错（ER_QUERY_TIMEOUT），调用方据此降级为「有界窗口扫描」并如实标注结果不完整，
     * 绝不让请求线程长时间占着数据库。</p>
     *
     * @param userId  归属用户（必填）
     * @param keyword FULLTEXT BOOLEAN MODE 查询串（形如 {@code +mo +ov +ve}，见 {@code toFulltextQuery}）
     * @param cap     最多返回条数
     * @return 命中商品 id（按 id 倒序）
     */
    @Select("SELECT /*+ MAX_EXECUTION_TIME(800) */ id FROM sys_product "
            + "FORCE INDEX (idx_create_user_id) "
            + "WHERE deleted = 0 AND create_user_id = #{userId} "
            + "AND MATCH(name, description) AGAINST (#{keyword} IN BOOLEAN MODE) "
            + "ORDER BY id DESC LIMIT #{cap}")
    List<Long> selectUserKeywordProductIds(@Param("userId") Long userId,
                                           @Param("keyword") String keyword,
                                           @Param("cap") int cap);

    /**
     * 按 id 批量取「属于该用户且未删除」的商品（主键查询），供「未同步」筛选确定最终页后回填明细。
     * 返回行数可能少于入参：调用方需按实际返回判断，并按入参 id 顺序重排。
     *
     * @param userId 归属用户
     * @param ids    ES 给出的商品 id
     * @return 命中且未删除的商品；顺序不保证，调用方需按入参 id 顺序重排
     */
    @Select("<script>"
            + "SELECT * FROM sys_product WHERE create_user_id = #{userId} AND deleted = 0 AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Product> selectOwnedProductsByIds(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    /**
     * 按 id 批量取「属于该用户且未删除」的商品 id（只取 id，不碰大列），供「已同步」列表剔除 ES 残留文档：
     * ES 里可能有业务库已删除的文档（delete 事件丢失，实测存在并会占满分页前几页），不剔除会让列表出现点不开的商品。
     *
     * @param userId 归属用户
     * @param ids    ES 给出的商品 id
     * @return 命中的商品 id；顺序不保证
     */
    @Select("<script>"
            + "SELECT id FROM sys_product WHERE create_user_id = #{userId} AND deleted = 0 AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Long> selectOwnedProductIdsByIds(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    /**
     * 「默认态」分页（无关键字、无状态筛选）：FORCE INDEX (idx_create_user_id)，把扫描限定在该卖家自己的 id 段。
     * 不写提示时优化器沿主键扫全表，成本随 offset 增长（LIMIT 0,10 rows=25 → LIMIT 5000,10 rows=12706）；
     * 只管默认态（关键字/失败筛选的最优计划不是本索引）；索引已在生产实证存在，删除会报 SQL 1109。
     *
     * @param userId 归属用户（必填）
     * @param offset 跳过条数（{@code (page - 1) * size}）
     * @param size   本页条数
     * @return 该用户未删除的商品（按 id 倒序）
     */
    @Select("SELECT * FROM sys_product FORCE INDEX (idx_create_user_id) "
            + "WHERE deleted = 0 AND create_user_id = #{userId} "
            + "ORDER BY id DESC LIMIT #{offset}, #{size}")
    List<Product> selectUserProductPage(@Param("userId") Long userId,
                                        @Param("offset") int offset,
                                        @Param("size") int size);

    /**
     * 关键字全文候选（有界）：只取 id，按全文命中顺序（不加 ORDER BY，命中满 {@code cap} 条即停），
     * 供管理端商品列表在「高频词命中数百万」时仍能快速返回（排序与分页由调用方在内存完成）。
     *
     * @param cap 候选上限（避免高频词全量扫描/排序拖垮查询）
     */
    @Select("<script>"
            + "SELECT id FROM sys_product WHERE deleted = 0 "
            + "<if test='userId != null'>AND create_user_id = #{userId} </if>"
            + "<if test='sourceType != null'>AND source_type = #{sourceType} </if>"
            + "<if test='start != null'>AND create_time &gt;= #{start} </if>"
            + "<if test='end != null'>AND create_time &lt;= #{end} </if>"
            + "AND MATCH(name, description) AGAINST (#{keyword} IN BOOLEAN MODE) "
            + "LIMIT #{cap}"
            + "</script>")
    List<Long> selectKeywordProductIds(@Param("userId") Long userId,
                                       @Param("sourceType") Integer sourceType,
                                       @Param("start") LocalDateTime start,
                                       @Param("end") LocalDateTime end,
                                       @Param("keyword") String keyword,
                                       @Param("cap") int cap);
}
