package com.example.ht.productsync.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.product.document.ProductCategoryDocument;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductCategoryEsService;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.productsync.entity.ProductSyncRecord;
import com.example.ht.productsync.mapper.EsSyncStatsMapper;
import com.example.ht.productsync.service.EsSyncStatsService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shopstat.entity.ShopStat;
import com.example.ht.shopstat.es.ShopStatViewElasticsearchService;
import com.example.ht.shopstat.mapper.ShopStatMapper;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserFollowMapper;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.util.UserAvatarResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.IdsQueryBuilder;
import org.elasticsearch.index.query.QueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.core.AggregationsContainer;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.FetchSourceFilter;
import org.springframework.data.elasticsearch.core.query.NativeSearchQuery;
import org.springframework.data.elasticsearch.core.query.NativeSearchQueryBuilder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.PreDestroy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * ES 同步统计实现。
 *
 * <p><b>性能红线</b>：绝不整表扫描 sys_product（数 GB 级核心大表）。所有商品侧查询
 * 必须走 {@code create_user_id} / {@code source_type} / {@code category_id} 索引或主键 IN；
 * 全平台各维度总数走覆盖索引的精确分组统计（带 60 秒进程内缓存）。</p>
 *
 * <p><b>双口径</b>：</p>
 * <ul>
 *   <li>全量（DB 分母 + ES 分子）→ 合成 {@link Snapshot} 内存快照，过期后
 *       「先返回旧快照 + 后台异步重算」（stale-while-revalidate），请求不会被分组统计阻塞；</li>
 *   <li>增量（{@code product_sync_record}）→ 随同一份 {@link StatsCache} 缓存。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EsSyncStatsServiceImpl implements EsSyncStatsService {

    /**
     * 「增量同步」区块开关（{@code feature.es-sync-stats.incremental-enabled}）。
     *
     * <p>关闭时：不产出该区块，也不再对 {@code product_sync_record} 发起全表分组查询
     * （仍保留走索引的失败明细与水位查询，二者属于「同步失败」卡片与水位条，代价毫秒级）。
     * 关闭原因见 {@code application.yml} —— 该表已达 5715 万行且无归档/分区，
     * 「状态 × 类型」二维分组在全表上必然撞 {@code default-statement-timeout}(30s)，
     * 属于已知不可用数据源；开着只会让每次重算白等 30 秒。</p>
     */
    @Value("${feature.es-sync-stats.incremental-enabled:false}")
    private boolean incrementalEnabled;

    /** 失败商品 id 单次上限，避免极端情况下拖垮查询 */
    private static final int FAILED_ID_LIMIT = 5000;
    /** ES terms 聚合桶上限（用户数/类型基数都远小于此） */
    private static final int ES_TERMS_SIZE = 5000;
    /**
     * 分类 terms 聚合桶上限。
     *
     * <p>分类基数远大于用户数（每个用户都有自己的分类），因此单独放宽；若返回桶数达到上限，
     * 说明聚合被截断，会在 {@code categoryStats.estimated} 上标记，前端展示「估算值」提示。</p>
     */
    private static final int ES_CATEGORY_TERMS_SIZE = 20000;
    /**
     * 指标缓存有效期。
     *
     * <p>「各维度商品数」都是精确分组查询（数秒级），必须缓存；其余指标同样缓存，
     * 使翻页/筛选保持毫秒级响应。</p>
     */
    private static final long USER_METRICS_TTL_MILLIS = 60_000L;
    /**
     * 增量口径（{@code product_sync_record}）缓存有效期。
     *
     * <p>刻意比全量快照短：增量块原先嵌在全量快照里，会跟着 60 秒缓存走，
     * 导致页面标着「实时」却最多滞后 1 分钟。现在拆成独立缓存后，「刷新」拿到的
     * 基本是当场值（最多 30 秒前），而 DB 开销仍封顶为「每 30 秒最多一次」，
     * 不随刷新频率放大（二维分组要在 {@code product_sync_record} 全表上做，代价极高）。</p>
     */
    private static final long INCREMENTAL_TTL_MILLIS = 30_000L;

    /**
     * 增量口径聚合失败后的退避缓存时长。
     *
     * <p>{@code product_sync_record} 只增不减（无归档、无分区），「状态 × 类型」二维分组必须在全表上做，
     * 表越大越慢，最终必然撞上 {@code default-statement-timeout}(30s) 被数据库中断（实测已达 5715 万行）。
     * 失败时按此 TTL 缓存「暂不可用」条目：既避免每个请求都在请求线程上重跑一次 30 秒的全表扫描，
     * 也避免后台刷新任务被无限重试淹没。</p>
     */
    private static final long INCREMENTAL_BACKOFF_MILLIS = 5 * 60_000L;

    /**
     * 分类索引存在性（{@code product_category} 索引）缓存有效期。
     *
     * <p>取数方式是「以数据库全部分类清单（千级 id）为输入做一次 {@code _mget}」，
     * 在 ES 被 Canal 洪水拖慢时实测 11~22 秒，单次就占重算总耗时的三分之二
     * （稳定态 16 秒里它占 11 秒）。而分类索引变化极慢，没有每 60 秒重查的必要，
     * 因此单独给一个更长的 TTL 把这份代价摊薄。</p>
     */
    private static final long CATEGORY_ES_TTL_MILLIS = 5 * 60_000L;

    /** 本人商品总数（countProductsByUser）缓存有效期：≤10s，只吸收「概览与列表并行取数」的重复，
     *  不为降低时效性——页面未展示统计时间、也未承诺实时，下拉刷新在该窗口内可能拿到同值（预期行为）。 */
    private static final long USER_PRODUCT_COUNT_TTL_MILLIS = 10_000L;

    /** 本人商品总数缓存条目上限（兜底）：key 是 userId，正常量级远小于此；
     *  仅在超限时清理过期条目，避免长期运行内存无界增长。 */
    private static final int USER_PRODUCT_COUNT_CACHE_MAX = 2000;

    /** 本人分类列表基础数据缓存有效期：30s，吸收翻页/切筛选的重复重算（含扫 product_sync_record 大表）。 */
    private static final long USER_CATEGORY_TTL_MILLIS = 30_000L;

    /** 本人分类列表缓存条目上限（兜底）：key 是 userId，正常量级远小于此。 */
    private static final int USER_CATEGORY_CACHE_MAX = 2000;

    /**
     * 本人「同步失败商品 id 集合」缓存有效期：30s。
     *
     * <p>这份取数是「查失败记录 + 一次 ES ids 存在性剔除」，而「全部 / 已同步 + 关键字」这类请求
     * 并不需要它；关键字又是逐字输入、每次输入都会重查，不缓存等于每敲一个字白付一次 DB + ES。
     * 失败状态本身滞后于同步流水（还要等 Canal 写 ES），不承诺实时，30s 与分类列表缓存同一量级。</p>
     */
    private static final long USER_FAILED_IDS_TTL_MILLIS = 30_000L;

    /** 本人「同步失败商品 id 集合」缓存条目上限（兜底）：key 是 userId，正常量级远小于此。 */
    private static final int USER_FAILED_IDS_CACHE_MAX = 2000;

    /** 冷启动时请求线程等重算发布结果的上限（毫秒）：只是兜底，重算一发布或一收尾就退出。 */
    private static final long COLD_REBUILD_WAIT_MILLIS = 60_000L;

    /** 上面那个等待的轮询粒度（毫秒）。 */
    private static final long COLD_REBUILD_POLL_MILLIS = 200L;

    /**
     * 商品列表按同步状态筛选时，最多向后扫描的批次数。
     *
     * <p>每批 {@link #SCAN_BATCH_SIZE} 条（DB 索引分页 + ES ids 批量验证各一次）；
     * 实际退出取「批次上限」与 {@link #MAX_SCAN_MILLIS} 的<b>先到者</b>，
     * 候选集已被 create_user_id 限定，扫描成本只与该用户商品量相关。</p>
     *
     * <p><b>为什么原来的 20 批不够</b>：这个筛选本质是「抽样验证」——DB 无法表达
     * 「不在 ES 中」，只能扫一批、拿 id 去 ES 验一批。窗口内一条没命中就返回 0 条，
     * 极易被读成「真的没有未同步商品」（实测有账号 59 万件商品、49 万未同步，
     * 窗口只有 1 万条时会一无所获）。放大窗口只能降低误判概率、不能根除，
     * 因此同时返回 {@code truncated} 标记，由前端如实提示「只扫描了部分商品」。</p>
     */
    private static final int MAX_SCAN_PAGES = 60;

    /** 同步状态筛选扫描的每批条数：比页面 size 大得多，减少 DB/ES 往返次数 */
    private static final int SCAN_BATCH_SIZE = 500;

    /** 商品列表每页最大条数（前端只提供 20/50/100，这里是防御性上限，避免 size 被放大成一次拉全表）。 */
    private static final int MAX_PAGE_SIZE = 100;

    /**
     * 商品列表可翻页的最大 offset（= 最多能翻到「前多少条」）。超出的一律<b>不查库</b>，直接返回空页。
     *
     * <p><b>为什么需要</b>：{@code LIMIT offset, N} 的代价随 offset 线性增长 —— MySQL 必须扫过并丢弃
     * 前面所有行。实测在 700 万行的 {@code sys_product} 上跳「第 23 万页」（{@code LIMIT 460 万, 20}）
     * 会把请求拖到不可用，而那一页本身早已超出数据总量。两种情形（越界页 / 合法深页）由这一个上限拦住。</p>
     *
     * <p><b>为什么按条数而不是页数卡</b>：每页条数可切（20/50/100）。若按「最多 N 页」限制，
     * 切到 100 条/页时实际 offset 会放大 5 倍，防护直接失效。界面上的「前 N 页」由前端按当前
     * 页大小换算，仅用于展示。</p>
     *
     * <p><b>为什么取 2 万</b>：{@code LIMIT 2 万, 20} 走索引约十几毫秒；每页 20 条时 2 万条 = 1000 页，
     * 对「运维靠筛选排查」的列表已远超实用范围。超出后由前端提示改用筛选缩小范围。</p>
     */
    private static final int MAX_LIST_OFFSET = 20_000;

    /** 同步状态筛选扫描的时间预算（毫秒）：与批次上限先到者为准，避免超大账号把请求拖长 */
    private static final long MAX_SCAN_MILLIS = 1500L;

    /** ES {@code from + size} 窗口上限（index.max_result_window 默认 1 万）：「已同步」列表由 ES 直接分页，
     *  超出该上限时 ES 会直接报错，因此超限不发查询、按「截断」返回空页，由前端提示结果不完整。 */
    private static final int ES_MAX_RESULT_WINDOW = 10_000;

    /**
     * ES 首次调用失败后的熔断时长。
     *
     * <p>ES 不可用时（如被网关拦截返回 403），概览接口会连发多次必然失败的请求，
     * 每次都带 TLS 握手开销，且把日志刷满。熔断后这段时间内直接跳过 ES 调用。</p>
     */
    private static final long ES_COOLDOWN_MILLIS = 30_000L;

    /** 商品类型：DB {@code source_type} 为 NULL（历史商品未回填）时的内部键 */
    private static final int TYPE_UNMARKED = -1;

    /**
     * 商品类型展示顺序与文案。
     *
     * <p>5 =「手动发布」为本次新增（客户反馈第 9 条「发布商品为什么标记个采集」）：
     * 发布接口原先把 null 兜底成 0，与 URL 采集同值，导致手动发布的商品被标成「采集」。</p>
     */
    private static final Map<Integer, String> TYPE_NAMES = new LinkedHashMap<>();

    static {
        TYPE_NAMES.put(0, "采集");
        TYPE_NAMES.put(1, "搬家");
        TYPE_NAMES.put(2, "一键转存");
        TYPE_NAMES.put(3, "批量转存");
        TYPE_NAMES.put(4, "自动转存");
        TYPE_NAMES.put(5, "手动发布");
        TYPE_NAMES.put(TYPE_UNMARKED, "未标记");
    }

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_ONLY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final EsSyncStatsMapper statsMapper;
    private final UserMapper userMapper;
    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ElasticsearchOperations elasticsearchOperations;
    private final ElasticsearchConfig elasticsearchConfig;
    /** 「用户经营总览」用：经营指标（今日上新 / 粉丝）的 ES 预聚合来源 */
    private final ShopStatViewElasticsearchService shopStatViewEsService;
    /** 「用户经营总览」用：我的关注（ES 无该字段）+ 粉丝兜底 */
    private final UserFollowMapper userFollowMapper;
    /** 「用户经营总览」用：人气（与小程序 /user/shop/visit-count 同口径：ES shop_stat_view + Redis 未落库增量） */
    private final ShopStatService shopStatService;
    /** 「用户经营总览」用：ES 未命中时的兜底（shop_info.uk_user_id） */
    private final ShopInfoMapper shopInfoMapper;
    /** 「用户经营总览」用：ES 未命中时的兜底（shop_stat 主键批量读） */
    private final ShopStatMapper shopStatMapper;
    /** 「用户列表 / 用户经营总览」用：当页用户头像 URL 批量解析 */
    private final UserAvatarResolver userAvatarResolver;
    /** 商品多图展示（与 vector-sync 列表同一口径）：image_doc_ids → sys_doc 访问地址解析 */
    private final SysDocService sysDocService;
    /** 「已同步」总数与列表用：完全走 ES（判定「在不在索引里」ES 是唯一来源） */
    private final ProductEsService productEsService;
    /** 分类列表用：查 product_category 索引判定分类是否已同步 */
    private final ProductCategoryEsService categoryEsService;
    /**
     * 读商品文档元数据（{@code _version} / {@code updateTime}）用的底层 ES 客户端。
     *
     * <p>用 {@link ObjectProvider} 只为容错：万一运行环境未装配该 Bean，取值降级为「-」，
     * 而不是让应用启动失败。</p>
     */
    private final ObjectProvider<RestHighLevelClient> restHighLevelClientProvider;

    /** 各用户精确商品数缓存（约 4.5 秒的精确分组查询结果，独立做 stale-while-revalidate） */
    private volatile Map<Long, Long> totalByUserCache;

    /** {@link #totalByUserCache} 的写入时间戳 */
    private volatile long totalByUserCachedAt;

    /** 本人商品总数缓存（key = userId），条目本身兼作「同一 userId 的单飞锁」：
     *  概览与商品列表在挂载/下拉刷新时并行发起且参数相同，这条 COUNT 成本 ∝ 本人商品量，
     *  按 userId 分别加锁后同一次访问只查一次库，不同卖家之间也不互相阻塞。 */
    private final Map<Long, UserProductCountEntry> userProductCountCache = new ConcurrentHashMap<>();

    /** 本人分类列表基础数据缓存（分类行 + 分类在 ES 里的存在性），按 userId，单飞锁 + TTL。 */
    private final Map<Long, UserCategoryData> userCategoryCache = new ConcurrentHashMap<>();

    /** 本人「同步失败商品 id 集合」缓存（按 userId，单飞锁 + TTL）：商品列表每次请求都要用到它，
     *  不缓存会让「逐字输入关键字」的每一次请求都白付一次失败记录查询 + 一次 ES 存在性剔除。 */
    private final Map<Long, UserFailedIdsEntry> userFailedIdsCache = new ConcurrentHashMap<>();

    /** 全量维度指标缓存（类型/分类/失败/增量记录） */
    private volatile StatsCache statsCache;

    /** 全量统计快照（客户反馈：「在根据下方统计做个全量统计 你可以理解是个快照」） */
    private volatile Snapshot fullSnapshot;

    /** 增量口径缓存（独立于全量快照，TTL 更短，保证「刷新」拿到近实时值） */
    private volatile IncrementalCache incrementalCache;

    /** 分类索引存在性缓存（独立长 TTL + SWR：这是一次千级 id 的 _mget，单次就能占重算耗时的三分之二） */
    private volatile CategoryEsCache categoryEsCache;

    /**
     * 缓存后台刷新执行器（单线程，守护线程，不阻塞应用退出）。
     *
     * <p><b>刻意保持单线程</b>：这里的每项重算都会巡查同一张大表（各用户商品数那条覆盖索引全扫
     * 约 4.5 秒）。给多线程会让「快照后台任务内联刷新」与「各缓存自己的异步刷新」并行命中同一条
     * 语句，等于把一次生产库重扫变成两次并发重扫 —— 违背了本模块「绝不给核心大表叠加压力」的红线。
     * 单线程下它们顺次执行，代价只是延后数秒，且每条缓存仍有自己的单飞标记，不会重复排队。</p>
     */
    private final ExecutorService cacheRefreshExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "es-sync-stats-cache");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * 后台刷新的自保护上限。
     *
     * <p>单飞标记是在任务跑完后才复位的。若某次后台重算卡死（如 DB 无 socket 超时、
     * ES 连接挂住不返回），标记会一直是 {@code true}，之后所有刷新都被静默跳过 ——
     * 结果就是「全量统计永远停在某个值不再变化」，且日志里连重算记录都没有，极难排查。
     * 超过该阈值时强制复位标记，让下一次请求能重新触发刷新。</p>
     */
    private static final long REFRESH_WATCHDOG_MILLIS = 10 * 60 * 1000L;

    /** 后台刷新句柄（单飞标记 + 本次开始时间戳），见 {@link #refreshAsync}。 */
    private static final class RefreshGuard {
        private final AtomicBoolean refreshing = new AtomicBoolean(false);
        private final AtomicLong startedAt = new AtomicLong(0L);
    }

    private final RefreshGuard totalByUserGuard = new RefreshGuard();

    private final RefreshGuard statsGuard = new RefreshGuard();

    private final RefreshGuard snapshotGuard = new RefreshGuard();

    private final RefreshGuard incrementalGuard = new RefreshGuard();

    private final RefreshGuard categoryEsGuard = new RefreshGuard();

    /**
     * 各缓存的版本号：任何<b>同步写入</b>（冷启动首次构建 / 「生成快照」强制刷新）都会 +1。
     *
     * <p>用途：后台异步重算耗时数秒，它算出的数据其实属于「提交时刻」。若期间发生了一次
     * 强制刷新，后台那份就是<b>过期数据</b>，直接写回会把用户刚点「刷新」看到的新数字又覆盖成旧值
     * （现象：刷新后数字变了，几秒后自己又跳回去）。提交前记录版本号，写回时比对，
     * 不一致就丢弃这次后台结果。</p>
     */
    private final AtomicLong totalByUserVersion = new AtomicLong(0L);
    private final AtomicLong statsVersion = new AtomicLong(0L);
    private final AtomicLong snapshotVersion = new AtomicLong(0L);
    private final AtomicLong incrementalVersion = new AtomicLong(0L);
    private final AtomicLong categoryEsVersion = new AtomicLong(0L);

    /** 冷启动单飞锁：防止并行请求同时查这条 4.5 秒的语句（缓存击穿） */
    private final Object totalByUserLock = new Object();

    /** 维度指标重算单飞锁 */
    private final Object statsLock = new Object();

    /** 全量快照重算单飞锁 */
    private final Object snapshotLock = new Object();

    /** 增量口径重算单飞锁 */
    private final Object incrementalLock = new Object();

    /** 分类索引存在性重算单飞锁 */
    private final Object categoryEsLock = new Object();

    /** ES 熔断截止时间戳（毫秒），未熔断时为 0 */
    private volatile long esCooldownUntil = 0L;

    // ==================== 全量重算（异步） ====================

    /**
     * 「刷新」重算专用单线程池。刻意不复用 {@link #cacheRefreshExecutor}：一次重算要数秒到数十秒，
     * 占住旧池会把各缓存的过期重算堵在队列里。
     */
    private final ExecutorService snapshotRefreshExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "es-sync-stats-force-refresh");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * 快照完成序号：只在重算成功写回 {@link #fullSnapshot} 后 +1，是唯一对外的完成序号
     * （前端轮询到 {@code snapshotSeq >= pendingTargetSeq} 才算刷新达成）；与只用于「作废在飞任务」的
     * {@link #snapshotVersion} 不能混用。
     */
    private final AtomicLong snapshotSeq = new AtomicLong(0L);

    /** 当前正在跑的重算任务承诺要达成的 {@link #snapshotSeq}；0 = 没有任务在跑。 */
    private volatile long pendingTargetSeq = 0L;

    /** 是否有重算任务尚未收尾（成功或失败都算收尾）。 */
    private volatile boolean snapshotComputing = false;

    /**
     * 商品表侧「慢层」：类型/分类分母与未归类（3 条 767 万行覆盖索引扫描）。
     * 变化极慢但最贵，独立成 60 秒 SWR 缓存后「刷新」不必再重扫。
     */
    private static final class SlowDims {
        private final long cachedAt;
        private final Map<Integer, Long> totalByType;
        private final Map<Long, Long> totalByCategory;
        private final long uncategorizedProducts;

        private SlowDims(long cachedAt, Map<Integer, Long> totalByType,
                         Map<Long, Long> totalByCategory, long uncategorizedProducts) {
            this.cachedAt = cachedAt;
            this.totalByType = totalByType;
            this.totalByCategory = totalByCategory;
            this.uncategorizedProducts = uncategorizedProducts;
        }
    }

    /** 慢层缓存（60 秒 SWR，独立于「刷新」） */
    private volatile SlowDims slowDimsCache;
    private final RefreshGuard slowDimsGuard = new RefreshGuard();
    private final Object slowDimsLock = new Object();
    private final AtomicLong slowDimsVersion = new AtomicLong(0L);

    /**
     * 标识「当前线程就是重算任务自身」：loadStats / loadTotalByUser 等待重算发布结果时必须跳过它，
     * 否则冷启动时那两个缓存只有它自己能填，任务会「自己等自己」直到等待上限（曾导致刷新总是超时）。
     */
    private final ThreadLocal<Boolean> recomputeThread = new ThreadLocal<>();

    /** 当前线程是否是重算任务自身（自等保护，见 {@link #recomputeThread}）。 */
    private boolean isRecomputeThread() {
        return Boolean.TRUE.equals(recomputeThread.get());
    }

    // ==================== 概览 ====================

    @Override
    public Map<String, Object> overview(String dateType, String startDate, String endDate, String mode) {
        long start = System.currentTimeMillis();
        try {
            TimeRange range = resolveTimeRange(dateType, startDate, endDate);
            boolean wantFull = !"incremental".equalsIgnoreCase(mode);
            boolean wantIncremental = !"full".equalsIgnoreCase(mode);

            if (wantFull) {
                // 先读完成序号、再读快照：若重算正好写在两者之间，只会表现为「旧序号 + 新快照」
                // （前端多轮询一次即可），不会出现「序号达成但数字还是旧的」
                long seqAtRead = snapshotSeq.get();
                Snapshot snapshot = loadFullSnapshot(range);
                if (snapshot == null) {
                    // 还没有可信快照（冷启动 / 时间段刚切换）：只回状态让前端轮询，不干等也不返回一串 0
                    return buildComputingPayload(wantIncremental, seqAtRead);
                }
                Map<String, Object> payload = snapshot.payload;
                Map<String, Object> out = new LinkedHashMap<>(payload);
                out.put("mode", wantIncremental ? "all" : "full");
                out.put("incrementalEnabled", incrementalEnabled);
                if (wantIncremental && incrementalEnabled) {
                    // 增量块有自己的 30 秒缓存、独立于全量快照。这里重新取一次，
                    // 避免快照已缓存 50 秒时增量数据也跟着滞后 50 秒（区块文案承诺「近实时」）。
                    out.put("incremental", buildIncrementalBlock(range));
                } else {
                    out.remove("incremental");
                }
                putRecomputeStatus(out, seqAtRead);
                return out;
            }

            // 仅增量：只跑 product_sync_record 侧统计，供「Canal 增量分别测试」使用
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("esAvailable", esUsable());
            out.put("mode", "incremental");
            out.put("incrementalEnabled", incrementalEnabled);
            out.put("snapshotAt", null);
            if (!incrementalEnabled) {
                // 该区块已由开关整体关闭：直接回状态，绝不发起 product_sync_record 的全表聚合
                return out;
            }
            Map<String, Object> incremental = buildIncrementalBlock(range);
            out.put("incremental", incremental);
            out.put("consistency", wrapChecks(buildIncrementalChecks(incremental)));
            out.put("watermark", buildWatermark());
            return out;
        } finally {
            log.info("[es-sync-stats] overview 返回 cost={}ms", System.currentTimeMillis() - start);
        }
    }

    /**
     * 提交一次重算并立刻返回回执：真正的计算跑在 {@link #snapshotRefreshExecutor} 上，
     * 前端凭 {@code pendingTargetSeq} 轮询 {@code /overview} 直到 {@code snapshotSeq} 达成。
     */
    @Override
    public Map<String, Object> refreshSnapshot(String dateType, String startDate, String endDate) {
        TimeRange range = resolveTimeRange(dateType, startDate, endDate);
        return submitFullRecompute(range);
    }

    /**
     * 启动预热：应用就绪后在后台先算一次，把「首次访问要付的十几秒」提前到用户访问之前。
     * 用 {@link ApplicationReadyEvent} 而非 {@code @PostConstruct}，不拖慢启动、不占请求线程。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUpCachesOnStartup() {
        try {
            Map<String, Object> receipt = submitFullRecompute(resolveTimeRange(null, null, null));
            log.info("[es-sync-stats] 启动预热已提交（后台重算，不阻塞启动）targetSeq={}",
                    receipt.get("pendingTargetSeq"));
        } catch (Exception e) {
            log.warn("[es-sync-stats] 启动预热提交失败，首次访问将走冷启动", e);
        }
    }

    // ==================== 用户列表 ====================

    @Override
    public Map<String, Object> users(int page, int size, String keyword, String status,
                                     String dateType, String startDate, String endDate) {
        long start = System.currentTimeMillis();
        try {
            TimeRange range = resolveTimeRange(dateType, startDate, endDate);
            StatsCache stats = loadStats(range);
            List<UserBaseRow> rows = loadUserRows(stats, keyword, status);
            List<UserBaseRow> pageRows = pageSlice(rows, page, size);
            Map<Long, String> avatarUrls = loadAvatarUrls(pageRows);

            List<Map<String, Object>> result = new ArrayList<>();
            for (UserBaseRow row : pageRows) {
                result.add(toUserRow(row, avatarUrls));
            }

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("records", result);
            data.put("items", result);
            data.put("total", rows.size());
            data.put("esAvailable", stats.esAvailable);
            // 分类索引是否可用：false 时行内「大/小分类已同步」为 null，前端统一显示「-」
            data.put("categoryEsAvailable", stats.categoryEsAvailable);
            return data;
        } finally {
            log.info("[es-sync-stats] users 返回 cost={}ms", System.currentTimeMillis() - start);
        }
    }

    // ==================== 用户经营总览（经营指标 + ES 情况） ====================

    /**
     * 用户经营总览：在「用户列表」的基础上，按用户追加经营指标。
     *
     * <p>每行 = 用户标识 + 今日上新 / 一共 / 我的关注 / 我的粉丝 / 人气统计 + ES 情况（已同步 / 未同步 / 失败 / 状态）。</p>
     *
     * <p><b>性能模型</b>：商品侧指标（一共 / 已同步 / 未同步 / 失败 / 大小分类数）完全复用
     * {@link StatsCache}（60 秒缓存 + stale-while-revalidate + 单飞锁），不新增商品侧查询；
     * 经营指标只对<b>当前页</b>的 userIds 批量补齐 —— 常态 3 批（ES {@code _mget} + 关注 + 人气），
     * 存在 ES 未命中用户时再加 3 批兜底（{@code shop_info} + {@code shop_stat} + 粉丝），
     * 即每页最多 6 条批量语句，**禁止按用户循环单查**。</p>
     *
     * <p><b>不支持按经营指标排序</b>（已与需求方确认）：人气的分母是 {@code shop_info} 全表、
     * 关注/粉丝是全表聚合，要排序必须先全量拉取，与「当页补数」的性能模型冲突。
     * 排序沿用「用户列表」的既有规则（失败 → 未同步 → 一共 → 用户ID）。</p>
     */
    @Override
    public Map<String, Object> usersOverview(int page, int size, String keyword, String status,
                                             String dateType, String startDate, String endDate) {
        TimeRange range = resolveTimeRange(dateType, startDate, endDate);
        StatsCache stats = loadStats(range);
        List<UserBaseRow> rows = loadUserRows(stats, keyword, status);
        List<UserBaseRow> pageRows = pageSlice(rows, page, size);

        long start = System.currentTimeMillis();
        List<Long> userIds = new ArrayList<>(pageRows.size());
        for (UserBaseRow row : pageRows) {
            userIds.add(row.user.getId());
        }
        BusinessMetrics metrics = loadBusinessMetrics(userIds);
        Map<Long, String> avatarUrls = loadAvatarUrls(pageRows);

        List<Map<String, Object>> result = new ArrayList<>();
        for (UserBaseRow row : pageRows) {
            Long userId = row.user.getId();
            Map<String, Object> item = toUserRow(row, avatarUrls);
            // 这两个值可能缺失（ES 不可用且降级开关关闭）→ 前端据此显示 `-` 而不是 0
            item.put("newToday", metrics.newToday.get(userId));
            item.put("fansCount", metrics.fansCount.get(userId));
            item.put("followingCount", metrics.followingCount.getOrDefault(userId, 0L));
            item.put("popularity", metrics.popularity.getOrDefault(userId, 0L));
            // 排障用：该行「今日上新 / 粉丝」是否走了主库兜底
            item.put("shopStatDegraded", metrics.degradedUserIds.contains(userId));
            result.add(item);
        }

        log.info("[es-sync-stats] 用户经营总览 当页={} 补数耗时={}ms ES命中={} 降级={} fallbackEnabled={}",
                pageRows.size(), System.currentTimeMillis() - start, metrics.esHitCount,
                metrics.degradedUserIds.size(), elasticsearchConfig.isMysqlFallbackEnabled());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", result);
        data.put("items", result);
        data.put("total", rows.size());
        data.put("esAvailable", stats.esAvailable);
        data.put("shopStatAvailable", safeShopStatViewEnabled());
        data.put("fallbackEnabled", elasticsearchConfig.isMysqlFallbackEnabled());
        // 失败商品取数有 5000 上限：触顶时每行的失败数只是下界，前端据此显示 `≥`
        data.put("failedTruncated", stats.failedTruncated);
        return data;
    }

    // ==================== 商品列表 ====================

    @Override
    public Map<String, Object> products(int page, int size, String keyword, String userId,
                                        String syncStatus, String sourceType, String sortType,
                                        String dateType, String startDate, String endDate) {
        // 深分页防御：必须放在 resolveTimeRange / loadStats 之前 —— 超限请求要「零成本」返回，
        // 否则「跳第 23 万页」仍会先跑一遍统计缓存/DB，最坏情况没有改善。
        page = Math.max(1, page);
        size = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        if ((long) (page - 1) * size >= MAX_LIST_OFFSET) {
            Map<String, Object> limited = emptyPage();
            limited.put("offsetExceeded", true);
            limited.put("maxOffset", MAX_LIST_OFFSET);
            return limited;
        }

        TimeRange range = resolveTimeRange(dateType, startDate, endDate);
        StatsCache stats = loadStats(range);
        boolean esAvailable = stats.esAvailable;

        Set<Long> failedIdSet = stats.failedIdSet;

        // 关键字检索（「搜商品ID」等）一律沿用历史「商品ID倒序」：纯数字关键字的三条辅助查询
        // （主键精确 / 全文 MATCH / 计数）各自依赖主键、全文索引定位行，一旦带上 update_time 排序，
        // 优化器会为了免排序改走 idx_product_update_time 做索引回表扫描，实测「搜商品ID」直接超时；
        // 且这两条关键字链路的结果最终都在内存里按 id 倒序，故仅无关键字时启用「最近变更优先」。
        if (hasText(keyword)) {
            sortType = "id";
        }

        LambdaQueryWrapper<Product> wrapper = buildProductWrapper(keyword, userId, sourceType, range, sortType);
        boolean filterByFailed = "failed".equalsIgnoreCase(syncStatus);
        if (filterByFailed) {
            if (failedIdSet.isEmpty()) {
                return emptyPage();
            }
            wrapper.in(Product::getId, failedIdSet);
        }

        boolean wantsEsStatusFilter = hasText(syncStatus)
                && !"all".equalsIgnoreCase(syncStatus) && !filterByFailed;
        if (wantsEsStatusFilter && !esAvailable) {
            // ES 不可用时无法判断「是否已同步」。若照常往下走会落到「无筛选」分支，
            // 把全部商品当成「已同步」的查询结果返回，且每行又会因查不到 ES 而显示「未同步」，
            // 与筛选条件、卡片数字全部矛盾（对照 userProducts 的同类防护）。返回空页更诚实。
            return emptyPage();
        }
        boolean needEsFilter = esAvailable && wantsEsStatusFilter;
        // 「已同步」+ 无关键字/无类型筛选：整条链路改由 ES 驱动（ES 是「在不在索引里」的唯一来源），
        // 拿到**精确 total** 并按 ES 分页。两个刻意排除项：
        //   · 关键字：DB 是 MATCH(name, description) 全文语义，换到 ES 会改变搜索结果，属另一件事；
        //   · 商品类型：ES 的 sourceType 只对「新增/变更过」的文档有值（历史文档无该字段），
        //     而 DB 侧 source_type 是完整列，换源会让「已同步」被系统性低估。
        boolean esDrivenSynced = needEsFilter && "synced".equalsIgnoreCase(syncStatus)
                && !hasText(keyword) && !hasText(sourceType);

        List<Product> candidates = new ArrayList<>();
        int total = 0;
        // 文字关键词候选是否触到 KEYWORD_CANDIDATE_CAP 上限（true = 只展示了部分）
        boolean keywordTruncated = false;
        // ES 驱动路径下已知「在 ES 里」的 id；非 null 时建行阶段不再打一次 ES 验存在性
        Set<Long> knownInEs = null;
        // total 是否为抽样值（true = 不是真实总数，只是下限），由「未同步」与 ES 降级路径设置
        boolean totalSampled = false;
        // 抽样路径实际验证过的商品数（前端据此如实提示「仅扫描了前 N 件商品」）
        int scannedProducts = 0;
        // ES from+size 窗口（1 万）之外：本页查不到，标记为行级截断
        boolean syncedRowsTruncated = false;
        if (!needEsFilter) {
            // 无任何筛选时直接复用「一共」（精确分组统计结果，带 60s 缓存），
            // 跳过 MyBatis-Plus 的 COUNT 全表扫描（实测 16.3 秒）
            boolean noFilter = !hasText(keyword) && !hasText(userId)
                    && !hasText(sourceType) && !filterByFailed;
            if (noFilter) {
                Page<Product> p = new Page<>(page, size);
                p.setSearchCount(false);
                productMapper.selectPage(p, baseWrapper(userId, sourceType, range, sortType));
                candidates = p.getRecords();
                total = (int) loadTotalProducts();
            } else if (hasText(keyword) && parseLong(keyword.trim()) != null) {
                // 纯数字关键词（多为「搜商品ID」）：拆成「主键精确」+「MATCH(name,description)」两路，
                // 各自走主键 / 全文索引，避免 id=X OR MATCH 退化成全表扫描 COUNT（实测 16.3s→timeout）
                Long kid = parseLong(keyword.trim());
                String ft = toFulltextQuery(keyword.trim());

                LambdaQueryWrapper<Product> wId = baseWrapper(userId, sourceType, range, sortType)
                        .eq(Product::getId, kid);
                if (filterByFailed) {
                    wId.in(Product::getId, failedIdSet);
                }
                List<Product> idRows = productMapper.selectList(wId);

                // 主键命中即短路返回：纯数字关键词命中主键就是明确答案，不必再跑 MATCH 全文路径
                // （那条路要跑两次全文 COUNT + 一次 ORDER BY id 全排序的 LIMIT，实测把「搜商品ID」拖超时）
                if (!idRows.isEmpty()) {
                    candidates = new ArrayList<>(idRows);
                    total = idRows.size();
                } else {
                    // 主键未命中：退化为「该数字出现在名称/描述里」的全文匹配（走全文索引）
                    LambdaQueryWrapper<Product> wM = baseWrapper(userId, sourceType, range, sortType);
                    if (filterByFailed) {
                        wM.in(Product::getId, failedIdSet);
                    }
                    if (ft != null) {
                        wM.apply("MATCH(name, description) AGAINST ({0} IN BOOLEAN MODE)", ft);
                    } else {
                        // 纯数字但过短（1 位）：全文索引检索不了，禁止回退 LIKE → 描述这条路不返回
                        wM.apply("1 = 0");
                    }
                    Page<Product> pM = productMapper.selectPage(new Page<>(1, page * size), wM);
                    List<Product> all = new ArrayList<>(pM.getRecords());
                    all.sort(Comparator.comparing(Product::getId).reversed());
                    int from = (page - 1) * size;
                    candidates = from < all.size()
                            ? new ArrayList<>(all.subList(from, Math.min(page * size, all.size())))
                            : new ArrayList<>();
                    total = (int) pM.getTotal();
                }
            } else if (hasText(keyword)) {
                // 文字关键词：全文候选有上限（KEYWORD_CANDIDATE_CAP），避免高频词（如「包邮」）命中数百万时
                // COUNT 与 ORDER BY id DESC 全排序把请求拖超时；候选先按 id 倒序，再在内存分页。
                String ftQuery = toFulltextQuery(keyword.trim());
                if (ftQuery == null) {
                    // 关键字过短（< ngram 长度）且非纯数字：全文检索不了，且不回退 LIKE → 无结果
                    return emptyPage();
                }
                List<Long> kwIds = safeList(statsMapper.selectKeywordProductIds(
                        parseLong(userId), parseInteger(sourceType), range.start, range.end,
                        ftQuery, KEYWORD_CANDIDATE_CAP));
                keywordTruncated = kwIds.size() >= KEYWORD_CANDIDATE_CAP;
                if (filterByFailed) {
                    kwIds.retainAll(failedIdSet);
                }
                kwIds.sort(Comparator.reverseOrder());
                total = kwIds.size();
                int kwFrom = (page - 1) * size;
                List<Long> pageIds = kwFrom >= kwIds.size()
                        ? new ArrayList<>()
                        : new ArrayList<>(kwIds.subList(kwFrom, Math.min(kwFrom + size, kwIds.size())));
                candidates = pageIds.isEmpty()
                        ? new ArrayList<>()
                        : safeList(productMapper.selectBatchIds(pageIds));
                candidates.sort(Comparator.comparing(Product::getId).reversed());
            } else {
                // 无关键字（仅 用户/来源/时间/失败 筛选）：沿用 MyBatis-Plus 分页
                Page<Product> p = new Page<>(page, size);
                p.setSearchCount(true);
                productMapper.selectPage(p, wrapper);
                candidates = p.getRecords();
                total = (int) p.getTotal();
            }
        } else {
            // ---- A. 「已同步」：由 ES 直接给精确 total 并分页 ----
            // 改造前这条路与「未同步」共用同一套抽样凑页循环，导致 total = 「凑到的条数」：
            // 第 1 页永远显示「已同步 20 条」（凑够一页就停），与真实总数（7 万级）严重不符。
            boolean esDone = false;
            if (esDrivenSynced) {
                int from = Math.max(0, (page - 1) * size);
                QueryBuilder esFilter = buildSyncedFilter(userId, loadDbMaxProductId());
                Long esTotal = countEsExact(esFilter);
                List<Long> pageIds = null;
                if (esTotal != null) {
                    if (from + size > ES_MAX_RESULT_WINDOW) {
                        // 深页超出 ES from+size 窗口：查了必报错，返回空页并标记截断
                        pageIds = new ArrayList<>();
                        syncedRowsTruncated = esTotal > from;
                    } else {
                        pageIds = searchEsProductIds(esFilter, from, size, sortType);
                    }
                }
                if (esTotal != null && pageIds != null) {
                    candidates = pageIds.isEmpty()
                            ? new ArrayList<>()
                            : safeList(productMapper.selectBatchIds(pageIds));
                    // selectBatchIds 不保证顺序，按当前排序口径重排（默认最近变更倒序，与 DB 路径一致）
                    sortCandidates(candidates, sortType);
                    // 与概览同一不变式：已同步 ⊆ 一共
                    total = (int) Math.min(esTotal, loadTotalProducts());
                    knownInEs = new HashSet<>();
                    for (Product p : candidates) {
                        knownInEs.add(p.getId());
                    }
                    esDone = true;
                } else {
                    // ES 计数/分页不可用：退回抽样路径（改造前行为），并按抽样如实标注
                    log.warn("[es-sync-stats] 「已同步」ES 取数不可用，退回 DB 抽样路径 userId={}", userId);
                }
            }
            if (!esDone) {
                // ---- B. 「未同步」/ ES 降级：DB 无法表达「不在 ES 中」，只能扫一批、拿 id 去 ES 验一批 ----
                // 这条路径的 total 恒为「凑到的条数」，**不是真实总数**（窗口上限 MAX_SCAN_PAGES 批），
                // 因此一律标记 totalSampled，由前端显示成「≥ N（仅扫描前 X 件）」，
                // 避免把「样本里没找到」误读成「平台没有未同步商品」。
                List<Product> matched = new ArrayList<>();
                int scanned = 0;
                int wanted = page * size;
                int currentPage = 1;
                while (scanned < MAX_SCAN_PAGES && matched.size() < wanted) {
                    // 凑页循环内必须关闭 COUNT：否则每页一次全表扫描（20 页 × 16s ≈ 5 分钟）
                    Page<Product> scanPage = new Page<>(currentPage, size);
                    scanPage.setSearchCount(false);
                    Page<Product> p = productMapper.selectPage(scanPage, wrapper);
                    List<Product> records = p.getRecords();
                    if (records.isEmpty()) {
                        break;
                    }
                    scannedProducts += records.size();
                    Set<Long> inEs = findExistingInEs(records.stream()
                            .map(Product::getId).collect(Collectors.toList()));
                    for (Product product : records) {
                        boolean synced = inEs.contains(product.getId());
                        boolean hit = "synced".equalsIgnoreCase(syncStatus) ? synced : !synced;
                        if (hit) {
                            matched.add(product);
                        }
                    }
                    scanned++;
                    currentPage++;
                    if (records.size() < size) {
                        break;
                    }
                }
                total = matched.size();
                totalSampled = true;
                candidates = matched.size() > (page - 1) * size
                        ? new ArrayList<>(matched.subList((page - 1) * size,
                        Math.min(page * size, matched.size())))
                        : new ArrayList<>();
            }
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        if (!candidates.isEmpty()) {
            List<Long> ids = candidates.stream().map(Product::getId).collect(Collectors.toList());
            // 一次 ES 查询同时拿到：是否存在（= 已同步）、最后变更时间(updateTime)、ES 写入次数(_version)。
            // knownInEs 非 null（ES 驱动路径）时本页行必然都在 ES 里，跳过这次查询。
            Map<Long, EsDocMeta> esMeta = esAvailable && knownInEs == null
                    ? loadEsDocMeta(ids) : new HashMap<>();
            // 本页商品的「变更事件」分布（新增/更新/下架）：一次 DB 批量分组，走 idx_product_id
            Map<Long, Map<String, Long>> changeByProduct = loadChangeEventsByProduct(ids);
            CategoryDetails categories = loadCategoryDetails(candidates);
            for (Product product : candidates) {
                boolean synced = knownInEs != null
                        ? knownInEs.contains(product.getId())
                        : esMeta.containsKey(product.getId());
                boolean failed = failedIdSet.contains(product.getId());
                Long categoryId = product.getCategoryId();
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("productId", product.getId());
                // 客户反馈第 7 条：商品列表「商品名用描述」；描述为空时回退商品名，避免出现空白列
                boolean hasDescription = hasText(product.getDescription());
                row.put("productName", hasDescription ? product.getDescription() : product.getName());
                row.put("productTitle", product.getName());
                row.put("description", product.getDescription());
                row.put("userId", product.getCreateUserId());
                row.put("sourceType", product.getSourceType());
                row.put("sourceTypeText", sourceTypeText(product.getSourceType()));
                row.put("categoryId", categoryId);
                // 所属分类展示为「大分类 / 小分类」，并带出分类归属用户昵称
                row.put("categoryName", categoryId == null ? null : categories.names.get(categoryId));
                Long ownerId = categoryId == null ? null : categories.owners.get(categoryId);
                row.put("categoryOwnerId", ownerId);
                row.put("categoryOwnerName", ownerId == null ? null : categories.ownerNames.get(ownerId));
                row.put("syncStatus", failed ? "failed" : (synced ? "success" : "pending"));
                // ---- 变更事件（DB 同步明细，按商品）----
                // 与卡片区「增量同步」段同源同类型：create-新增 / update-更新 / remove-下架。
                // 类型沿用系统现有分类，不再区分真实的 binlog 操作类型。
                Map<String, Long> change = changeByProduct.get(product.getId());
                long changeCreate = changeCountOf(change, ProductSyncRecord.TYPE_CREATE);
                long changeUpdate = changeCountOf(change, ProductSyncRecord.TYPE_UPDATE);
                long changeRemove = changeCountOf(change, ProductSyncRecord.TYPE_REMOVE);
                long changeTotal = 0L;
                if (change != null) {
                    for (Long cnt : change.values()) {
                        changeTotal += cnt == null ? 0L : cnt;
                    }
                }
                row.put("changeTotal", changeTotal);
                row.put("changeCreate", changeCreate);
                row.put("changeUpdate", changeUpdate);
                row.put("changeRemove", changeRemove);
                // 历史脏数据里出现未知 sync_type 时并入「其他」，保证 总数 = 各类之和（与卡片口径一致）
                row.put("changeOther",
                        Math.max(0L, changeTotal - changeCreate - changeUpdate - changeRemove));
                // ES 文档写入次数（_version）：保留返回字段，前端已不再展示（该列已改为「变更事件」）
                EsDocMeta meta = esMeta.get(product.getId());
                row.put("esWriteCount", meta == null ? null : meta.version);
                row.put("updateTime", product.getUpdateTime());
                rows.add(row);
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", rows);
        data.put("items", rows);
        data.put("total", total);
        data.put("esAvailable", esAvailable);
        data.put("keywordTruncated", keywordTruncated);
        // total 是否只是抽样下限（「未同步」本质只能抽样、或「已同步」ES 降级）；
        // 前端据此显示「≥ N」并提示「仅扫描了前 X 件商品」，不再把抽样值当精确总数。
        // 可翻页上限（条数）：前端据此封顶分页器并生成「只显示前 N 页」提示
        data.put("maxOffset", MAX_LIST_OFFSET);
        data.put("totalSampled", totalSampled);
        if (totalSampled) {
            data.put("scannedProducts", scannedProducts);
        }
        if (syncedRowsTruncated) {
            data.put("syncedRowsTruncated", true);
        }
        return data;
    }

    /**
     * 按商品 id 批量取「变更事件」分布（{@code create / update / remove}）。
     *
     * <p>来源 {@code product_sync_record}，与卡片区「增量同步」段同一张表、同一套类型口径；
     * 只查传入的本页 id（走 {@code idx_product_id}），<b>不做全表分组</b>。</p>
     *
     * <p>查询失败返回空 Map（该列显示 0），并打 warn 日志便于排查。这里与「ES 不可用显示 -」
     * 的处理不同：变更事件是附属展示列、不参与「同步状态」判定，降级为 0 不会误导同步结论。</p>
     */
    private Map<Long, Map<String, Long>> loadChangeEventsByProduct(List<Long> ids) {
        Map<Long, Map<String, Long>> result = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return result;
        }
        try {
            for (Map<String, Object> row : safeMapList(
                    statsMapper.countSyncRecordsByProductIds(ids))) {
                Long productId = toLongOrNull(row.get("productId"));
                if (productId == null) {
                    continue;
                }
                String syncType = row.get("syncType") == null
                        ? "" : String.valueOf(row.get("syncType"));
                result.computeIfAbsent(productId, k -> new HashMap<>())
                        .merge(syncType, toLong(row.get("cnt")), Long::sum);
            }
        } catch (Exception e) {
            log.warn("[es-sync-stats] 取商品变更事件失败, count={}", ids.size(), e);
        }
        return result;
    }

    /** 从「变更事件」分布里取某一类型的条数（分布为 null 时返回 0）。 */
    private long changeCountOf(Map<String, Long> change, String syncType) {
        if (change == null) {
            return 0L;
        }
        Long cnt = change.get(syncType);
        return cnt == null ? 0L : cnt;
    }

    // ==================== 分类统计列表 ====================

    @Override
    public Map<String, Object> categories(int page, int size, Integer level, String userId, String keyword) {
        Long uid = parseLong(userId);
        String kw = hasText(keyword) ? keyword.trim() : null;
        Integer lv = level == null || level <= 0 ? null : level;

        long total = statsMapper.countCategoryPage(lv, uid, kw);
        int fromIndex = Math.max(0, (page - 1) * size);
        List<Map<String, Object>> rawRows = fromIndex >= total
                ? new ArrayList<>()
                : safeMapList(statsMapper.selectCategoryPage(lv, uid, kw, fromIndex, size));

        StatsCache stats = loadStats(resolveTimeRange(null, null, null));
        Map<Long, List<Long>> childrenByParent = buildChildrenMap(stats.categoryBrief);
        // 分类自身同步状态：已存在于 ES 分类索引的 id 集合；null = 分类索引不可用（开关未开 / 查询失败）
        Set<Long> esCategoryIds = stats.categoryEsAvailable && stats.esCategoryIds != null
                ? stats.esCategoryIds : null;

        // 归属用户头像：只解析本页出现的用户 id（1 次批量查询，无 N+1）
        Set<Long> pageUserIds = new LinkedHashSet<>();
        for (Map<String, Object> raw : rawRows) {
            Long rowUserId = toLongOrNull(raw.get("userId"));
            if (rowUserId != null) {
                pageUserIds.add(rowUserId);
            }
        }
        Map<Long, String> avatarUrls = loadAvatarUrlsByUserIds(pageUserIds);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> raw : rawRows) {
            Long categoryId = toLongOrNull(raw.get("id"));
            Long rowUserId = toLongOrNull(raw.get("userId"));
            Integer rowLevel = raw.get("level") instanceof Number
                    ? ((Number) raw.get("level")).intValue() : null;
            // 分类自身是否已同步 = 分类索引里有没有这个 id；取不到时给 null → 前端显示「--」
            Boolean categorySynced = esCategoryIds == null ? null : esCategoryIds.contains(categoryId);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("categoryId", categoryId);
            row.put("categoryName", raw.get("categoryName"));
            row.put("level", rowLevel);
            row.put("parentId", toLongOrNull(raw.get("parentId")));
            // 小分类可挂多个大分类：父分类列展示全部父分类名
            row.put("parentName", buildParentNamesByBrief(
                    resolveCategoryParentIds(raw), stats.categoryBrief, raw.get("parentName")));
            row.put("userId", rowUserId);
            row.put("avatarUrl", rowUserId == null ? null : avatarUrls.get(rowUserId));
            row.put("nickname", raw.get("nickname"));
            row.put("username", raw.get("username"));
            row.put("status", raw.get("status"));
            row.put("createTime", raw.get("createTime"));
            row.put("childCount", rowLevel != null && rowLevel == 1
                    ? childrenByParent.getOrDefault(categoryId, new ArrayList<>()).size() : 0);
            row.put("categorySynced", categorySynced);
            row.put("categorySyncStatus", categorySynced == null
                    ? "unknown" : (categorySynced ? "success" : "pending"));
            rows.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", rows);
        data.put("items", rows);
        data.put("total", total);
        data.put("level", lv);
        data.put("esAvailable", stats.esAvailable);
        // 分类索引是否可用：false 时列表「分类自身同步状态」列统一显示「--」
        data.put("categoryEsAvailable", stats.categoryEsAvailable);
        return data;
    }

    // ==================== 小程序端「本人视角」 ====================

    @Override
    public Map<String, Object> userOverview(Long userId) {
        boolean esAvailable = esUsable();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("esAvailable", esAvailable);
        data.put("snapshotAt", LocalDateTime.now().format(DATE_TIME));

        if (userId == null) {
            data.put("total", 0L);
            data.put("synced", 0L);
            data.put("pending", 0L);
            data.put("failed", 0L);
            data.put("level1Categories", 0);
            data.put("level2Categories", 0);
            data.put("successRate", 0.0);
            data.put("failedTruncated", false);
            data.put("failedLimit", FAILED_ID_LIMIT);
            return data;
        }

        // 与商品列表共用同一份「单飞 + ≤10s 缓存」：两处并行发起时只查一次库，且保证卡片总数与列表 total 同源
        long total = cachedCountProductsByUser(userId);

        // 已同步：按 ES 计数（createUserId = 本人 且 deleted = 0 且 id ≤ 业务库最大 id），与「已同步」列表同条件，
        // 卡片数字与列表 total 同源；id 上界排除 ES 里超出业务库 id 空间的残留文档（实测存在这类环境）。
        // 不用「ES 分类聚合 + DB 分组逐类 min 配对」：省两次查询，且不依赖「两侧分类一致」的假设（会虚高未同步）。
        long synced = 0L;
        // ES 计数是否可信：false 时（计数查询失败）本次快照整体降级为 ES 不可用，由前端显示 `-`
        boolean esSyncedReliable = false;
        if (esAvailable) {
            long t0 = System.currentTimeMillis();
            Long esSynced = productEsService.countSyncedProducts(userId, loadDbMaxProductId());
            if (esSynced == null) {
                // 「查不了」必须与「真的是 0」分开：计数拿不到时把 esAvailable 降级为 false，
                // 前端据此把「已同步 / 未同步 / 同步失败」显示为 `-`。若像旧实现那样按 0 计且
                // 保持 esAvailable=true，页面会显示「已同步 0、未同步 = 商品总数」，看起来像「一件都没同步」。
                esAvailable = false;
                markEsFailure("count:user");
                log.warn("[es-sync-stats] 本人概览已同步计数不可用，本次快照按 ES 不可用处理（前端显示 -）userId={}", userId);
            } else {
                // 不变式：已同步 ⊆ 商品总数（ES 与业务库不一致时钳一下，避免「未同步」算出负数）
                synced = Math.min(esSynced, total);
                esSyncedReliable = true;
            }
            log.info("[es-sync-stats] 本人概览已同步取数 userId={} ES计数={} 可信={} 耗时={}ms",
                    userId, synced, esSyncedReliable, System.currentTimeMillis() - t0);
        }

        // 失败集合依赖 ES 存在性判定（「已同步」计数都拿不到时同样不可信），因此只在计数可信时才取；
        // 取数有 FAILED_ID_LIMIT 上限，触顶时 failures 会偏低（差额被算进「未同步」），
        // 由 failedTruncated / failedLimit 如实告知前端，页面显示「≥上限」而不是静默少算。
        long failed = 0L;
        boolean failedTruncated = false;
        if (esSyncedReliable) {
            UserFailedIds userFailed = loadUserFailedIdsDetail(userId);
            failed = userFailed.ids.size();
            failedTruncated = userFailed.truncated;
        }
        long pending = Math.max(0L, total - synced - failed);

        Map<String, Object> categoryCounts = statsMapper.countCategoriesByUser(userId);
        int level1Categories = categoryCounts == null ? 0 : (int) toLong(categoryCounts.get("level1"));
        int level2Categories = categoryCounts == null ? 0 : (int) toLong(categoryCounts.get("level2"));

        // esAvailable 可能已被上面的「计数不可用」降级，重新写入最终值（Key 顺序不变）
        data.put("esAvailable", esAvailable);
        data.put("total", total);
        data.put("synced", synced);
        data.put("pending", pending);
        data.put("failed", failed);
        data.put("level1Categories", level1Categories);
        data.put("level2Categories", level2Categories);
        data.put("successRate", (synced + failed) > 0
                ? round1(synced * 100.0 / (synced + failed)) : 0.0);
        data.put("failedTruncated", failedTruncated);
        data.put("failedLimit", FAILED_ID_LIMIT);
        log.info("[es-sync-stats] 本人概览 userId={} esAvailable={} 商品={} 已同步={} 未同步={} 失败={} 失败触顶={} 大分类={} 小分类={}",
                userId, esAvailable, total, synced, pending, failed, failedTruncated, level1Categories, level2Categories);
        if (synced > total) {
            // 「已同步」是「商品总数」的子集，出现已同步 > 总数只可能是 ES 与业务库不是同一份数据
            // （典型场景：本机 ES 里是别的库灌进来的历史数据）。这是环境问题，卖家无从处置，
            // 因此不在页面暴露，只在这里告警，便于排查。
            log.warn("[es-sync-stats] 本人概览数据源不一致：userId={} ES 已同步={} > 业务库商品总数={}，"
                            + "未同步会被算成 0；请确认 ES 索引与当前数据库是否配套",
                    userId, synced, total);
        }
        return data;
    }

    @Override
    public Map<String, Object> userProducts(Long userId, int page, int size, String keyword, String syncStatus) {
        boolean esAvailable = esUsable();
        if (userId == null) {
            return userEmptyPage(esAvailable);
        }
        Set<Long> failedIdSet = loadUserFailedIds(userId);

        boolean filterByFailed = "failed".equalsIgnoreCase(syncStatus);
        boolean filterByEsStatus = hasText(syncStatus) && !"all".equalsIgnoreCase(syncStatus)
                && !filterByFailed;
        // ES 不可用时判断不了「已同步 / 未同步」。此时若带状态筛选，只能返回空，
        // 不能退化成「不带筛选」——那会把不符合筛选条件的商品也列出来，列表与卡片数字对不上。
        if (filterByEsStatus && !esAvailable) {
            return userEmptyPage(false);
        }
        String kw = hasText(keyword) ? keyword.trim() : null;
        // 纯数字关键字（多为「搜商品ID」）：按主键精确查，与文字关键字是两条链路
        boolean numericKeyword = kw != null && parseLong(kw) != null;
        // 全文串为 null = ngram 切不出词（单字，或被空白/标点拆散），全文索引检索不了
        String ftQuery = kw == null ? null : toFulltextQuery(kw);
        // 单字不再直接返回空，也不回退无过滤 LIKE（在 767 万行的表上实测约 277 秒），
        // 改走「有界 LIKE 扫描」：每批固定 SCAN_BATCH_SIZE 行 + 批次/时间预算（见 scanUserProductsByLike）
        boolean likeKeyword = kw != null && ftQuery == null && !numericKeyword;

        LambdaQueryWrapper<Product> wrapper = buildUserProductWrapper(userId, keyword);
        if (filterByFailed) {
            if (failedIdSet.isEmpty()) {
                return userEmptyPage(esAvailable);
            }
            wrapper.in(Product::getId, failedIdSet);
        }

        boolean needEsFilter = filterByEsStatus;

        List<Product> candidates;
        int total;
        // 仅筛选态有意义：扫描是否因批次/时间上限提前结束（true = 结果可能不完整，不能当成「0 条」）
        boolean scanTruncated = false;
        // 本次扫描实际验证过的商品数（用于前端如实提示「只扫描了 N 件商品」）
        int scannedProducts = 0;
        // 「已同步」+ 无关键字：完全走 ES（与概览卡片同一查询条件）。
        // 带关键字时不启用：关键字当前是 DB 的 4 列 LIKE 子串语义，ES 的 match/wildcard 语义不等价
        // （name/description 走 standard 分词、barcode/productCode 是 Keyword），换源会改变搜索结果，属另一件事。
        boolean useEsDrivenSynced = needEsFilter && "synced".equalsIgnoreCase(syncStatus) && !hasText(keyword);
        // 「已同步」ES 路径预取本页文档（null = 未启用该路径或查询失败）
        Long syncedMaxProductId = null;
        List<ProductDocument> syncedPageDocs = null;
        int syncedStart = 0;
        if (useEsDrivenSynced) {
            syncedStart = (page - 1) * size;
            syncedMaxProductId = loadDbMaxProductId();
            if (syncedStart + size > ES_MAX_RESULT_WINDOW) {
                // 深页超出 ES from+size 窗口：查了必报错，直接按「截断」返回空页（与旧实现窗口上限行为一致）
                syncedPageDocs = new ArrayList<>();
            } else {
                syncedPageDocs = productEsService.searchSyncedProducts(
                        userId, syncedMaxProductId, syncedStart, size);
                if (syncedPageDocs == null) {
                    // ES 不可用 / 查询失败：降级回 DB 扫描路径（那条路径对 ES 已有熔断，不会连打）
                    log.warn("[es-sync-stats] 「已同步」ES 查询不可用，降级为 DB 扫描路径 userId={}", userId);
                    useEsDrivenSynced = false;
                }
            }
        }
        // 已知在 ES 里的 id（非 null 时建行阶段不再打一次 ES 做存在性判定）
        Set<Long> knownInEs = null;
        if (!needEsFilter) {
            boolean noFilter = !hasText(keyword) && !filterByFailed;
            if (noFilter) {
                // 默认态：分页强制走 idx_create_user_id（不强制时优化器沿主键扫全表，成本随 offset 增长）；
                // total 复用 ≤10s 共享缓存（与概览同源），跳过 COUNT。
                candidates = statsMapper.selectUserProductPage(userId, (page - 1) * size, size);
                total = (int) cachedCountProductsByUser(userId);
            } else if (likeKeyword) {
                // 单字 / 被空白标点拆散的关键字：全文索引切不出 ngram，走有界 LIKE 扫描。
                // 只取「本页 + 1 条」即停（快优先）；没扫到该用户商品末尾又没凑满一页，
                // 说明只是「窗口内没找到」，必须用 truncated/scanned 如实告知前端，不能写成「未找到」。
                // 「同步失败」筛选要与失败集合取交集，缩 cap 会把已命中项裁掉，故维持原上限
                // （与下面全文候选同一处理）。
                int likeWanted = filterByFailed ? KEYWORD_CANDIDATE_CAP : page * size + 1;
                LikeScanResult like = scanUserProductsByLike(userId, kw, likeWanted, keywordScanCoversAll(userId));
                List<Long> likeMatched = like.matchedIds;
                if (filterByFailed) {
                    likeMatched = new ArrayList<>(likeMatched);
                    likeMatched.retainAll(failedIdSet);
                }
                total = likeMatched.size();
                int likeFrom = (page - 1) * size;
                List<Long> likePageIds = likeFrom >= likeMatched.size()
                        ? new ArrayList<>()
                        : new ArrayList<>(likeMatched.subList(likeFrom,
                        Math.min(likeFrom + size, likeMatched.size())));
                candidates = likePageIds.isEmpty()
                        ? new ArrayList<>()
                        : safeList(productMapper.selectBatchIds(likePageIds));
                candidates.sort(Comparator.comparing(Product::getId).reversed());
                scannedProducts = like.scanned;
                scanTruncated = !like.exhausted && likeMatched.size() < page * size + 1;
            } else if (hasText(keyword) && !numericKeyword) {
                // 文字关键词：FULLTEXT 候选直取（带上限），避开 selectPage 的 COUNT 全扫描
                // （大卖家 FULLTEXT COUNT 实测可达 16s）。候选从新到旧、内存分页，total=候选数。
                if (ftQuery == null) {
                    candidates = new ArrayList<>();
                    total = 0;
                } else {
                    // 候选只取「本页 + 1 条」：首屏不必为后续页凑满 5000，total 即「至少还有下一页」。
                    // 「同步失败」筛选要对候选做 retainAll，缩 cap 会把已命中项裁掉，故维持原上限。
                    int kwCap = filterByFailed
                            ? KEYWORD_CANDIDATE_CAP
                            : Math.min(KEYWORD_CANDIDATE_CAP, page * size + 1);
                    List<Long> kwIds = loadUserKeywordIds(userId, ftQuery, kwCap);
                    if (kwIds == null) {
                        // 全文检索超时（该关键字在本人商品里几乎不命中）：降级为有界窗口扫描 + 内存包含匹配。
                        // 宁可少给一部分结果并标注 truncated/scanned，也不让请求线程继续等数据库扫完。
                        LikeScanResult like = scanUserProductsByLike(userId, kw, kwCap, keywordScanCoversAll(userId));
                        kwIds = like.matchedIds;
                        scannedProducts = like.scanned;
                        scanTruncated = !like.exhausted && kwIds.size() < kwCap;
                    }
                    kwIds = new ArrayList<>(kwIds);
                    if (filterByFailed) {
                        kwIds.retainAll(failedIdSet);
                    }
                    kwIds.sort(Comparator.reverseOrder());
                    total = kwIds.size();
                    int kwFrom = (page - 1) * size;
                    List<Long> pageIds = kwFrom >= kwIds.size()
                            ? new ArrayList<>()
                            : new ArrayList<>(kwIds.subList(kwFrom, Math.min(kwFrom + size, kwIds.size())));
                    candidates = pageIds.isEmpty()
                            ? new ArrayList<>()
                            : safeList(productMapper.selectBatchIds(pageIds));
                }
            } else if (hasText(keyword)) {
                // 纯数字关键词（多为「搜商品ID」）：拆成「主键精确」与「全文候选」两路。
                // 不能用 id = X OR MATCH(...)：OR 让两条索引都用不上，COUNT 还要枚举全部命中，且 ORDER BY 要对
                // 整个命中集排序 —— 三者叠加实测超时。total 取「至少还有下一页」语义，不再 COUNT。
                Long kid = parseLong(keyword.trim());
                String ftNum = toFulltextQuery(keyword.trim());
                List<Product> numRows = new ArrayList<>();
                if (kid != null) {
                    LambdaQueryWrapper<Product> wId = new LambdaQueryWrapper<>();
                    wId.eq(Product::getDeleted, 0)
                            .eq(Product::getCreateUserId, userId)
                            .eq(Product::getId, kid);
                    numRows.addAll(safeList(productMapper.selectList(wId)));
                }
                if (filterByFailed) {
                    numRows.removeIf(row -> !failedIdSet.contains(row.getId()));
                }
                if (ftNum != null) {
                    int numCap = filterByFailed
                            ? KEYWORD_CANDIDATE_CAP
                            : Math.min(KEYWORD_CANDIDATE_CAP, page * size + 1);
                    List<Long> kwIds = safeList(statsMapper.selectKeywordProductIds(
                            userId, null, null, null, ftNum, numCap));
                    if (filterByFailed) {
                        kwIds.retainAll(failedIdSet);
                    }
                    kwIds.sort(Comparator.reverseOrder());
                    Set<Long> hit = numRows.stream().map(Product::getId).collect(Collectors.toSet());
                    List<Long> extra = new ArrayList<>();
                    for (Long id : kwIds) {
                        if (!hit.contains(id)) {
                            extra.add(id);
                        }
                    }
                    if (!extra.isEmpty()) {
                        numRows.addAll(safeList(productMapper.selectBatchIds(extra)));
                    }
                }
                numRows.sort(Comparator.comparing(Product::getId).reversed());
                int numFrom = (page - 1) * size;
                candidates = numFrom >= numRows.size()
                        ? new ArrayList<>()
                        : new ArrayList<>(numRows.subList(numFrom, Math.min(numFrom + size, numRows.size())));
                total = numRows.size() > page * size ? page * size + 1 : numRows.size();
            } else {
                // 「同步失败」筛选（id IN，主键点查）：维持原样
                Page<Product> p = new Page<>(page, size);
                p.setSearchCount(true);
                productMapper.selectPage(p, wrapper);
                candidates = p.getRecords();
                total = (int) p.getTotal();
            }
        } else if (needEsFilter && hasText(keyword) && !numericKeyword) {
            // 关键词 + 已同步：完全走 ES（与 searchMyShopProducts 同口径的多字段检索），单次查询即出结果，
            // 不再走「DB 全文取候选 + 分批查 ES 验同步态」的混合链路（慢且非纯 ES）。
            // 关键词 + 未同步：ES 无法表达「不在 ES 中」，仍用 DB 全文候选 ∩ 非同步集合（命中集上限 5000）。
            if ("synced".equalsIgnoreCase(syncStatus)) {
                Long maxProductId = loadDbMaxProductId();
                int from = (page - 1) * size;
                List<Long> pageIds = new ArrayList<>();
                if (from + size <= ES_MAX_RESULT_WINDOW) {
                    pageIds = productEsService.searchSyncedProductIds(
                            userId, maxProductId, keyword.trim(), from, size);
                    if (pageIds == null) {
                        pageIds = new ArrayList<>();
                    }
                }
                Long esTotal = productEsService.countSyncedProducts(userId, maxProductId, keyword.trim());
                total = esTotal == null ? pageIds.size()
                        : (int) Math.min(esTotal, cachedCountProductsByUser(userId));
                candidates = pageIds.isEmpty()
                        ? new ArrayList<>()
                        : safeList(productMapper.selectBatchIds(pageIds));
                // 候选全部来自「ES 判定为已同步」的文档，建行阶段不必再打一次 ES 验存在性
                knownInEs = new HashSet<>(candidates.size());
                for (Product p : candidates) {
                    knownInEs.add(p.getId());
                }
            } else if (likeKeyword) {
                // 「未同步 + 单字」：先有界 LIKE 扫描出候选（上限 KEYWORD_CANDIDATE_CAP），
                // 再按「不在 ES 且非失败」筛（与下面全文候选路径同一口径）；
                // 没扫到该用户商品末尾即结果不完整，由 truncated 如实告知前端。
                LikeScanResult like = scanUserProductsByLike(userId, kw, KEYWORD_CANDIDATE_CAP,
                        keywordScanCoversAll(userId));
                scannedProducts = like.scanned;
                scanTruncated = !like.exhausted;
                List<Long> matched = new ArrayList<>();
                // findExistingInEs 内部按 ≤1000 一批查 ES，这里分片汇总候选的 ES 成员关系（候选上限 5000）
                for (int i = 0; i < like.matchedIds.size(); i += 1000) {
                    List<Long> chunk = new ArrayList<>(like.matchedIds.subList(i,
                            Math.min(i + 1000, like.matchedIds.size())));
                    Set<Long> chunkInEs = findExistingInEs(chunk);
                    for (Long id : chunk) {
                        if (!chunkInEs.contains(id) && !failedIdSet.contains(id)) {
                            matched.add(id);
                        }
                    }
                }
                total = matched.size();
                int likeFrom = (page - 1) * size;
                List<Long> likePageIds = likeFrom >= matched.size()
                        ? new ArrayList<>()
                        : new ArrayList<>(matched.subList(likeFrom, Math.min(likeFrom + size, matched.size())));
                candidates = likePageIds.isEmpty()
                        ? new ArrayList<>()
                        : safeList(productMapper.selectBatchIds(likePageIds));
                candidates.sort(Comparator.comparing(Product::getId).reversed());
            } else {
                if (ftQuery == null) {
                    candidates = new ArrayList<>();
                    total = 0;
                } else {
                    List<Long> kwIds = loadUserKeywordIds(userId, ftQuery, KEYWORD_CANDIDATE_CAP);
                    if (kwIds == null) {
                        // 全文检索超时：降级为有界窗口扫描 + 内存包含匹配（结果可能不完整，由 truncated 标注）
                        LikeScanResult like = scanUserProductsByLike(userId, kw, KEYWORD_CANDIDATE_CAP,
                                keywordScanCoversAll(userId));
                        kwIds = like.matchedIds;
                        scannedProducts = like.scanned;
                        scanTruncated = !like.exhausted;
                    }
                    kwIds = new ArrayList<>(kwIds);
                    // findExistingInEs 内部按 ≤1000 一批查 ES，这里分片汇总全部候选的 ES 成员关系（候选上限 5000）
                    Set<Long> inEs = new HashSet<>();
                    for (int i = 0; i < kwIds.size(); i += 1000) {
                        inEs.addAll(findExistingInEs(
                                new ArrayList<>(kwIds.subList(i, Math.min(i + 1000, kwIds.size())))));
                    }
                    List<Long> matched = new ArrayList<>(kwIds.size());
                    for (Long id : kwIds) {
                        if (!inEs.contains(id) && !failedIdSet.contains(id)) {
                            matched.add(id);
                        }
                    }
                    matched.sort(Comparator.reverseOrder());
                    total = matched.size();
                    int kwFrom = (page - 1) * size;
                    List<Long> pageIds = kwFrom >= matched.size()
                            ? new ArrayList<>()
                            : new ArrayList<>(matched.subList(kwFrom, Math.min(kwFrom + size, matched.size())));
                    candidates = pageIds.isEmpty()
                            ? new ArrayList<>()
                            : safeList(productMapper.selectBatchIds(pageIds));
                }
            }
        } else if (useEsDrivenSynced) {
            // 「已同步」整行走 ES：ES 按 id 倒序直接分页取本页文档，展示字段（名称/描述/主图/图列表/状态/
            // 分类 id/更新时间）全部取自文档，不再回 DB 取整行；分页与「还有下一页」由精确计数判断。
            // 唯一保留的 DB 往返是「只取 id」的残留剔除（ES delete 事件丢失会产生点不开的文档），毫秒级。
            List<ProductDocument> pageDocs = syncedPageDocs == null ? new ArrayList<>() : syncedPageDocs;
            // 前端提示用「本次走到第几条」：深页超窗时为空页，提示结果不完整
            scannedProducts = syncedStart + pageDocs.size();
            List<Product> pageRows = new ArrayList<>(pageDocs.size());
            if (!pageDocs.isEmpty()) {
                List<Long> pageDocIds = new ArrayList<>(pageDocs.size());
                for (ProductDocument doc : pageDocs) {
                    if (doc != null && doc.getId() != null) {
                        pageDocIds.add(doc.getId());
                    }
                }
                Set<Long> aliveIds = loadOwnedProductIds(userId, pageDocIds);
                for (ProductDocument doc : pageDocs) {
                    // 顺序保持 ES 的 id 倒序（按 pageDocs 原序装配）
                    if (doc != null && doc.getId() != null && aliveIds.contains(doc.getId())) {
                        pageRows.add(toRowProduct(doc));
                    }
                }
            }

            Long esTotal = productEsService.countSyncedProducts(userId, syncedMaxProductId);
            if (esTotal == null) {
                // 计数拿不到时退化为「本页命中数」，不编造精确值
                total = pageRows.size();
            } else {
                // 与卡片同一不变式：已同步 ⊆ 商品总数（该计数与概览共用 ≤10s 缓存）
                total = (int) Math.min(esTotal, cachedCountProductsByUser(userId));
            }
            // 本页短于 size 且总数显示还有更多 → 结果不完整（ES 残留被剔除 / 深页超出 ES 窗口）
            scanTruncated = pageRows.size() < size && (syncedStart + pageRows.size()) < total;
            candidates = pageRows;
            // 行数据全部来自「ES 判定为已同步」的文档，建行阶段不必再打一次 ES 做存在性判定
            knownInEs = new HashSet<>(pageRows.size());
            for (Product product : pageRows) {
                knownInEs.add(product.getId());
            }
        } else {
            // 按「是否已同步」筛选：DB 表达不了「不在 ES 中」，只能分批扫描候选、用 ES 判定是否已同步并凑页。
            // 统一从最新往前扫（id 倒序）：未同步的真实分布是新商品先入库、索引同步滞后（实测最老 500 条命中 0 条）；
            // 每批只取 id（拉大列会让单批升到秒级），命中判定完再按主键回填本页 size+1 条明细。
            List<Long> matchedIds = new ArrayList<>();
            int scanned = 0;
            // 多扫 1 条：只有命中数超过 page*size，前端才能正确判断「还有下一页」
            int wanted = page * size + 1;
            // 候选集是否真的扫到了末尾（商品扫完 = 结果可信；没扫完 = 只能算「窗口内没找到」）
            boolean exhausted = false;
            long scanDeadline = System.currentTimeMillis() + MAX_SCAN_MILLIS;
            // 关键字条件在这里展开成 SQL 参数：索引提示必须紧跟表名，MyBatis-Plus 的 wrapper 拼不到那个位置
            String scanKeyword = hasText(keyword) ? keyword.trim() : null;
            Long scanKeywordId = scanKeyword == null ? null : parseLong(scanKeyword);
            // 关键字检索走 ngram FULLTEXT（ft_product_search）；过短（< ngram 长度）时 query 为 null，
            // 此时只有纯数字 id 能匹配（非数字短关键字已在方法入口守卫拦掉）
            String scanKeywordQuery = scanKeyword == null ? null : toFulltextQuery(scanKeyword);
            // 游标分页（keyset）：取上一批最后一条 id 继续往下扫，替代原先的 offset 递增。
            // 原实现每批要重新跳过前面所有批次的行（第 k 批多走 500k 条），批次越深越慢。
            Long scanCursor = null;
            while (scanned < MAX_SCAN_PAGES && matchedIds.size() < wanted) {
                // 时间预算兜底：超大账号不能让一个筛选请求无限扫下去
                if (System.currentTimeMillis() >= scanDeadline) {
                    break;
                }
                // 走 FORCE INDEX (idx_create_user_id)：EXPLAIN 曾显示优化器退化为「主键全表顺序扫 + 过滤
                // create_user_id」（成本随走过的行数线性增长）；强制走本人那一段 (create_user_id, id) 有序索引
                List<Long> candidateIds = statsMapper.selectUserProductScanIds(
                        userId, scanKeywordId, scanKeywordQuery, scanCursor, SCAN_BATCH_SIZE);
                if (candidateIds.isEmpty()) {
                    exhausted = true;
                    break;
                }
                scannedProducts += candidateIds.size();
                Set<Long> inEs = findExistingInEs(candidateIds);
                for (Long id : candidateIds) {
                    boolean synced = inEs.contains(id);
                    // 「未同步」= 已同步 + 同步失败之外的商品，与概览卡片口径保持一致；
                    // 否则筛选未同步时会混进失败商品，列表条数与卡片数字对不上。
                    boolean hit = "synced".equalsIgnoreCase(syncStatus)
                            ? synced
                            : !synced && !failedIdSet.contains(id);
                    if (hit) {
                        matchedIds.add(id);
                    }
                }
                scanned++;
                // 下一批从本批末条继续（id 倒序 → 批内最后一条即最小 id）
                scanCursor = candidateIds.get(candidateIds.size() - 1);
                if (candidateIds.size() < SCAN_BATCH_SIZE) {
                    exhausted = true;
                    break;
                }
            }
            // 命中顺序天然是 id 倒序；只按主键回填「本页窗口」的明细（size+1 条）
            List<Long> pageIds = matchedIds.size() > (page - 1) * size
                    ? new ArrayList<>(matchedIds.subList((page - 1) * size,
                    Math.min(page * size, matchedIds.size())))
                    : new ArrayList<>();
            candidates = loadOwnedProductsInEsOrder(userId, pageIds);
            // 没扫到末尾且还没凑满一页 → 结果不完整。必须带上标记，否则前端会把
            // 「窗口内没找到」显示成「暂无未同步的商品」（卡片 49 万、列表 0 条的观感来源）。
            scanTruncated = !exhausted && matchedIds.size() < wanted;
            total = matchedIds.size();
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        if (!candidates.isEmpty()) {
            List<Long> ids = candidates.stream().map(Product::getId).collect(Collectors.toList());
            // 「已同步」ES 路径的行本身来自 ES，存在性已知；其余路径按 id 问一次 ES（DB 候选必须验一遍）
            Set<Long> inEs = knownInEs != null
                    ? knownInEs
                    : (esAvailable ? findExistingInEs(ids) : new HashSet<>());
            CategoryDetails categories = loadCategoryDetails(candidates);
            // 商品多图（与 vector-sync 列表同一口径）：只处理当前页，docId 一次批量解析
            Map<Long, List<String>> imagesById = resolveItemImages(candidates);
            for (Product product : candidates) {
                boolean synced = inEs.contains(product.getId());
                boolean failed = failedIdSet.contains(product.getId());
                Long categoryId = product.getCategoryId();
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("productId", product.getId());
                boolean hasDescription = hasText(product.getDescription());
                row.put("productName", hasDescription ? product.getDescription() : product.getName());
                row.put("productTitle", product.getName());
                row.put("mainImage", product.getMainImage());
                row.put("images", imagesById.get(product.getId()));
                row.put("productStatus", product.getStatus());
                row.put("categoryId", categoryId);
                row.put("categoryName", categoryId == null ? null : categories.names.get(categoryId));
                row.put("categoryLevel", categoryId == null ? null : categories.levels.get(categoryId));
                row.put("syncStatus", failed ? "failed" : (synced ? "success" : "pending"));
                row.put("updateTime", product.getUpdateTime());
                rows.add(row);
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", rows);
        data.put("items", rows);
        data.put("total", total);
        data.put("esAvailable", esAvailable);
        // 筛选态补充：结果是否不完整、本次扫描了多少商品（新增字段，向后兼容）
        data.put("truncated", scanTruncated);
        data.put("scanned", scannedProducts);
        return data;
    }

    /**
     * 列表每行最多展示的图片数：与批量分享页 {@code ImageCardComponent} 的 5 图布局一致
     * （取值口径同 {@code UserVectorSyncStatusServiceImpl#resolveItemImages}）。
     */
    private static final int MAX_ITEM_IMAGES = 5;

    /**
     * 商品多图展示（与 vector-sync 列表同一口径）：先取 {@code image_list}（JSON 数组，存 URL）按原序去重，
     * 不足再用 {@code image_doc_ids} 经 {@code sysDocService} 批量解析补齐，都为空则退回 {@code main_image}。
     * 只处理当前页商品，不引入额外全量查询。
     */
    private Map<Long, List<String>> resolveItemImages(List<Product> products) {
        Map<Long, List<String>> result = new LinkedHashMap<>();
        Map<Long, List<Long>> pendingDocIds = new LinkedHashMap<>();
        Set<Long> docIds = new LinkedHashSet<>();
        for (Product product : products) {
            List<String> urls = new ArrayList<>();
            if (product != null) {
                for (String image : jsonStringArray(product.getImageList())) {
                    if (urls.size() >= MAX_ITEM_IMAGES) {
                        break;
                    }
                    if (hasText(image) && !urls.contains(image.trim())) {
                        urls.add(image.trim());
                    }
                }
                result.put(product.getId(), urls);
                if (urls.size() >= MAX_ITEM_IMAGES) {
                    continue;
                }
                List<Long> ids = jsonLongArray(product.getImageDocIds());
                if (!ids.isEmpty()) {
                    pendingDocIds.put(product.getId(), ids);
                    docIds.addAll(ids);
                }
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
            log.warn("[es-sync-stats] 商品多图 docId 解析失败，退化为封面单图: {}", docIds, e);
            return result;
        }
        for (Map.Entry<Long, List<Long>> entry : pendingDocIds.entrySet()) {
            List<String> urls = result.get(entry.getKey());
            for (Long docId : entry.getValue()) {
                if (urls.size() >= MAX_ITEM_IMAGES) {
                    break;
                }
                String url = urlMap.get(docId);
                if (hasText(url) && !urls.contains(url.trim())) {
                    urls.add(url.trim());
                }
            }
        }
        return result;
    }

    /** JSON 字符串数组解析（hutool），非法输入返回空列表。 */
    private List<String> jsonStringArray(String json) {
        if (!hasText(json)) {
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

    /** JSON 数字数组解析（hutool），非法输入返回空列表。 */
    private List<Long> jsonLongArray(String json) {
        if (!hasText(json)) {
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

    /**
     * 解析分类行关联的全部父分类 ID：parent_ids 为主，parent_id 兜底（兼容只写单父的历史行）。
     */
    private static Set<Long> resolveCategoryParentIds(Map<String, Object> row) {
        Set<Long> parentIds = new LinkedHashSet<>();
        Object rawParentIds = row.get("parentIds");
        if (rawParentIds != null) {
            for (String part : String.valueOf(rawParentIds).split(",")) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    parentIds.add(Long.valueOf(trimmed));
                } catch (NumberFormatException ignored) {
                    // 脏数据忽略即可，parent_id 仍会兜底
                }
            }
        }
        Object rawParentId = row.get("parentId");
        if (rawParentId instanceof Number && ((Number) rawParentId).longValue() > 0) {
            parentIds.add(((Number) rawParentId).longValue());
        }
        return parentIds;
    }

    /**
     * 小分类行展示的父分类名：多父时用「、」拼接全部父分类名，取不到时回退到 SQL 关联的主父名。
     */
    private static String buildParentNames(Set<Long> parentIds,
                                           Map<Long, Map<String, Object>> rawById,
                                           Object fallbackParentName) {
        List<String> names = new ArrayList<>();
        if (parentIds != null) {
            for (Long parentId : parentIds) {
                Map<String, Object> parent = rawById.get(parentId);
                Object name = parent == null ? null : parent.get("categoryName");
                if (name != null) {
                    names.add(String.valueOf(name));
                }
            }
        }
        if (names.isEmpty()) {
            return fallbackParentName == null ? null : String.valueOf(fallbackParentName);
        }
        return String.join("、", names);
    }

    /**
     * 管理端分类列表：按 CategoryBrief 取父分类名，多父用「、」拼接。
     *
     * <p>单独命名而不是重载 {@link #buildParentNames}，避免泛型擦除后的签名冲突。</p>
     */
    private static String buildParentNamesByBrief(Set<Long> parentIds,
                                                  Map<Long, CategoryBrief> briefs,
                                                  Object fallbackParentName) {
        List<String> names = new ArrayList<>();
        if (parentIds != null) {
            for (Long parentId : parentIds) {
                CategoryBrief parent = briefs.get(parentId);
                if (parent != null && parent.name != null) {
                    names.add(parent.name);
                }
            }
        }
        if (names.isEmpty()) {
            return fallbackParentName == null ? null : String.valueOf(fallbackParentName);
        }
        return String.join("、", names);
    }

    @Override
    public Map<String, Object> userCategories(Long userId, int page, int size, Integer level, String keyword) {
        boolean esAvailable = esUsable();
        if (userId == null) {
            return userEmptyPage(esAvailable);
        }

        // 分类数据走用户级缓存（单飞锁 + TTL），翻页与层级/关键字筛选都在内存里做
        UserCategoryData d = getUserCategoryData(userId);
        Map<Long, Map<String, Object>> rawById = d.rawById;

        Map<Long, Integer> levelById = new LinkedHashMap<>();
        Map<Long, Long> parentById = new HashMap<>();
        Map<Long, Set<Long>> parentIdsById = new HashMap<>();
        for (Map.Entry<Long, Map<String, Object>> e : rawById.entrySet()) {
            Map<String, Object> row = e.getValue();
            levelById.put(e.getKey(), row.get("level") instanceof Number
                    ? ((Number) row.get("level")).intValue() : 1);
            parentById.put(e.getKey(), toLongOrNull(row.get("parentId")));
            parentIdsById.put(e.getKey(), resolveCategoryParentIds(row));
        }
        // 父分类 → 子分类：小分类可挂多个大分类，按父集合逐个登记（大分类行展示「含其下 N 个小分类」）
        Map<Long, List<Long>> childrenByParent = new HashMap<>();
        for (Map.Entry<Long, Integer> e : levelById.entrySet()) {
            if (e.getValue() != 2) {
                continue;
            }
            for (Long parentId : parentIdsById.getOrDefault(e.getKey(), new LinkedHashSet<>())) {
                if (levelById.containsKey(parentId)) {
                    childrenByParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(e.getKey());
                }
            }
        }

        String kw = hasText(keyword) ? keyword.trim() : null;
        Integer lv = level == null || level <= 0 ? null : level;

        // 按层级/关键字过滤 + 分页（分类是「每个用户自己一套」的小数据集，内存分页毫秒级）
        int fromIndex = Math.max(0, (page - 1) * size);
        int matchedCount = 0;
        List<Long> pageIds = new ArrayList<>();
        for (Map<String, Object> row : rawById.values()) {
            Long categoryId = toLongOrNull(row.get("id"));
            if (categoryId == null) {
                continue;
            }
            Integer rowLevel = levelById.get(categoryId);
            if (lv != null && !lv.equals(rowLevel)) {
                continue;
            }
            String name = row.get("categoryName") == null
                    ? null : String.valueOf(row.get("categoryName"));
            if (kw != null && (name == null || !name.contains(kw))) {
                continue;
            }
            if (matchedCount >= fromIndex && matchedCount < fromIndex + size) {
                pageIds.add(categoryId);
            }
            matchedCount++;
        }

        // 以下均为缓存数据，不再查库/ES
        Set<Long> syncedCategoryIds = d.syncedCategoryIds;

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Long categoryId : pageIds) {
            Map<String, Object> raw = rawById.get(categoryId);
            if (raw == null) {
                continue;
            }
            Integer rowLevel = levelById.get(categoryId);
            String name = raw.get("categoryName") == null
                    ? null : String.valueOf(raw.get("categoryName"));

            // ES 里有该分类文档 = 已同步；取不到（开关未开 / 查询失败）给 null → 前端显示 --
            Boolean categorySynced = d.categoryEsAvailable
                    ? Boolean.valueOf(syncedCategoryIds.contains(categoryId)) : null;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("categoryId", categoryId);
            row.put("categoryIcon", raw.get("categoryIcon"));
            row.put("categoryName", name);
            row.put("parentId", parentById.get(categoryId));
            // 小分类可能挂多个大分类：父分类名按父集合拼接，避免只显示主父
            row.put("parentName", buildParentNames(parentIdsById.get(categoryId), rawById, raw.get("parentName")));
            row.put("level", rowLevel);
            row.put("status", raw.get("status"));
            row.put("createTime", raw.get("createTime"));
            row.put("updateTime", raw.get("updateTime"));
            row.put("childCount", rowLevel != null && rowLevel == 1
                    ? childrenByParent.getOrDefault(categoryId, new ArrayList<>()).size() : 0);
            row.put("categorySynced", categorySynced);
            row.put("categorySyncStatus", categorySynced == null ? "unknown"
                    : (categorySynced ? "success" : "pending"));
            rows.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", rows);
        data.put("items", rows);
        data.put("total", matchedCount);
        data.put("level", lv);
        data.put("esAvailable", d.esAvailable);
        // 分类索引：开关是否开启、状态是否可信（false 时行内显示 --）
        data.put("categoryEsEnabled", d.categoryEsEnabled);
        data.put("categoryEsAvailable", d.categoryEsAvailable);
        return data;
    }

    private Map<String, Object> userEmptyPage(boolean esAvailable) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", new ArrayList<>());
        data.put("items", new ArrayList<>());
        data.put("total", 0);
        data.put("esAvailable", esAvailable);
        return data;
    }

    /**
     * 本人分类列表的「基础数据」：分类行 + 分类在 ES 里的存在性，按 userId 缓存（单飞锁 + TTL）。
     * 同一 userId 并发只重算一次；翻页、切全部/大/小分类只做内存过滤分页。
     */
    private UserCategoryData getUserCategoryData(Long userId) {
        UserCategoryData entry = userCategoryCache.computeIfAbsent(userId, k -> new UserCategoryData());
        synchronized (entry) {
            long now = System.currentTimeMillis();
            if (entry.cachedAt > 0 && now - entry.cachedAt < USER_CATEGORY_TTL_MILLIS) {
                return entry;
            }
            // 先查库/ES、后赋值：任一步抛异常时条目保持「未加载」，不会被缓存成旧值
            List<Map<String, Object>> all = safeMapList(statsMapper.selectAllCategoriesByUser(userId));

            Map<Long, Map<String, Object>> rawById = new LinkedHashMap<>();
            for (Map<String, Object> row : all) {
                Long id = toLongOrNull(row.get("id"));
                if (id == null) {
                    continue;
                }
                rawById.put(id, row);
            }

            // 分类是否已同步：product_category 索引以分类 id 为文档 id，按 userId 取回 id 集合即可判定
            // （分类是物理删除，不需要像商品那样过滤 deleted）
            boolean categoryEsEnabled = elasticsearchConfig.isEnabled() && elasticsearchConfig.isCategoryEnabled();
            Set<Long> syncedCategoryIds = new HashSet<>();
            boolean categoryEsAvailable = false;
            if (categoryEsEnabled && System.currentTimeMillis() >= esCooldownUntil) {
                try {
                    List<ProductCategoryDocument> esCategories = categoryEsService.getCategoriesByUserId(userId);
                    if (esCategories != null) {
                        for (ProductCategoryDocument doc : esCategories) {
                            if (doc != null && doc.getId() != null) {
                                syncedCategoryIds.add(doc.getId());
                            }
                        }
                    }
                    categoryEsAvailable = true;
                } catch (Exception e) {
                    // 查询失败 = 状态未知，不能当成「都没同步」；共用 ES 熔断冷却
                    markEsFailure("categoryIds");
                    log.debug("[es-sync-stats] 取分类索引失败，分类同步状态本次按未知处理, userId={}", userId, e);
                }
            }

            entry.rawById = rawById;
            entry.syncedCategoryIds = syncedCategoryIds;
            entry.categoryEsEnabled = categoryEsEnabled;
            entry.categoryEsAvailable = categoryEsAvailable;
            entry.esAvailable = esUsable();
            entry.cachedAt = System.currentTimeMillis();
            evictOverflowUserCategoryCache(entry.cachedAt);
            return entry;
        }
    }

    /**
     * 本人分类缓存超限时清理过期条目（兜底，避免长期运行内存无界增长）；
     * 只在超限时才遍历，正常路径零额外开销。
     */
    private void evictOverflowUserCategoryCache(long now) {
        if (userCategoryCache.size() <= USER_CATEGORY_CACHE_MAX) {
            return;
        }
        userCategoryCache.entrySet().removeIf(e -> now - e.getValue().cachedAt >= USER_CATEGORY_TTL_MILLIS);
    }

    /**
     * 「本次关键字扫描能不能覆盖该卖家全部商品」。
     *
     * <p>扫描本身的硬上限是「{@link #MAX_SCAN_PAGES} 批 × {@link #SCAN_BATCH_SIZE} 行」。只要该卖家商品
     * 总数不超过这个量，批次上限就能覆盖他的全部商品 —— 此时再去掉时间预算（见
     * {@link #scanUserProductsByLike}），扫描一定能跑到底，<b>保证「哪怕只匹配一条老商品也搜得到」</b>，
     * 不会出现「明明有却显示未找到」。超过这个量的账号只能按时间预算截断，并用
     * {@code truncated/scanned} 如实告知前端。</p>
     *
     * <p>总数取 {@link #cachedCountProductsByUser}（≤10s 共享缓存，与概览同源，命中缓存不产生查询）；
     * 取不到时按「覆盖不了」处理，退回窗口扫描 —— 不能因为一次 COUNT 失败让搜索直接报错。</p>
     */
    private boolean keywordScanCoversAll(Long userId) {
        try {
            return cachedCountProductsByUser(userId) <= (long) MAX_SCAN_PAGES * SCAN_BATCH_SIZE;
        } catch (Exception e) {
            log.warn("[es-sync-stats] 关键字扫描覆盖判定取商品总数失败，按窗口扫描处理 userId={}", userId, e);
            return false;
        }
    }

    /**
     * 「单字 / 切不出 ngram」关键字的有界 LIKE 扫描。
     *
     * <p><b>为什么不在 SQL 里写 LIKE</b>：{@code LIKE '%x%'} 会让 {@code LIMIT} 被架空 —— 命中稀少时
     * MySQL 必须一直读到该用户全部商品才有结果可返回，Java 侧的时间预算拦不住单条 SQL。
     * 因此每批固定读 {@link #SCAN_BATCH_SIZE} 行（keyset {@code id < lastId}，走 idx_create_user_id），
     * 包含匹配放在内存里做；批次上限与时间预算沿用「按同步状态筛选」扫描的常量，
     * 单次请求的读行数上限 = {@link #MAX_SCAN_PAGES} × {@link #SCAN_BATCH_SIZE}。</p>
     *
     * <p>凑满 {@code wanted} 条立即停（本页已够用）——「快优先」，只有生僻关键字才会把预算跑满。
     * 返回的 {@code exhausted=false} 表示只扫了一段，调用方必须据此设置 {@code truncated}，
     * 让前端如实提示「已扫描 N 件商品，结果可能不完整」，而不是显示成「未找到」。</p>
     *
     * <p><b>{@code coverAll}（能不能一条都不漏）</b>：商品数不超过「批次上限 × 批大小」的账号
     * （见 {@link #keywordScanCoversAll(Long)}），批次上限本身已能覆盖其全部商品，因此这里<b>去掉时间预算</b>
     * —— 慢库上也不会把结果截断成「未找到」。超大账号仍按 {@link #MAX_SCAN_MILLIS} 截断并如实标注，
     * 否则一个关键字搜索会扫几十万行把请求拖死。</p>
     *
     * @param wanted   需要的命中条数（本页条数 + 1，用于判断「还有下一页」）
     * @param coverAll true = 本次扫描能覆盖该卖家全部商品（不设时间预算，保证不漏）
     */
    private LikeScanResult scanUserProductsByLike(Long userId, String keyword, int wanted, boolean coverAll) {
        List<Long> matched = new ArrayList<>();
        int scanned = 0;
        boolean exhausted = false;
        Long cursor = null;
        long deadline = coverAll ? 0L : System.currentTimeMillis() + MAX_SCAN_MILLIS;
        for (int batch = 0; batch < MAX_SCAN_PAGES && matched.size() < wanted; batch++) {
            // 时间预算兜底：超大账号不能让一个关键字搜索无限扫下去（0 = 不设预算，能扫完）
            if (deadline > 0 && System.currentTimeMillis() >= deadline) {
                break;
            }
            List<Product> rows = safeList(
                    statsMapper.selectUserProductScanRowsForLike(userId, cursor, SCAN_BATCH_SIZE));
            if (rows.isEmpty()) {
                exhausted = true;
                break;
            }
            for (Product row : rows) {
                if (containsKeyword(row.getName(), keyword) || containsKeyword(row.getDescription(), keyword)) {
                    matched.add(row.getId());
                    if (matched.size() >= wanted) {
                        break;
                    }
                }
            }
            scanned += rows.size();
            // 下一批从本批末条继续（id 倒序 → 批内最后一条即最小 id）
            cursor = rows.get(rows.size() - 1).getId();
            if (rows.size() < SCAN_BATCH_SIZE) {
                exhausted = true;
                break;
            }
        }
        matched.sort(Comparator.reverseOrder());
        return new LikeScanResult(matched, scanned, exhausted);
    }

    /**
     * 本人关键字全文检索（带执行时间上限，超时/失败返回 {@code null}）。
     *
     * <p>取数 SQL 见 {@link EsSyncStatsMapper#selectUserKeywordProductIds}：强制走
     * {@code idx_create_user_id}，避免「全文索引当驱动表 + 按卖家过滤」把成千上万条别人的商品
     * 取回来再丢掉（常见词实测极慢）；SQL 内自带 {@code MAX_EXECUTION_TIME} 上限，超时由 MySQL 中断，
     * 这里捕获后返回 {@code null}，由调用方降级为「有界窗口扫描」并如实标注结果不完整。
     * 超时属于预期内的降级（该关键字在本人商品里几乎不命中），因此只记一行日志、不打堆栈。</p>
     */
    private List<Long> loadUserKeywordIds(Long userId, String ftQuery, int cap) {
        try {
            return statsMapper.selectUserKeywordProductIds(userId, ftQuery, cap);
        } catch (Exception e) {
            log.warn("[es-sync-stats] 关键字全文检索超时或失败，降级为有界扫描 userId={} cap={} 原因={}",
                    userId, cap, e.getMessage());
            return null;
        }
    }

    /** 关键字包含判定（忽略大小写、空安全）：供「单字有界 LIKE 扫描」在内存里做匹配。 */
    private static boolean containsKeyword(String text, String keyword) {
        if (text == null || keyword == null || keyword.isEmpty()) {
            return false;
        }
        return text.toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT));
    }

    /**
     * 本人视角的商品查询条件：只含自己未删除的商品，按 id 倒序（与列表展示顺序一致）。
     * 只剩「同步失败」筛选（id IN，主键点查更优）与关键字搜索两条路径用它；
     * 默认态与状态筛选扫描改由 mapper 的 @Select 承担（索引提示只能写在表名之后，wrapper 拼不到）。
     */
    private LambdaQueryWrapper<Product> buildUserProductWrapper(Long userId, String keyword) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Product::getDeleted, 0);
        wrapper.eq(Product::getCreateUserId, userId);
        if (hasText(keyword)) {
            // 关键字改走 FULLTEXT（MATCH 列与索引 ft_product_search 一致：name + description）
            String kw = keyword.trim();
            Long keywordId = parseLong(kw);
            String ftPhrase = toFulltextQuery(kw);
            wrapper.and(w -> {
                if (keywordId != null) {
                    w.eq(Product::getId, keywordId);
                }
                if (ftPhrase != null) {
                    if (keywordId != null) {
                        w.or();
                    }
                    w.apply("MATCH(name, description) AGAINST ({0} IN BOOLEAN MODE)", ftPhrase);
                } else if (keywordId == null) {
                    // 关键字过短（< ngram 长度）无法全文检索，且不回退 LIKE（避免全表扫描）→ 无结果
                    w.apply("1 = 0");
                }
            });
        }
        wrapper.orderByDesc(Product::getId);
        return wrapper;
    }

    /**
     * 指定用户的同步失败商品 id 集合（带 ≤{@link #USER_FAILED_IDS_TTL_MILLIS} 用户级缓存 + 同一 userId 单飞）。
     *
     * <p>与管理端口径一致：同步记录为 failed、但若该商品「当前已在 ES 中」则视为已被后续同步救回，不计入。</p>
     *
     * <p><b>为什么要缓存</b>：这份取数是「查失败记录 + 一次 ES ids 存在性剔除」，而商品列表每次请求都会
     * 用到它（建行阶段要标「同步失败」）；关键字又是逐字输入、页面每敲一个字就重查一次，
     * 不缓存等于每次搜索都白付一次 DB + ES 往返 —— 这是「搜索慢」里与关键字无关的固定开销。</p>
     */
    private Set<Long> loadUserFailedIds(Long userId) {
        if (userId == null) {
            return new HashSet<>();
        }
        UserFailedIdsEntry entry = userFailedIdsCache.computeIfAbsent(userId, key -> new UserFailedIdsEntry());
        // 以条目自身为锁：同一 userId 的并发请求只有一个真正取数，其余复用它的结果
        synchronized (entry) {
            long now = System.currentTimeMillis();
            if (entry.cachedAt > 0 && now - entry.cachedAt < USER_FAILED_IDS_TTL_MILLIS) {
                return entry.ids;
            }
            // 先取数、后赋值：抛异常时条目保持「未加载」，不会被缓存成旧值
            Set<Long> fresh = loadUserFailedIdsDetail(userId).ids;
            entry.ids = fresh;
            entry.cachedAt = System.currentTimeMillis();
            evictOverflowUserFailedIds(entry.cachedAt);
            return fresh;
        }
    }

    /**
     * 本人失败集合缓存超限时清理过期条目（兜底，避免长期运行内存无界增长）；
     * 只在超限时才遍历，正常路径零额外开销。
     */
    private void evictOverflowUserFailedIds(long now) {
        if (userFailedIdsCache.size() <= USER_FAILED_IDS_CACHE_MAX) {
            return;
        }
        userFailedIdsCache.entrySet().removeIf(
                e -> now - e.getValue().cachedAt >= USER_FAILED_IDS_TTL_MILLIS);
    }

    /**
     * 同上，并额外回传「取数是否触到 {@link #FAILED_ID_LIMIT} 上限」。
     *
     * <p>取数 SQL 自带 LIMIT：返回条数触顶即说明真实失败商品更多，此时失败数会偏低，
     * 差额会被 {@code 未同步 = 总数 − 已同步 − 失败} 吸收。调用方（本人概览）必须把这一点
     * 如实暴露给前端（显示 {@code ≥limit}），而不是静默少算 —— 口径与管理端一致。</p>
     */
    private UserFailedIds loadUserFailedIdsDetail(Long userId) {
        if (userId == null || !esUsable()) {
            return new UserFailedIds(new HashSet<>(), false);
        }
        List<Long> failedIds = safeList(statsMapper.selectFailedProductIdsByUser(userId, FAILED_ID_LIMIT));
        // 判据同管理端：SQL 返回的是「去重后的商品 id」，条数触顶 ⇒ 真实失败商品更多
        boolean truncated = failedIds.size() >= FAILED_ID_LIMIT;
        if (failedIds.isEmpty()) {
            return new UserFailedIds(new HashSet<>(), truncated);
        }
        Set<Long> inEs = findExistingInEs(failedIds);
        Set<Long> result = new HashSet<>();
        for (Long id : failedIds) {
            if (!inEs.contains(id)) {
                result.add(id);
            }
        }
        return new UserFailedIds(result, truncated);
    }

    /**
     * 读取指定用户的商品总数（≤10s 缓存 + 同一 userId 单飞），概览与商品列表共用（保证两处 total 同源）。
     * 只允许用于「无筛选」口径（无关键字、无失败筛选、状态为空或 all）；筛选态的 total 是另一套口径，不得复用。
     * 失败不落缓存、异常照常上抛：查不到数不能被伪装成 0，否则页面会把「查库失败」显示成「没有商品」。
     */
    private long cachedCountProductsByUser(Long userId) {
        if (userId == null) {
            // 两个调用方都已提前判空，这里只保留原行为（不缓存、不抛异常）
            return statsMapper.countProductsByUser(null);
        }
        UserProductCountEntry entry = userProductCountCache.computeIfAbsent(
                userId, key -> new UserProductCountEntry());
        // 以条目自身为锁：同一 userId 的并发请求只有一个真正查库，其余复用它的结果
        synchronized (entry) {
            long now = System.currentTimeMillis();
            if (entry.cachedAt > 0 && now - entry.cachedAt < USER_PRODUCT_COUNT_TTL_MILLIS) {
                return entry.count;
            }
            // 先查库、后赋值：抛异常时条目保持「未加载」，不会被缓存成旧值
            long fresh = statsMapper.countProductsByUser(userId);
            entry.count = fresh;
            entry.cachedAt = System.currentTimeMillis();
            evictOverflowUserProductCounts(entry.cachedAt);
            return fresh;
        }
    }

    /**
     * 本人商品总数缓存超限时清理过期条目（兜底，避免长期运行内存无界增长）；
     * 只在超限时才遍历，正常路径零额外开销。
     */
    private void evictOverflowUserProductCounts(long now) {
        if (userProductCountCache.size() <= USER_PRODUCT_COUNT_CACHE_MAX) {
            return;
        }
        userProductCountCache.entrySet().removeIf(
                e -> now - e.getValue().cachedAt >= USER_PRODUCT_COUNT_TTL_MILLIS);
    }

    /**
     * 业务库当前最大商品 id，用作 ES 查询的 id 上界。
     *
     * <p>作用：把「已同步」的 ES 查询限定在业务库 id 空间内，排除 ES 里残留/外部文档
     * （实测存在 ES 水位远高于 MySQL 的环境，这类文档在业务库不存在，会占满 ES 分页前几页）。</p>
     *
     * <p>性能：{@code SELECT MAX(id) FROM sys_product} 是主键索引下潜，不做 COUNT；
     * 失败时返回 {@code null}（= 不加范围限制），不影响主流程。</p>
     */
    private Long loadDbMaxProductId() {
        try {
            return productMapper.selectMaxId();
        } catch (Exception e) {
            log.warn("[es-sync-stats] 读取业务库最大商品 id 失败，ES 查询将不加 id 范围限制", e);
            return null;
        }
    }

    /**
     * 按 id 批量校验这些商品在业务库是否还存在（只取 id），供「已同步」列表剔除 ES 残留文档；
     * 不剔除会让列表出现点不开的商品。校验失败时不做剔除（宁可多显示，也不让整页变空）。
     */
    private Set<Long> loadOwnedProductIds(Long userId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new HashSet<>();
        }
        try {
            List<Long> rows = statsMapper.selectOwnedProductIdsByIds(userId, ids);
            return rows == null ? new HashSet<>() : new HashSet<>(rows);
        } catch (Exception e) {
            log.warn("[es-sync-stats] ES 文档存活校验失败，跳过剔除 userId={} size={}", userId, ids.size(), e);
            return new HashSet<>(ids);
        }
    }

    /**
     * 把 ES 商品文档转成列表行的数据载体（{@link Product}），供 ES 路径与 DB 路径共用同一套建行逻辑
     * （商品名取 description 优先、分类名解析、多图解析），保证两条路径的字段口径与回退规则一致。
     * 只填行需要的字段：status / categoryId / imageList / imageDocIds 等同步时已冗余进文档，无需回 DB 取。
     */
    private Product toRowProduct(ProductDocument doc) {
        Product product = new Product();
        product.setId(doc.getId());
        product.setCreateUserId(doc.getCreateUserId());
        product.setName(doc.getName());
        product.setDescription(doc.getDescription());
        product.setMainImage(doc.getMainImage());
        product.setMainImageDocId(doc.getMainImageDocId());
        product.setImageList(doc.getImageList());
        product.setImageDocIds(doc.getImageDocIds());
        product.setStatus(doc.getStatus());
        product.setCategoryId(doc.getCategoryId());
        product.setUpdateTime(doc.getUpdateTime());
        return product;
    }

    /**
     * 按 id 顺序回 DB 取「属于该用户且未删除」的商品，供「未同步」筛选确定最终页后回填明细。
     * 返回顺序与入参 {@code ids} 一致（调用方无需再排序）；取不到明细的行被丢弃，返回条数可能少于入参。
     */
    private List<Product> loadOwnedProductsInEsOrder(Long userId, List<Long> ids) {
        List<Product> result = new ArrayList<>(ids == null ? 0 : ids.size());
        if (ids == null || ids.isEmpty()) {
            return result;
        }
        Map<Long, Product> byId = new HashMap<>(ids.size());
        List<Product> rows = statsMapper.selectOwnedProductsByIds(userId, ids);
        if (rows != null) {
            for (Product product : rows) {
                if (product != null && product.getId() != null) {
                    byId.put(product.getId(), product);
                }
            }
        }
        for (Long id : ids) {
            Product product = byId.get(id);
            if (product != null) {
                result.add(product);
            }
        }
        return result;
    }

    /**
     * 指定用户在某个数值字段上的 terms 聚合（只统计该用户自己的已同步文档）。
     * 比管理端的全平台聚合多了 {@code createUserId} 过滤：桶数只与该用户自己的分类数相当，无需担心 size 截断。
     */
    private Map<Long, Long> aggTermsForUser(Long userId, String field, int size) {
        if (userId == null || !esUsable()) {
            return new HashMap<>();
        }
        try {
            BoolQueryBuilder bool = QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("deleted", 0))
                    .must(QueryBuilders.termQuery("createUserId", userId));
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(bool)
                    .addAggregation(AggregationBuilders.terms("byField").field(field).size(size))
                    .withPageable(PageRequest.of(0, 1))
                    .build();
            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            Terms terms = extractTerms(hits, "byField");
            if (terms == null) {
                return new HashMap<>();
            }
            Map<Long, Long> buckets = new HashMap<>();
            for (Terms.Bucket bucket : terms.getBuckets()) {
                buckets.put(bucket.getKeyAsNumber().longValue(), bucket.getDocCount());
            }
            return buckets;
        } catch (Exception e) {
            markEsFailure("terms:user:" + field);
            log.debug("[es-sync-stats] 本人 ES 字段聚合失败, userId={}, field={}", userId, field, e);
            return new HashMap<>();
        }
    }

    // ==================== 内部方法 ====================

    /** ngram 分词长度，须与 MySQL 服务端 {@code ngram_token_size} 一致。 */
    private static final int NGRAM_TOKEN_SIZE = 2;

    /** 关键字全文候选上限：高频词（如「包邮」）命中数百万时只取前 cap 个候选，避免 COUNT/全排序超时。 */
    private static final int KEYWORD_CANDIDATE_CAP = 5000;

    /**
     * 关键字 → FULLTEXT BOOLEAN MODE 串（如 {@code +mo +ov +ve}）：按空白/标点分段，各段取
     * {@code ngram_token_size} 字 ngram 并用 {@code +} 连接（ngram 索引在 BOOLEAN MODE 下不会自动分词）。
     *
     * @return 无可用 ngram（每段都短于 ngram 长度）时返回 {@code null}，调用方视为无结果。
     */
    private static String toFulltextQuery(String keyword) {
        if (keyword == null) {
            return null;
        }
        // 以空白 + 布尔操作符/引号/反斜杠为分隔（作为分段边界，不参与 ngram）
        Set<String> grams = new LinkedHashSet<>();
        for (String seg : keyword.split("[\\s+\\-><()~*\"@\\\\]+")) {
            for (int i = 0; i + NGRAM_TOKEN_SIZE <= seg.length(); i++) {
                grams.add(seg.substring(i, i + NGRAM_TOKEN_SIZE));
            }
        }
        if (grams.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String gram : grams) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append('+').append(gram);
        }
        return sb.toString();
    }

    /** 公共筛选条件（不含关键字）：deleted=0 + 用户/来源/时间范围 + 排序（默认按最近变更倒序） */
    private LambdaQueryWrapper<Product> baseWrapper(String userId, String sourceType, TimeRange range,
                                                     String sortType) {
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Product::getDeleted, 0);
        Long uid = parseLong(userId);
        if (uid != null) {
            wrapper.eq(Product::getCreateUserId, uid);
        }
        Integer type = null;
        if (hasText(sourceType)) {
            try {
                type = Integer.valueOf(sourceType.trim());
            } catch (NumberFormatException ignored) {
                // 非法值忽略
            }
        }
        if (type != null) {
            wrapper.eq(Product::getSourceType, type);
        }
        if (range.start != null) {
            wrapper.ge(Product::getCreateTime, range.start);
        }
        if (range.end != null) {
            wrapper.le(Product::getCreateTime, range.end);
        }
        // 排序口径：默认「最近变更优先」——编辑/下架/改分类都不改变商品 id，原按 id 倒序会让改动过的
        // 老商品永远沉在列表深处（客户反馈「修改后看不到最新变更数据」），故改按 update_time 倒序；
        // sortType=id 时保留历史行为。update_time 已有单列索引 idx_product_update_time，可反向扫。
        if (isIdSort(sortType)) {
            wrapper.orderByDesc(Product::getId);
        } else {
            wrapper.orderByDesc(Product::getUpdateTime).orderByDesc(Product::getId);
        }
        return wrapper;
    }

    /** 排序口径判定：仅 {@code id} 走历史「商品ID倒序」，其余（含默认 {@code updated}）按最近变更倒序 */
    private boolean isIdSort(String sortType) {
        return "id".equalsIgnoreCase(sortType == null ? "" : sortType.trim());
    }

    /**
     * 按当前排序口径重排内存里的商品行。
     *
     * <p>用途：{@code selectBatchIds} 不保证返回顺序（ES 分页路径按 id 集合回查 DB 后必须重排）。
     * 默认按 {@code update_time} 倒序（空值排最后）、同刻再按 id 倒序；{@code sortType=id} 为历史行为。</p>
     */
    private void sortCandidates(List<Product> candidates, String sortType) {
        if (candidates == null || candidates.isEmpty()) {
            return;
        }
        if (isIdSort(sortType)) {
            candidates.sort(Comparator.comparing(Product::getId).reversed());
            return;
        }
        candidates.sort(Comparator
                .comparing((Product p) -> p.getUpdateTime() == null
                        ? LocalDateTime.MIN : p.getUpdateTime())
                .thenComparing(Product::getId)
                .reversed());
    }

    /**
     * 商品列表关键字筛选：仅匹配 商品ID / 名称 / 描述（不含货号、条码）。
     * 纯数字同时尝试「主键精确」与「MATCH(name, description)」覆盖「描述是纯数字」的场景；
     * 该分支仅在 products() 的文字路径被调用，纯数字路径由 products() 拆查询规避全表扫描。
     */
    private LambdaQueryWrapper<Product> buildProductWrapper(String keyword, String userId,
                                                            String sourceType, TimeRange range,
                                                            String sortType) {
        LambdaQueryWrapper<Product> wrapper = baseWrapper(userId, sourceType, range, sortType);
        if (hasText(keyword)) {
            // 关键字改走 FULLTEXT（替代原 LIKE 全表扫描）：商品ID 精确 OR 名称/描述短语匹配
            String kw = keyword.trim();
            Long keywordId = parseLong(kw);
            String ftPhrase = toFulltextQuery(kw);
            wrapper.and(w -> {
                if (keywordId != null) {
                    w.eq(Product::getId, keywordId);
                }
                if (ftPhrase != null) {
                    if (keywordId != null) {
                        w.or();
                    }
                    w.apply("MATCH(name, description) AGAINST ({0} IN BOOLEAN MODE)", ftPhrase);
                } else if (keywordId == null) {
                    // 关键字过短（< ngram 长度）无法全文检索，且不回退 LIKE（全局会全表扫描）→ 无结果
                    w.apply("1 = 0");
                }
            });
        }
        return wrapper;
    }

    private Map<String, Object> emptyPage() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", new ArrayList<>());
        data.put("items", new ArrayList<>());
        data.put("total", 0);
        return data;
    }

    // ==================== 用户列表 / 用户经营总览 共用逻辑 ====================

    /**
     * 取用户 → 按同步状态过滤 → 排序（失败数 → 未同步 → 一共 → 用户ID）。
     *
     * <p>「用户列表」与「用户经营总览」共用同一份实现，避免两处筛选/排序口径漂移。
     * 用户量级约千人，全量计算后内存过滤/排序/分页，保证筛选与分页准确。</p>
     */
    private List<UserBaseRow> loadUserRows(StatsCache stats, String keyword, String status) {
        Map<Long, Long> totalMap = stats.totalByUser;
        Map<Long, Long> syncedMap = stats.syncedByUser;
        Map<Long, Long> failedMap = stats.failedByUser;
        // 分类「自身」已同步数：复用同一份快照（categoryBrief ∩ esCategoryIds）做一次内存聚合，
        // 不新增 SQL / ES 查询；分类索引不可用时返回 null → 前端显示「-」（不降级为 0）
        Map<Long, int[]> syncedCategoryCountByUser = buildSyncedCategoryCountByUser(stats);

        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getDeleted, 0);
        if (hasText(keyword)) {
            Long keywordId = parseLong(keyword.trim());
            wrapper.and(w -> {
                if (keywordId != null) {
                    w.eq(User::getId, keywordId).or();
                }
                w.like(User::getUsername, keyword.trim())
                        .or().like(User::getNickname, keyword.trim())
                        .or().like(User::getPhone, keyword.trim());
            });
        }

        List<UserBaseRow> rows = new ArrayList<>();
        for (User user : userMapper.selectList(wrapper)) {
            long total = totalMap.getOrDefault(user.getId(), 0L);
            long synced = syncedMap.getOrDefault(user.getId(), 0L);
            long failed = failedMap.getOrDefault(user.getId(), 0L);
            if (total <= 0) {
                continue;
            }
            // 与总量卡片保持同一口径：已同步按 min(已同步, 总数) 计入，
            // 避免某用户 ES 文档多于 DB 商品时「未同步」被无解释地钳成 0
            long pending = Math.max(0L, total - Math.min(synced, total) - failed);
            if (!matchUserStatus(status, synced, pending, failed)) {
                continue;
            }
            // 用户列表：分类「总数」来自 DB 分组（categoryCountByUser），分类「已同步」来自同一快照
            // 里的分类索引判定（syncedCategoryCountByUser）。两者层级口径一致（均取 level 列）。
            // 已同步数仅在分类索引不可用（map 为 null）时为 null → 前端显示「-」；用户无已同步分类时为 0。
            int[] categoryCounts = stats.categoryCountByUser.get(user.getId());
            Integer level1SyncedCategories = null;
            Integer level2SyncedCategories = null;
            if (syncedCategoryCountByUser != null) {
                int[] syncedCounts = syncedCategoryCountByUser.get(user.getId());
                level1SyncedCategories = syncedCounts == null ? 0 : syncedCounts[0];
                level2SyncedCategories = syncedCounts == null ? 0 : syncedCounts[1];
            }
            rows.add(new UserBaseRow(user, total, synced, pending, failed,
                    categoryCounts == null ? 0 : categoryCounts[0],
                    categoryCounts == null ? 0 : categoryCounts[1],
                    level1SyncedCategories, level2SyncedCategories,
                    resolveUserStatus(synced, pending, failed)));
        }

        rows.sort(Comparator
                .comparingLong((UserBaseRow r) -> -r.failed)
                .thenComparingLong(r -> -r.pending)
                .thenComparingLong(r -> -r.total)
                .thenComparingLong(r -> r.user.getId()));
        return rows;
    }

    /**
     * 每个「用户 + 层级」已写入分类索引（{@code product_category}）的分类数。
     *
     * @return userId → [大分类已同步数, 小分类已同步数]；{@code null} = 分类索引不可用（前端显示「-」）
     */
    private Map<Long, int[]> buildSyncedCategoryCountByUser(StatsCache stats) {
        if (!stats.categoryEsAvailable || stats.esCategoryIds == null) {
            return null;
        }
        Map<Long, int[]> syncedByUser = new HashMap<>();
        for (CategoryBrief brief : stats.categoryBrief.values()) {
            if (brief.id == null || brief.userId == null || !stats.esCategoryIds.contains(brief.id)) {
                continue;
            }
            int[] counts = syncedByUser.computeIfAbsent(brief.userId, k -> new int[2]);
            counts[brief.level == 2 ? 1 : 0]++;
        }
        return syncedByUser;
    }

    /** 内存分页（越界返回空列表，不抛异常）。 */
    private <T> List<T> pageSlice(List<T> rows, int page, int size) {
        int fromIndex = Math.max(0, (page - 1) * size);
        if (fromIndex >= rows.size()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(rows.subList(fromIndex, Math.min(fromIndex + size, rows.size())));
    }

    /**
     * 基础行字段（与既有「用户列表」完全一致，保证两个 Tab 同源可比）。
     *
     * @param avatarUrls 当页用户头像（{@link #loadAvatarUrls}），取不到时值为 null，
     *                   前端据此回落默认头像 / 昵称首字母
     */
    private Map<String, Object> toUserRow(UserBaseRow row, Map<Long, String> avatarUrls) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("userId", row.user.getId());
        item.put("avatarUrl", avatarUrls.get(row.user.getId()));
        item.put("username", row.user.getUsername());
        item.put("nickname", row.user.getNickname());
        item.put("phone", row.user.getPhone());
        item.put("totalProducts", row.total);
        item.put("syncedProducts", row.synced);
        item.put("pendingProducts", row.pending);
        item.put("failedProducts", row.failed);
        item.put("level1Categories", row.level1Categories);
        item.put("level2Categories", row.level2Categories);
        // 分类「自身」已同步数：null = 分类索引不可用（前端显示「-」，不降级为 0）
        item.put("level1SyncedCategories", row.level1SyncedCategories);
        item.put("level2SyncedCategories", row.level2SyncedCategories);
        item.put("status", row.status);
        return item;
    }

    /**
     * 当页用户头像（用户ID → 可访问URL）。
     *
     * <p>优先级：{@code avatar_doc_id} 解析出的文档 URL &gt; {@code avatar_url}，
     * 与 {@link UserAvatarResolver} 一致；只对<b>当前页</b>用户解析（1 次批量查询），
     * 不按用户循环单查，也不影响「每页最多 6 条批量语句」的性能模型。</p>
     *
     * <p><b>刻意不回落到 {@code avatar_name}</b>：它存的是文件名（如 {@code images/avatar/xx.jpg}）
     * 而不是可访问地址，当 URL 用必然 404；管理端其它列表（用户列表 / 人气榜）同样只用 avatarUrl。
     * 三种来源都取不到时值为 {@code null}，由前端回落默认头像 / 昵称首字母。</p>
     */
    private Map<Long, String> loadAvatarUrls(List<UserBaseRow> pageRows) {
        List<User> users = new ArrayList<>(pageRows.size());
        for (UserBaseRow row : pageRows) {
            users.add(row.user);
        }
        return resolveAvatarUrls(users);
    }

    /**
     * 按用户 id 集合批量解析头像（分类列表「归属用户」列用）。
     *
     * <p>只对本页出现的用户做一次批量查询（无 N+1）；用户被删除 / 无头像时值为 null，
     * 由前端回落默认头像与昵称首字母。</p>
     */
    private Map<Long, String> loadAvatarUrlsByUserIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return new HashMap<>();
        }
        List<User> users = userMapper.selectBatchIds(userIds);
        return resolveAvatarUrls(users == null ? new ArrayList<>() : users);
    }

    /**
     * 头像 URL 解析（{@code avatar_doc_id} 文档 URL &gt; {@code avatar_url}，
     * 刻意不回落 {@code avatar_name}）。与「用户列表」同一口径。
     */
    private Map<Long, String> resolveAvatarUrls(List<User> users) {
        Map<Long, String> result = new HashMap<>();
        if (users == null || users.isEmpty()) {
            return result;
        }
        Map<Long, String> docUrls = userAvatarResolver.resolveDocUrls(users);
        for (User user : users) {
            if (user == null || user.getId() == null) {
                continue;
            }
            String url = user.getAvatarDocId() == null ? null : docUrls.get(user.getAvatarDocId());
            if (!StringUtils.hasText(url)) {
                url = user.getAvatarUrl();
            }
            result.put(user.getId(), url);
        }
        return result;
    }

    /**
     * 当页经营指标批量取数（今日上新 / 我的关注 / 我的粉丝 / 人气）。
     *
     * <p>全部按集合批量，绝不按用户循环单查（常态 3 批 + 兜底最多 3 批）：</p>
     * <ol>
     *   <li>ES {@code _mget} 一次读当页 {@code shop_stat_view}（今日上新 + 粉丝）；</li>
     *   <li>ES 未命中（或命中但是全 0 基线文档）的用户，按「查询失败降级 MySQL」开关批量读
     *       {@code shop_info → shop_stat}（今日上新）与 {@code user_follow}（粉丝）；</li>
     *   <li>{@code user_follow} 批量 GROUP BY 取「我的关注」（ES 无该字段，固定查库）；</li>
     *   <li>人气：复用 ① 的 ES {@code shop_stat_view} 结果取
     *       {@code popularity + popularity_base}，再叠加 Redis 尚未落库的增量
     *       （与小程序 {@code /user/shop/visit-count} 同一口径）。</li>
     * </ol>
     */
    private BusinessMetrics loadBusinessMetrics(Collection<Long> userIds) {
        BusinessMetrics metrics = new BusinessMetrics();
        if (userIds == null || userIds.isEmpty()) {
            return metrics;
        }

        // ① ES 批量读 shop_stat_view
        Map<Long, ShopStatViewElasticsearchService.ShopStatRead> reads =
                shopStatViewEsService.getUserStatsByIds(userIds);
        Set<Long> needFallback = new LinkedHashSet<>();
        for (Long userId : userIds) {
            ShopStatViewElasticsearchService.ShopStatRead read = reads.get(userId);
            // 「可用」= 命中 且 至少一个指标 > 0：ES 里有新商家初始化写入的全 0 基线文档，
            // 只按 found 判定会让新商家永远显示 0 且永不降级
            if (ShopStatViewElasticsearchService.isUsable(read)) {
                metrics.newToday.put(userId, toLong(read.getData().get("dynamicNum")));
                metrics.fansCount.put(userId, toLong(read.getData().get("fansCount")));
            } else {
                needFallback.add(userId);
            }
        }
        metrics.esHitCount = userIds.size() - needFallback.size();

        // ② 兜底：受开关控制；关掉开关时这两列保持缺失 → 前端显示 `-`（不是 0）
        if (!needFallback.isEmpty() && elasticsearchConfig.isMysqlFallbackEnabled()) {
            metrics.degradedUserIds.addAll(needFallback);
            loadShopStatFallbackBatch(needFallback, metrics);
        }

        // ③ 我的关注（固定 DB，批量 GROUP BY，走 idx_user_follow_follower_status_following）
        try {
            metrics.followingCount.putAll(countByUserIds(
                    safeMapList(userFollowMapper.countFollowingByUserIds(userIds))));
        } catch (Exception e) {
            log.warn("[es-sync-stats] 批量统计关注数失败，该列按 0 处理", e);
        }

        // ④ 人气：统一为小程序 /user/shop/visit-count 口径
        //    = ES shop_stat_view(popularity + popularity_base) + Redis 尚未落库的增量。
        //    ES 部分直接复用 ① 的 reads（不再二次打 ES）；Redis 增量走 ShopStatService 批量方法。
        try {
            for (Long userId : userIds) {
                ShopStatViewElasticsearchService.ShopStatRead read = reads.get(userId);
                long pop = 0L;
                if (read != null && read.getData() != null) {
                    pop = toLong(read.getData().get("popularity"))
                            + toLong(read.getData().get("popularityBase"));
                }
                metrics.popularity.put(userId, pop);
            }
            Map<Long, Long> pendingDeltas = shopStatService.getPendingPopularityDeltas(userIds);
            if (pendingDeltas != null) {
                pendingDeltas.forEach((userId, delta) ->
                        metrics.popularity.merge(userId, delta == null ? 0L : delta, Long::sum));
            }
        } catch (Exception e) {
            log.warn("[es-sync-stats] 批量查询人气失败，该列按 0 处理", e);
        }
        return metrics;
    }

    /**
     * ES {@code shop_stat_view} 未命中时的批量兜底（全部走主库小表，每批一次 IN 查询）。
     *
     * <p>口径与「店铺统计」页 {@code ShopDataStatsController.loadShopStatFallback} 一致：
     * {@code shop_info.uk_user_id} 反查 shopId → {@code shop_stat} 主键读「今日上新」→
     * {@code user_follow} 批量取粉丝数。查询失败时留空，由前端显示 `-`。</p>
     */
    private void loadShopStatFallbackBatch(Collection<Long> userIds, BusinessMetrics metrics) {
        try {
            List<ShopInfo> shops = shopInfoMapper.selectList(new LambdaQueryWrapper<ShopInfo>()
                    .in(ShopInfo::getUserId, userIds));
            Map<Long, Long> shopIdByUser = new HashMap<>();
            for (ShopInfo shop : shops) {
                if (shop != null && shop.getUserId() != null && shop.getId() != null) {
                    shopIdByUser.put(shop.getUserId(), shop.getId());
                }
            }
            if (!shopIdByUser.isEmpty()) {
                List<ShopStat> stats = shopStatMapper.selectBatchIds(new ArrayList<>(shopIdByUser.values()));
                Map<Long, Long> dynamicByShop = new HashMap<>();
                for (ShopStat stat : stats) {
                    if (stat != null && stat.getShopId() != null) {
                        dynamicByShop.put(stat.getShopId(),
                                stat.getDynamicNum() == null ? 0L : stat.getDynamicNum());
                    }
                }
                shopIdByUser.forEach((userId, shopId) -> {
                    Long dynamicNum = dynamicByShop.get(shopId);
                    if (dynamicNum != null) {
                        metrics.newToday.put(userId, dynamicNum);
                    }
                });
            }
        } catch (Exception e) {
            log.warn("[es-sync-stats] 兜底查询 shop_stat 失败，今日上新列留空", e);
        }

        try {
            metrics.fansCount.putAll(countByUserIds(
                    safeMapList(userFollowMapper.countFollowersByUserIds(userIds))));
        } catch (Exception e) {
            log.warn("[es-sync-stats] 兜底查询粉丝数失败，该列留空", e);
        }
    }

    /** 把 {@code {userId, cnt}} 形状的批量统计结果转成 Map（为 0 的行不在结果里，缺省即 0）。 */
    private Map<Long, Long> countByUserIds(List<Map<String, Object>> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Map<String, Object> row : rows) {
            Long userId = toLongOrNull(row.get("userId"));
            if (userId != null) {
                map.put(userId, toLong(row.get("cnt")));
            }
        }
        return map;
    }

    /** {@code shop_stat_view} 链路是否开启（防御性包装，开关读取本身不抛异常）。 */
    private boolean safeShopStatViewEnabled() {
        try {
            return shopStatViewEsService.isEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    /** 全平台有效商品总数 = 各用户精确计数之和（复用缓存，见 {@link #loadTotalByUser()}）。 */
    private long loadTotalProducts() {
        return sumValues(loadTotalByUser().values());
    }

    /**
     * 各用户的有效商品数（<b>精确值</b>，带 {@value #USER_METRICS_TTL_MILLIS} 毫秒缓存）。
     *
     * <p>不再读 {@code shop_stat}：实测该表严重漂移（合计偏低约 25%），且会导致
     * 「product_total=0 但实际有商品」的用户被整行漏掉。</p>
     *
     * <p>改用 {@code FORCE INDEX (idx_user_del_status)} 的精确分组查询（实测约 4.5 秒），
     * 并由缓存兜住：缓存**过期时先返回旧值、再后台异步刷新**（stale-while-revalidate），
     * 因此这 4.5 秒只在冷启动时阻塞一次，之后任何请求（含刷新按钮）都不会再等它。</p>
     */
    private Map<Long, Long> loadTotalByUser() {
        Map<Long, Long> cached = totalByUserCache;
        // 同 loadStats：冷启动且已有重算在跑时先等它发布，但重算任务自己不等（那个缓存只有它能填）
        if (cached == null && snapshotComputing && !isRecomputeThread()) {
            long waitStart = System.currentTimeMillis();
            long deadline = waitStart + COLD_REBUILD_WAIT_MILLIS;
            while (totalByUserCache == null && snapshotComputing && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(COLD_REBUILD_POLL_MILLIS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            cached = totalByUserCache;
            log.info("[es-sync-stats] 冷启动等待重算发布每用户商品数 {}ms（{}）",
                    System.currentTimeMillis() - waitStart, cached == null ? "仍为空，自己兜底" : "已复用");
        }
        if (cached == null) {
            // 冷启动：首次必须同步取一次（约 4.5 秒，仅一次）。
            //
            // 加锁 + 双重检查：管理端「卡片区」与「列表区」是**并行**发起的两个请求，
            // 若同时冷启动会各自查一次库（缓存击穿，DB 压力翻倍且两边都等 4.5 秒）。
            // 这里保证只有第一个请求真正查库，第二个等它写完后直接复用结果。
            synchronized (totalByUserLock) {
                if (totalByUserCache == null) {
                    // 同步写入：版本号 +1，让在此之前提交的后台重算结果作废
                    totalByUserVersion.incrementAndGet();
                    return queryTotalByUser();
                }
                return totalByUserCache;
            }
        }
        if (System.currentTimeMillis() - totalByUserCachedAt >= USER_METRICS_TTL_MILLIS) {
            // 已过期：**立刻返回旧值**，后台异步刷新，避免让用户请求等这 4.5 秒
            long expectedVersion = totalByUserVersion.get();
            refreshAsync(totalByUserGuard, "每用户商品数", () -> {
                if (totalByUserVersion.get() != expectedVersion) {
                    log.info("[es-sync-stats] 各用户商品数后台重算结果已过期（期间发生同步刷新）version={}->{}，丢弃本次结果",
                            expectedVersion, totalByUserVersion.get());
                    return;
                }
                queryTotalByUser();
            });
        }
        return cached;
    }

    /** 真正执行精确分组查询并写入缓存（约 4.5 秒，调用方须在后台线程或能接受阻塞的场景使用）。 */
    private Map<Long, Long> queryTotalByUser() {
        Map<Long, Long> map = new HashMap<>();
        for (Map<String, Object> row : safeMapList(statsMapper.selectProductCountByUser())) {
            Long userId = toLongOrNull(row.get("userId") != null
                    ? row.get("userId") : row.get("create_user_id"));
            if (userId != null) {
                map.put(userId, toLong(row.get("cnt")));
            }
        }
        totalByUserCache = map;
        totalByUserCachedAt = System.currentTimeMillis();
        return map;
    }

    /**
     * 商品表侧慢层指标，60 秒缓存 + stale-while-revalidate：过期先返回旧值、后台重算，
     * 因此「刷新」不等这三条扫描；真实统计时间由 {@code denominatorAgeSeconds} 暴露给页面。
     */
    /**
     * 分类索引存在性：以数据库应同步清单为输入，批量判定哪些分类已写入 {@code product_category} 索引。
     *
     * <p><b>为什么单独做长 TTL 缓存</b>：这是一次千级 id 的 {@code _mget}，在 ES 被 Canal 洪水拖慢时
     * 实测 11~22 秒，单次就吃掉重算总耗时的三分之二；而分类索引变化极慢，没有每 60 秒重查的必要。
     * 过期时沿用旧值 + 后台异步刷新，与其它慢查询同一套 SWR 策略。</p>
     *
     * <p>ES 前置条件不满足（开关未开 / 熔断中 / ES 不可用）时不查也不刷，直接沿用上次结果，
     * 避免对着已经挂掉的 ES 反复打请求。</p>
     *
     * @return 存在性快照；{@code ids == null} 表示分类索引不可用（开关未开或查询失败）
     */
    private CategoryEsCache loadCategoryEsIds(Set<Long> dbCategoryIds, boolean esAvailable) {
        if (!esAvailable || !elasticsearchConfig.isCategoryEnabled()
                || System.currentTimeMillis() < esCooldownUntil) {
            CategoryEsCache last = categoryEsCache;
            return last != null ? last : new CategoryEsCache(System.currentTimeMillis(), null);
        }
        CategoryEsCache cached = categoryEsCache;
        if (cached == null) {
            // 冷启动：首次必须同步取一次 —— 分类清单是判定基准，取不到就算不出分类同步状态
            synchronized (categoryEsLock) {
                if (categoryEsCache == null) {
                    categoryEsVersion.incrementAndGet();
                    categoryEsCache = new CategoryEsCache(System.currentTimeMillis(),
                            queryCategoryEsIdsSafely(dbCategoryIds));
                }
                return categoryEsCache;
            }
        }
        if (System.currentTimeMillis() - cached.cachedAt >= CATEGORY_ES_TTL_MILLIS) {
            // 复制一份入参：后台任务可能在 categoryBrief 被回收后才执行
            Set<Long> snapshotIds = new HashSet<>(dbCategoryIds);
            long expectedVersion = categoryEsVersion.get();
            refreshAsync(categoryEsGuard, "分类索引存在性", () -> {
                Set<Long> fresh = queryCategoryEsIdsSafely(snapshotIds);
                synchronized (categoryEsLock) {
                    if (categoryEsVersion.get() != expectedVersion) {
                        log.info("[es-sync-stats] 分类索引存在性后台重算结果已过期 version={}->{}，丢弃本次结果",
                                expectedVersion, categoryEsVersion.get());
                        return;
                    }
                    categoryEsCache = new CategoryEsCache(System.currentTimeMillis(), fresh);
                }
            });
        }
        return cached;
    }

    /** 查询分类索引存在性；失败返回 {@code null}（= 不可用），由调用方如实展示而不是降级用数据库数据冒充。 */
    private Set<Long> queryCategoryEsIdsSafely(Set<Long> dbCategoryIds) {
        try {
            return categoryEsService.findExistingIds(dbCategoryIds);
        } catch (Exception e) {
            markEsFailure("categoryIds");
            log.warn("[es-sync-stats] 批量查询分类索引存在性失败，分类自身同步状态本次按未知处理", e);
            return null;
        }
    }

    private SlowDims loadSlowDims() {
        SlowDims cached = slowDimsCache;
        if (cached == null) {
            // 冷启动：首次必须同步算一次（没有分母就出不了任何数字），仅此一次
            synchronized (slowDimsLock) {
                if (slowDimsCache == null) {
                    slowDimsVersion.incrementAndGet();
                    return querySlowDims();
                }
                return slowDimsCache;
            }
        }
        if (System.currentTimeMillis() - cached.cachedAt >= USER_METRICS_TTL_MILLIS) {
            long expectedVersion = slowDimsVersion.get();
            refreshAsync(slowDimsGuard, "商品表侧分母", () -> {
                if (slowDimsVersion.get() != expectedVersion) {
                    log.info("[es-sync-stats] 商品表侧分母后台重算结果已过期 version={}->{}，丢弃本次结果",
                            expectedVersion, slowDimsVersion.get());
                    return;
                }
                querySlowDims();
            });
        }
        return cached;
    }

    /** 真正执行三条覆盖索引扫描并写入慢层缓存（数秒级；调用方须在后台线程或冷启动场景使用）。 */
    private SlowDims querySlowDims() {
        long start = System.currentTimeMillis();
        Map<Integer, Long> totalByType = new HashMap<>();
        for (Map<String, Object> row : safeMapList(statsMapper.selectProductCountBySourceType())) {
            totalByType.put(toTypeKey(row.get("typeKey")), toLong(row.get("cnt")));
        }
        Map<Long, Long> totalByCategory = new HashMap<>();
        for (Map<String, Object> row : safeMapList(statsMapper.selectProductCountByCategory())) {
            Long categoryId = toLongOrNull(row.get("categoryId"));
            if (categoryId != null) {
                totalByCategory.put(categoryId, toLong(row.get("cnt")));
            }
        }
        long uncategorizedProducts = statsMapper.countUncategorizedProducts();
        SlowDims dims = new SlowDims(System.currentTimeMillis(), totalByType, totalByCategory,
                uncategorizedProducts);
        slowDimsCache = dims;
        log.info("[es-sync-stats] 商品表侧分母重算完成 cost={}ms 类型数={} 分类数={} 未归类={}",
                System.currentTimeMillis() - start, totalByType.size(), totalByCategory.size(),
                uncategorizedProducts);
        return dims;
    }

    /**
     * 读取全量维度指标（带 60 秒缓存，过期后先返回旧值 + 后台异步重算）。
     *
     * <p>这些指标只取决于「当前数据状态」，与翻页、筛选无关，因此可安全缓存。
     * 分段统计里有数秒级的分组查询，缓存后翻页/筛选可达到毫秒级。</p>
     */
    private StatsCache loadStats(TimeRange range) {
        String rangeKey = rangeKey(range);
        boolean esAvailable = esUsable();
        StatsCache cached = statsCache;
        // 冷启动且已有重算在跑：不持锁地等它发布结果（持锁会把它挡在锁外），但重算任务自己不等。
        if (cached == null && snapshotComputing && !isRecomputeThread()) {
            long waitStart = System.currentTimeMillis();
            long deadline = waitStart + COLD_REBUILD_WAIT_MILLIS;
            while (statsCache == null && snapshotComputing && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(COLD_REBUILD_POLL_MILLIS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            cached = statsCache;
            log.info("[es-sync-stats] 冷启动等待重算发布维度指标 {}ms（{}）",
                    System.currentTimeMillis() - waitStart, cached == null ? "仍为空，自己兜底" : "已复用");
        }
        if (cached == null) {
            // 冷启动：加锁 + 双重检查。注意这里还要校验 rangeKey / esAvailable ——
            // 若两个不同时间段的请求并发冷启动，后来的那个不能直接复用前者的结果。
            synchronized (statsLock) {
                StatsCache current = statsCache;
                if (current == null
                        || !current.rangeKey.equals(rangeKey)
                        || current.esAvailable != esAvailable) {
                    // 同步写入：版本号 +1，让「提交于本次之前」的后台重算结果作废（见字段注释）
                    statsVersion.incrementAndGet();
                    statsCache = buildStats(range, rangeKey, esAvailable);
                }
                return statsCache;
            }
        }
        boolean fresh = System.currentTimeMillis() - cached.cachedAt < USER_METRICS_TTL_MILLIS
                && cached.rangeKey.equals(rangeKey)
                && cached.esAvailable == esAvailable;
        if (!fresh) {
            // 过期 / 时间段变化 / ES 可用性变化：立刻返回旧值，后台异步刷新
            //
            // 注意：后台刷新必须把新结果写回 statsCache。buildStats 只返回新对象、不写字段，
            // 而 refreshAsync 收的是 Runnable（返回值会被丢弃），早期版本直接
            // refreshAsync(..., () -> buildStats(...), ...) —— 重算真的跑了、日志也打了，
            // 但结果被丢掉，statsCache 从冷启动那次起再没更新过（客户反馈「全量统计没变化」的根因）。
            // 提交前的版本号：后台这次重算的数据属于「此刻」，若期间发生了同步写入
            // （冷启动 / 「生成快照」强制刷新），写回时会被判定为过期并丢弃，
            // 否则用户刚点「刷新」看到的新数字会被几秒前启动的后台结果覆盖回旧值。
            long expectedVersion = statsVersion.get();
            refreshAsync(statsGuard, "全量维度指标", () -> {
                StatsCache rebuilt = buildStats(range, rangeKey, esAvailable);
                synchronized (statsLock) {
                    if (statsVersion.get() != expectedVersion) {
                        log.info("[es-sync-stats] 维度指标后台重算结果已过期（期间发生同步刷新）version={}->{}，丢弃本次结果",
                                expectedVersion, statsVersion.get());
                        return;
                    }
                    statsCache = rebuilt;
                }
            });
        }
        return cached;
    }

    /** 底层全量维度指标重算（数秒级，调用方须在后台线程或能接受阻塞的场景使用）。 */
    private StatsCache buildStats(TimeRange range, String rangeKey, boolean esAvailable) {
        long start = System.currentTimeMillis();
        // 分段计时（仅用于定位这一步到底慢在哪，不参与任何统计逻辑）
        long mark = start;

        Map<Long, Long> totalByUser = loadTotalByUser();
        long costTotalByUser = System.currentTimeMillis() - mark;
        mark = System.currentTimeMillis();

        // ---- DB 侧分母：走慢层缓存，不再随每次重算重扫（这是刷新降到秒级的关键） ----
        long markSlow = System.currentTimeMillis();
        SlowDims slow = loadSlowDims();
        // 这次调用本身可能同步跑 3 条 767 万行扫描（冷启动 / 缓存刚失效），必须计时：
        // 早期版本把 byType/byCategory/uncategorized 写死成 0，导致分段日志加起来比总耗时少二十几秒，
        // 排查时误以为是「账外耗时」
        long costSlowDims = System.currentTimeMillis() - markSlow;
        Map<Integer, Long> totalByType = slow.totalByType;
        Map<Long, Long> totalByCategory = slow.totalByCategory;
        long uncategorizedProducts = slow.uncategorizedProducts;
        // 这三项已由 querySlowDims 自己计时并打印，这里保留变量只为不改动下面的分段日志输出
        long costByType = 0L;
        long costByCategory = 0L;
        long costUncategorized = 0L;
        mark = System.currentTimeMillis();

        Map<Long, CategoryBrief> categoryBrief = new HashMap<>();
        for (Map<String, Object> row : safeMapList(statsMapper.selectAllCategoryBrief())) {
            Long id = toLongOrNull(row.get("id"));
            if (id == null) {
                continue;
            }
            CategoryBrief brief = new CategoryBrief();
            brief.id = id;
            brief.userId = toLongOrNull(row.get("userId"));
            brief.parentId = toLongOrNull(row.get("parentId"));
            brief.parentIds = resolveCategoryParentIds(row);
            brief.level = row.get("level") instanceof Number
                    ? ((Number) row.get("level")).intValue() : 1;
            brief.name = row.get("categoryName") == null ? null : String.valueOf(row.get("categoryName"));
            categoryBrief.put(id, brief);
        }

        Map<Long, int[]> categoryCountByUser = new HashMap<>();
        for (Map<String, Object> row : safeMapList(statsMapper.selectCategoryCountByUser())) {
            Long userId = toLongOrNull(row.get("userId"));
            if (userId == null) {
                continue;
            }
            int level = row.get("level") instanceof Number ? ((Number) row.get("level")).intValue() : 1;
            int[] counts = categoryCountByUser.computeIfAbsent(userId, k -> new int[2]);
            counts[level == 2 ? 1 : 0] += (int) toLong(row.get("cnt"));
        }
        long costCategoryMeta = System.currentTimeMillis() - mark;
        mark = System.currentTimeMillis();

        // ---- ES 侧分子 ----
        Map<Long, Long> syncedByUser = esAvailable ? aggSyncedByUser() : new HashMap<>();
        Map<Integer, Long> syncedByType = new HashMap<>();
        Map<Long, Long> syncedByCategory = new HashMap<>();
        boolean categoryEstimated = false;
        if (esAvailable) {
            for (Map.Entry<Long, Long> e : aggTerms("sourceType", ES_TERMS_SIZE).buckets.entrySet()) {
                syncedByType.put(e.getKey().intValue(), e.getValue());
            }
            TermsResult categoryTerms = aggTerms("categoryId", ES_CATEGORY_TERMS_SIZE);
            syncedByCategory = categoryTerms.buckets;
            categoryEstimated = categoryTerms.truncated;
        }
        long costEsAgg = System.currentTimeMillis() - mark;
        mark = System.currentTimeMillis();

        // ---- 同步失败（商品 + 大/小分类 + 用户 + 类型） ----
        Map<Long, Long> failedByUser = new HashMap<>();
        Map<Integer, Long> failedByType = new HashMap<>();
        Map<Long, Long> failedCountByCategory = new HashMap<>();
        Set<Long> failedIdSet = new HashSet<>();
        Set<Long> failedCategoryIds = new LinkedHashSet<>();
        long failedProducts = 0L;
        boolean failedTruncated = false;
        if (esAvailable) {
            List<Long> failedIds = safeList(
                    statsMapper.selectFailedProductIds(FAILED_ID_LIMIT, range.start, range.end));
            // 取数 SQL 自带 LIMIT：返回条数触到上限即说明真实失败商品更多，
            // 此时页面上的失败数会偏低，必须把「已达统计上限」暴露出来而不是静默少算
            failedTruncated = failedIds.size() >= FAILED_ID_LIMIT;
            if (!failedIds.isEmpty()) {
                Set<Long> inEs = findExistingInEs(failedIds);
                List<Long> stillFailed = failedIds.stream()
                        .filter(id -> !inEs.contains(id))
                        .collect(Collectors.toList());
                failedIdSet.addAll(stillFailed);
                if (!stillFailed.isEmpty()) {
                    // 一次主键 IN 同时拿到 userId / categoryId / sourceType，避免重复查询大表
                    List<Map<String, Object>> owners = safeMapList(
                            statsMapper.selectProductOwnerPairs(stillFailed));
                    // 以 DB 中仍存在的行为准（失败的 id 可能已被物理/逻辑删除）
                    failedProducts = owners.size();
                    for (Map<String, Object> row : owners) {
                        Long userId = toLongOrNull(row.get("userId"));
                        if (userId != null) {
                            failedByUser.merge(userId, 1L, Long::sum);
                        }
                        failedByType.merge(toTypeKey(row.get("sourceType")), 1L, Long::sum);
                        Long categoryId = toLongOrNull(row.get("categoryId"));
                        if (categoryId != null && categoryId > 0) {
                            failedCountByCategory.merge(categoryId, 1L, Long::sum);
                            failedCategoryIds.add(categoryId);
                        }
                    }
                }
            }
        }

        long costFailed = System.currentTimeMillis() - mark;
        mark = System.currentTimeMillis();

        // ---- 分类索引自身（大/小分类是否已写入 product_category 索引） ----
        // 与商品「已同步」同源思路：ES 是判定「在不在索引里」的唯一来源。
        // 取数走独立的长 TTL 缓存：这是一次千级 id 的 _mget，单次就能吃掉重算总耗时的三分之二。
        CategoryEsCache categoryEs = loadCategoryEsIds(categoryBrief.keySet(), esAvailable);
        Set<Long> esCategoryIds = categoryEs.ids;
        boolean categoryEsAvailable = esCategoryIds != null;
        long costCategoryEs = System.currentTimeMillis() - mark;

        StatsCache cache = new StatsCache(System.currentTimeMillis(), rangeKey, esAvailable,
                totalByUser, syncedByUser, failedByUser, failedByType, totalByType, syncedByType,
                totalByCategory, syncedByCategory, categoryEstimated, failedCountByCategory,
                uncategorizedProducts, categoryBrief, categoryCountByUser,
                failedProducts, failedIdSet, failedCategoryIds, failedTruncated,
                esCategoryIds, categoryEsAvailable);
        log.info("[es-sync-stats] 维度指标重算分段耗时 totalByUser={}ms slowDims={}ms（含 byType/byCategory/未归类={}/{}/{}ms）"
                        + " categoryMeta={}ms esAgg={}ms failed={}ms categoryEs={}ms esAvailable={}",
                costTotalByUser, costSlowDims, costByType, costByCategory, costUncategorized,
                costCategoryMeta, costEsAgg, costFailed, costCategoryEs, esAvailable);
        log.info("[es-sync-stats] 维度指标重算完成 cost={}ms esAvailable={} 用户数={} 类型数={} 分类数={} 失败商品={} 失败是否触顶={}",
                System.currentTimeMillis() - start, esAvailable, totalByUser.size(), totalByType.size(),
                totalByCategory.size(), failedProducts, failedTruncated);
        return cache;
    }

    /**
     * 读取全量快照：命中直接返回；过期返回旧快照 + 后台异步重算；
     * 冷启动 / 时间段变化则提交重算并返回 {@code null}（由 overview 转成 computing）。
     */
    private Snapshot loadFullSnapshot(TimeRange range) {
        Snapshot snap = fullSnapshot;
        long now = System.currentTimeMillis();
        String rangeKey = rangeKey(range);
        boolean usable = snap != null && snap.rangeKey.equals(rangeKey);

        if (usable && now - snap.snapshotAt < USER_METRICS_TTL_MILLIS) {
            return snap;
        }
        if (usable) {
            // 过期但仍可用：先返回旧快照，后台异步重算（页面不会被数秒的分组统计阻塞）
            //
            // 同 loadStats：必须把重算结果写回 fullSnapshot，否则快照永远停在冷启动那一次
            long expectedVersion = snapshotVersion.get();
            refreshAsync(snapshotGuard, "全量快照", () -> {
                // 后台线程有整段时间，先把底层指标刷新到本周期再组装快照（见方法注释）
                refreshUnderlyingBeforeSnapshot(range, rangeKey);
                Snapshot rebuilt = buildSnapshot(range);
                synchronized (snapshotLock) {
                    if (snapshotVersion.get() != expectedVersion) {
                        log.info("[es-sync-stats] 全量快照后台重算结果已过期（期间发生「刷新」）version={}->{}，丢弃本次结果",
                                expectedVersion, snapshotVersion.get());
                        return;
                    }
                    fullSnapshot = rebuilt;
                }
            });
            return snap;
        }
        // 冷启动 / 时间段刚变化：只提交重算并如实返回 null（由 overview 转成 computing），
        // 既不阻塞请求，也不拿其它时间段的快照冒充当前口径
        submitFullRecompute(range);
        return null;
    }

    /**
     * 提交一次全量重算（幂等）：已有任务在飞时只返回它承诺的 targetSeq，不重复提交。
     *
     * @return 回执 {@code {accepted, pendingTargetSeq, snapshotSeq, computing, snapshotAt}}
     */
    private Map<String, Object> submitFullRecompute(TimeRange range) {
        long targetSeq;
        boolean guardOwned;
        // 「检查 → 占位」必须在同一把锁内完成：否则两个并发请求会同时看到「没有任务在飞」，
        // 各自提交一次重算（等于把一次全表级别的重扫变成两次，正是单飞要防的事）
        synchronized (snapshotLock) {
            long inFlight = pendingTargetSeq;
            if (snapshotComputing && inFlight > 0) {
                // 已经有人在算：共用它的序号 —— 既不叠加第二次全表级别的重算，也不让前端拿不到序号
                return buildRecomputeReceipt(inFlight);
            }
            // 与 {@link #cacheRefreshExecutor} 上「快照过期」那条后台重算共用单飞标记：
            // 抢到即可顺手挡住并发请求再提交第二次；抢不到也照常提交本次
            // （那个旧任务的版本号已被下面递增作废，跑完会自行丢弃结果），只是不给它改标记的权限。
            guardOwned = snapshotGuard.refreshing.compareAndSet(false, true);
            if (guardOwned) {
                snapshotGuard.startedAt.set(System.currentTimeMillis());
            }

            // 版本号在「提交时」同步递增：立刻作废旧池里在飞的后台重算结果
            // （它们写回缓存前会比对这些版本号，不一致就丢弃）。
            // 注意本次重算任务内不再比对版本号 —— 它用 pendingTargetSeq 判断自己是否被取代，理由见该方法注释。
            statsVersion.incrementAndGet();
            totalByUserVersion.incrementAndGet();
            incrementalVersion.incrementAndGet();
            snapshotVersion.incrementAndGet();

            targetSeq = snapshotSeq.get() + 1;
            pendingTargetSeq = targetSeq;
            snapshotComputing = true;
        }
        try {
            snapshotRefreshExecutor.submit(() -> runFullRecompute(range, targetSeq, guardOwned));
        } catch (Exception e) {
            log.warn("[es-sync-stats] 提交全量重算任务失败", e);
            resetRecomputeState(targetSeq);
            if (guardOwned) {
                snapshotGuard.startedAt.set(0L);
                snapshotGuard.refreshing.set(false);
            }
        }
        return buildRecomputeReceipt(targetSeq);
    }

    /**
     * 后台执行一次完整重算（只允许由 {@link #snapshotRefreshExecutor} 调用）：只调纯计算函数
     * （load* 包装器会「返回旧值 + 再提交后台任务」，套娃提交的结果会被版本号判过期而丢弃）。
     */
    private void runFullRecompute(TimeRange range, long targetSeq, boolean guardOwned) {
        long start = System.currentTimeMillis();
        // 自等保护：任务内调用的 loadStats / loadTotalByUser 不得等待「重算发布结果」（那就是等自己）
        recomputeThread.set(Boolean.TRUE);
        try {
            String rangeKey = rangeKey(range);

            // ---- 1. 快层无条件重算（ES 三个聚合 + 失败集合），慢层交给各自的 60s SWR ----
            StatsCache rebuilt = buildStats(range, rangeKey, esUsable());
            if (recomputeSuperseded(targetSeq)) {
                log.info("[es-sync-stats] 重算结果已被更新的重算取代 targetSeq={} pending={}，丢弃本次结果",
                        targetSeq, pendingTargetSeq);
                return;
            }
            synchronized (statsLock) {
                statsCache = rebuilt;
            }
            // 增量块不在这里算：它有独立的 30 秒缓存，由 buildIncrementalBlock -> loadIncremental 自行 SWR。
            // 原先这里同步跑一次全表分组，把「已解耦」的增量块又绑回了快照关键路径 ——
            // 单是这一条 SQL 超时（30 秒）就足以让整个重算失败，快照一次都建不出来。

            // ---- 2. 再组装快照 ----
            Snapshot fresh = buildSnapshot(range);
            synchronized (snapshotLock) {
                if (recomputeSuperseded(targetSeq)) {
                    log.info("[es-sync-stats] 重算结果已被更新的重算取代 targetSeq={} pending={}，丢弃本次结果",
                            targetSeq, pendingTargetSeq);
                    return;
                }
                fullSnapshot = fresh;
            }
            // 只有真正写回成功才推进完成序号，前端据此判定这次刷新达成
            snapshotSeq.incrementAndGet();
            log.info("[es-sync-stats] 后台全量重算完成 cost={}ms targetSeq={} snapshotSeq={}",
                    System.currentTimeMillis() - start, targetSeq, snapshotSeq.get());
        } catch (Exception e) {
            log.warn("[es-sync-stats] 后台全量重算失败 targetSeq={}", targetSeq, e);
        } finally {
            recomputeThread.remove();
            resetRecomputeState(targetSeq);
            if (guardOwned) {
                snapshotGuard.startedAt.set(0L);
                snapshotGuard.refreshing.set(false);
            }
        }
    }

    /**
     * 本次重算是否已被更新的重算取代。判据用 {@link #pendingTargetSeq} 而非版本号：
     * 版本号会被任何同步写入递增，按它判会让本次重算白跑（现象是「点了刷新，数字永远不更新」）。
     */
    private boolean recomputeSuperseded(long targetSeq) {
        return pendingTargetSeq != targetSeq;
    }

    /**
     * 任务收尾：清「正在重算」状态（带 targetSeq 比对，不抹掉更新的那次）；
     * 失败时也走这里，否则前端会拿到永远达不成的序号而空转到超时。
     */
    private void resetRecomputeState(long targetSeq) {
        synchronized (snapshotLock) {
            if (pendingTargetSeq == targetSeq) {
                snapshotComputing = false;
                pendingTargetSeq = 0L;
            }
        }
    }

    /** 概览里的重算状态字段；{@code seqAtRead} 为读取快照前取得的完成序号（避免「序号已达但快照仍旧」）。 */
    private void putRecomputeStatus(Map<String, Object> out, long seqAtRead) {
        out.put("computing", snapshotComputing);
        out.put("snapshotSeq", seqAtRead);
        out.put("pendingTargetSeq", pendingTargetSeq);
    }

    private Map<String, Object> buildRecomputeReceipt(long targetSeq) {
        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("accepted", targetSeq > 0);
        receipt.put("pendingTargetSeq", targetSeq);
        receipt.put("snapshotSeq", snapshotSeq.get());
        receipt.put("computing", snapshotComputing);
        Snapshot current = fullSnapshot;
        receipt.put("snapshotAt", current == null ? null : current.payload.get("snapshotAt"));
        return receipt;
    }

    /** 冷启动响应：只有状态、没有任何数字（此刻没有可信快照，返回 0 会被误读成「真的是 0」）。 */
    private Map<String, Object> buildComputingPayload(boolean wantIncremental, long seqAtRead) {
        Map<String, Object> out = new LinkedHashMap<>();
        // esAvailable 必须带上：前端 esOk = esAvailable !== false，缺字段会让 ES 指标从 `-` 翻成 0
        out.put("esAvailable", esUsable());
        out.put("mode", wantIncremental ? "all" : "full");
        // 冷启动也要带上：前端据此决定是否渲染「增量同步」区块，缺字段会让该区块闪现后又消失
        out.put("incrementalEnabled", incrementalEnabled);
        out.put("snapshotAt", null);
        // 用真实状态而不是写死 true：万一任务没提交成功，页面不该永远停在加载中
        out.put("computing", snapshotComputing);
        out.put("snapshotSeq", seqAtRead);
        out.put("pendingTargetSeq", pendingTargetSeq);
        return out;
    }

    /** 全量快照组装（DB 分母 + ES 分子 + 增量 + 一致性校验），可能耗时数秒。 */
    private Snapshot buildSnapshot(TimeRange range) {
        long start = System.currentTimeMillis();
        String rangeKey = rangeKey(range);
        StatsCache stats = loadStats(range);
        boolean esAvailable = stats.esAvailable;

        // ---- 总量（客户反馈第 1、2 条） ----
        long total = loadTotalProducts();
        long failedProducts = stats.failedProducts;
        long esDocCount = esAvailable ? countEs(QueryBuilders.termQuery("deleted", 0)) : 0L;
        // [诊断] 与 buildWatermark 的 matchAll 计数对照：两值不等则两个 countEs 口径不同，不可合并
        log.info("[es-sync-stats] [诊断] countEs(deleted=0)={}", esDocCount);

        // 已同步：用「逐分类成员关系」口径，与分类列表保持一致。
        // 直接拿 ES 文档总数（countEs）当分子会在 ES 存在残留 / 脏文档（已不在 DB、但 deleted=0）时，
        // 把「已同步」高估、进而把「未同步」无解释地钳成 0 —— 这正是「卡片未同步=0，
        // 但商品列表里却有很多未同步商品」的根因（列表是按「商品 ID 是否真的在 ES」逐条判断的）。
        // 逐分类把 ES 命中数钳到该分类 DB 商品数之下，多出来的视为脏文档剔除；未归类商品同理。
        // 分类聚合被截断（categoryEstimated）时逐分类口径不可靠，回退到 ES 文档总数口径。
        long synced = 0L;
        if (esAvailable) {
            if (stats.categoryEstimated) {
                synced = esDocCount;
            } else {
                long esCategorized = 0L;
                Set<Long> catIds = new LinkedHashSet<>();
                catIds.addAll(stats.totalByCategory.keySet());
                catIds.addAll(stats.syncedByCategory.keySet());
                for (Long catId : catIds) {
                    long dbC = stats.totalByCategory.getOrDefault(catId, 0L);
                    long esC = stats.syncedByCategory.getOrDefault(catId, 0L);
                    synced += Math.min(esC, dbC);
                    esCategorized += esC;
                }
                long esUncategorized = Math.max(0L, esDocCount - esCategorized);
                synced += Math.min(esUncategorized, stats.uncategorizedProducts);
            }
        }
        long syncedInScope = Math.min(synced, total);
        long pending = Math.max(0L, total - syncedInScope - failedProducts);
        long esExtraDocuments = Math.max(0L, esDocCount - synced);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("esAvailable", esAvailable);
        payload.put("mode", "all");
        payload.put("incrementalEnabled", incrementalEnabled);
        payload.put("snapshotAt", LocalDateTime.now().format(DATE_TIME));
        // 商品表侧分母（一共 / 类型 / 分类 / 未归类）走独立 60 秒缓存，可能与快照不同刻：
        // 用「距今多少秒」如实告知页面，避免把「分母略旧」误读成统计出错
        long denominatorAt = Math.min(totalByUserCachedAt,
                slowDimsCache == null ? 0L : slowDimsCache.cachedAt);
        payload.put("denominatorAgeSeconds", denominatorAt <= 0 ? null
                : (System.currentTimeMillis() - denominatorAt) / 1000);
        payload.put("total", total);
        payload.put("synced", synced);
        payload.put("syncedInScope", syncedInScope);
        payload.put("esExtraDocuments", esExtraDocuments);
        payload.put("pending", pending);
        payload.put("successRate", (synced + failedProducts) > 0
                ? round1(synced * 100.0 / (synced + failedProducts)) : 0.0);

        // ---- 商品类型维度（客户反馈第 5 条：每类都要有 总数 / 已同步 / 未同步） ----
        Map<String, Object> typeStats = buildTypeStats(stats, synced);
        payload.put("typeStats", typeStats);

        // ---- 分类维度（客户反馈第 4、5 条） ----
        Map<String, Object> categoryStats = buildCategoryStats(stats, synced);
        payload.put("categoryStats", categoryStats);
        // 分类「自身」同步状态（分类是否已写入 product_category 索引），与上面「分类下商品」无关
        payload.put("categorySelfSync", buildCategorySelfStats(stats));

        // ---- 同步失败拆分（商品 + 大分类 + 小分类） ----
        Map<String, Object> failed = new LinkedHashMap<>();
        failed.put("products", failedProducts);
        failed.put("level1Categories", categoryStats.get("failedLevel1Categories"));
        failed.put("level2Categories", categoryStats.get("failedLevel2Categories"));
        // 取数 SQL 有 FAILED_ID_LIMIT 上限：触顶说明真实失败商品更多，前端显示「≥」而不是静默少算
        failed.put("truncated", stats.failedTruncated);
        failed.put("limit", FAILED_ID_LIMIT);
        payload.put("failed", failed);

        // ---- 增量口径（Canal，独立 30 秒缓存；开关关闭时整块不产出，也不查 product_sync_record） ----
        Map<String, Object> incremental = incrementalEnabled ? buildIncrementalBlock(range) : null;
        if (incremental != null) {
            payload.put("incremental", incremental);
        }

        // ---- 水位 ----
        payload.put("watermark", buildWatermark());

        // ---- 一致性校验（客户反馈第 10 条：客户自行测试，仅接口返回，页面不展示） ----
        payload.put("consistency", wrapChecks(buildConsistencyChecks(
                total, synced, syncedInScope, pending, failedProducts,
                typeStats, categoryStats, incremental)));

        payload.put("costMillis", System.currentTimeMillis() - start);
        log.info("[es-sync-stats] 全量快照生成 cost={}ms esAvailable={} 一共={} 已同步={} 未同步={} 失败商品={} 失败大分类={} 失败小分类={}",
                System.currentTimeMillis() - start, esAvailable, total, synced, pending,
                failedProducts, failed.get("level1Categories"), failed.get("level2Categories"));

        return new Snapshot(System.currentTimeMillis(), rangeKey, payload);
    }

    /**
     * 商品类型维度：分母来自 DB {@code GROUP BY source_type}（含 NULL→未标记），
     * 分子来自 ES terms 聚合；未同步 = 总数 − 已同步 − 失败。
     *
     * <p>ES 历史文档没有 {@code sourceType} 字段（写入时字段还未加），这部分无法按类型归属，
     * 单独作为「未标记」的已同步数呈现，即 {@code unmarkedSynced}，并在一致性校验里明示差异。</p>
     */
    private Map<String, Object> buildTypeStats(StatsCache stats, long synced) {
        long typedSyncedSum = sumValues(stats.syncedByType.values());
        long unmarkedSynced = Math.max(0L, synced - typedSyncedSum);

        Set<Integer> keys = new LinkedHashSet<>(TYPE_NAMES.keySet());
        keys.addAll(stats.totalByType.keySet());
        keys.addAll(stats.syncedByType.keySet());

        List<Map<String, Object>> items = new ArrayList<>();
        long markedTotal = 0L;
        long unmarked = 0L;
        for (Integer key : keys) {
            long itemTotal = stats.totalByType.getOrDefault(key, 0L);
            long itemSynced = key == TYPE_UNMARKED
                    ? unmarkedSynced
                    : stats.syncedByType.getOrDefault(key, 0L);
            long itemFailed = stats.failedByType.getOrDefault(key, 0L);
            long itemPending = Math.max(0L, itemTotal - itemSynced - itemFailed);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", key);
            item.put("name", TYPE_NAMES.getOrDefault(key, "类型" + key));
            item.put("total", itemTotal);
            item.put("synced", itemSynced);
            item.put("pending", itemPending);
            item.put("failed", itemFailed);
            items.add(item);
            if (key == TYPE_UNMARKED) {
                unmarked = itemTotal;
            } else {
                markedTotal += itemTotal;
            }
        }

        Map<String, Object> typeStats = new LinkedHashMap<>();
        typeStats.put("basis", "db+es");
        typeStats.put("items", items);
        typeStats.put("markedTotal", markedTotal);
        typeStats.put("unmarked", unmarked);
        typeStats.put("unmarkedSynced", unmarkedSynced);
        // 有未标记商品（历史未回填 source_type）时，前端展示口径提示，避免「数字加不平」的困惑
        typeStats.put("partial", unmarked > 0 || unmarkedSynced > 0);
        return typeStats;
    }

    /**
     * 分类维度：全部由 {@code sys_product.category_id → product_category} 关联反推
     * （客户反馈第 4 条确认：「不能通过商品关联到分类信息吗？」—— 可以，且不需要新建分类同步表）。
     *
     * <p>大分类的数字包含其下小分类的商品（页面上会标注「含小分类」），因此
     * 大分类 + 未归类 + 失效分类 = 一共，可与总对平。</p>
     */
    private Map<String, Object> buildCategoryStats(StatsCache stats, long synced) {
        Map<Long, CategoryBrief> briefs = stats.categoryBrief;

        long level2Total = 0L;
        long level2Synced = 0L;
        long level1SelfTotal = 0L;
        long level1SelfSynced = 0L;
        long orphanTotal = 0L;
        long level2WithParentTotal = 0L;
        long level2WithParentSynced = 0L;

        for (Map.Entry<Long, Long> entry : stats.totalByCategory.entrySet()) {
            Long categoryId = entry.getKey();
            long cnt = entry.getValue() == null ? 0L : entry.getValue();
            long sc = stats.syncedByCategory.getOrDefault(categoryId, 0L);
            CategoryBrief brief = briefs.get(categoryId);
            if (brief == null) {
                // 商品引用了已不存在的分类：计入「失效分类」，避免分类卡片之和与总对不平
                orphanTotal += cnt;
                continue;
            }
            if (brief.level == 2) {
                level2Total += cnt;
                level2Synced += sc;
                if (brief.parentId != null && briefs.containsKey(brief.parentId)) {
                    level2WithParentTotal += cnt;
                    level2WithParentSynced += sc;
                }
            } else {
                level1SelfTotal += cnt;
                level1SelfSynced += sc;
            }
        }

        long categorized = sumValues(stats.totalByCategory.values());
        long categorizedSynced = sumValues(stats.syncedByCategory.values());
        long uncategorized = stats.uncategorizedProducts;
        long level1Total = level1SelfTotal + level2WithParentTotal;
        long level1Synced = level1SelfSynced + level2WithParentSynced;
        // 失效分类 = 商品引用了已删除分类（orphan）+ 小分类的父分类不存在的那部分。
        // 注意 level1Total 已含「父分类存在的小分类」，所以这里只能再减 level1Total，
        // 不能再减一次 level2Total（否则恒为 0，卡片不显示且对平校验误报）。
        long unknownTotal = Math.max(0L, categorized - level1Total);
        long unknownSynced = Math.max(0L, categorizedSynced - level1Synced);

        // 失败分类：某分类下存在同步失败商品即计入（大分类含其下小分类）
        Set<Long> failedLevel1 = new LinkedHashSet<>();
        Set<Long> failedLevel2 = new LinkedHashSet<>();
        for (Long categoryId : stats.failedCategoryIds) {
            CategoryBrief brief = briefs.get(categoryId);
            if (brief == null) {
                continue;
            }
            if (brief.level == 2) {
                failedLevel2.add(categoryId);
                if (brief.parentId != null && brief.parentId > 0) {
                    failedLevel1.add(brief.parentId);
                }
            } else {
                failedLevel1.add(categoryId);
            }
        }

        Map<String, Object> level1 = new LinkedHashMap<>();
        level1.put("total", level1Total);
        level1.put("synced", level1Synced);
        level1.put("pending", Math.max(0L, level1Total - level1Synced));
        level1.put("failedCategories", failedLevel1.size());

        Map<String, Object> level2 = new LinkedHashMap<>();
        level2.put("total", level2Total);
        level2.put("synced", level2Synced);
        level2.put("pending", Math.max(0L, level2Total - level2Synced));
        level2.put("failedCategories", failedLevel2.size());

        Map<String, Object> categoryStats = new LinkedHashMap<>();
        categoryStats.put("level1Count", statsMapper.countLevel1Categories());
        categoryStats.put("level2Count", statsMapper.countLevel2Categories());
        categoryStats.put("categorizedProducts", categorized);
        categoryStats.put("categorizedSynced", categorizedSynced);
        categoryStats.put("uncategorizedProducts", uncategorized);
        // 未归类商品的已同步数 = 已同步总数 − 分类聚合覆盖到的部分（ES 中无 categoryId 的文档）
        categoryStats.put("uncategorizedSynced", Math.max(0L, synced - categorizedSynced));
        categoryStats.put("level1", level1);
        categoryStats.put("level2", level2);
        categoryStats.put("unknownProducts", unknownTotal);
        categoryStats.put("unknownSyncedProducts", unknownSynced);
        categoryStats.put("failedLevel1Categories", failedLevel1.size());
        categoryStats.put("failedLevel2Categories", failedLevel2.size());
        categoryStats.put("estimated", stats.categoryEstimated);
        // 分类聚合覆盖到的已同步文档之和，用于一致性校验「≤ 已同步总数」
        categoryStats.put("syncedByCategorySum", categorizedSynced);
        // ES 中未回填 categoryId 的已同步文档数（分类聚合覆盖不到的缺口），供一致性校验说明差异
        categoryStats.put("unmarkedSynced", Math.max(0L, synced - categorizedSynced));
        return categoryStats;
    }

    /**
     * 分类<b>自身</b>同步状态：数据库应同步的分类清单 ∩ ES {@code product_category} 索引。
     *
     * <p>与 {@link #buildCategoryStats}（按商品所属分类统计的「分类下商品」同步）是两件事：
     * 这里判定的是「这个分类本身有没有写进分类索引」，与它下面有没有商品、商品同步没同步无关。</p>
     *
     * <p>判定依据：分类同步是 MySQL → ES 单向，ES 索引里有的即为已同步；数据库里的分类清单
     * （缓存的 {@code categoryBrief}）就是「应同步」全集，两者做差集即得已同步 / 未同步。
     * 分类索引未启用 / 查询失败时 {@code available=false}，数字不参与展示（页面显示「不可用」）。</p>
     */
    private Map<String, Object> buildCategorySelfStats(StatsCache stats) {
        boolean available = stats.categoryEsAvailable && stats.esCategoryIds != null;
        Set<Long> esIds = available ? stats.esCategoryIds : new HashSet<>();

        long level1Total = 0L;
        long level1Synced = 0L;
        long level2Total = 0L;
        long level2Synced = 0L;
        for (CategoryBrief brief : stats.categoryBrief.values()) {
            boolean synced = esIds.contains(brief.id);
            if (brief.level == 2) {
                level2Total++;
                if (synced) {
                    level2Synced++;
                }
            } else {
                level1Total++;
                if (synced) {
                    level1Synced++;
                }
            }
        }

        Map<String, Object> level1 = new LinkedHashMap<>();
        level1.put("total", level1Total);
        level1.put("synced", level1Synced);
        level1.put("pending", Math.max(0L, level1Total - level1Synced));

        Map<String, Object> level2 = new LinkedHashMap<>();
        level2.put("total", level2Total);
        level2.put("synced", level2Synced);
        level2.put("pending", Math.max(0L, level2Total - level2Synced));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("available", available);
        out.put("level1", level1);
        out.put("level2", level2);
        return out;
    }

    /**
     * 读取增量口径指标（**独立** {@value #INCREMENTAL_TTL_MILLIS} 毫秒缓存）。
     *
     * <p>与全量快照解耦之前，增量块跟着 60 秒快照走，页面标着「实时」却最多滞后 1 分钟。
     * 现在它有自己的短 TTL，且<b>任何情况下都不在当前线程上同步跑那条全表分组</b>：
     * 冷启动先返回「暂不可用」并触发一次后台异步拉取，过期时同样「先返回旧值 + 后台异步刷新」。
     * 因此无论调用方是 HTTP 请求线程还是快照重算线程，都不会被它阻塞。</p>
     */
    private IncrementalCache loadIncremental(TimeRange range) {
        String rangeKey = rangeKey(range);
        IncrementalCache cached = incrementalCache;
        if (cached == null || !cached.rangeKey.equals(rangeKey)) {
            // 冷启动 / 时间段切换：绝不在当前线程上同步跑这条全表分组 ——
            // 它在千万行级 product_sync_record 上会撞 default-statement-timeout(30s)，
            // 无论调用方是请求线程还是重算线程都会被整整堵死 30 秒。
            // 这里只登记版本变更并触发后台异步拉取，本次先由调用方降级展示「暂不可用」。
            synchronized (incrementalLock) {
                IncrementalCache current = incrementalCache;
                if (current == null || !current.rangeKey.equals(rangeKey)) {
                    // 版本号 +1：让此前在飞的重算结果作废，避免旧时间段的值覆盖新时间段
                    incrementalVersion.incrementAndGet();
                    incrementalCache = null;
                }
                cached = incrementalCache;
            }
            if (cached == null) {
                // 失败时 recomputeIncremental 会写入带退避 TTL 的条目，因此这里不必自建占位条目：
                // 占位条目会让「重算期间 refreshAsync 被跳过」的场景卡满整个退避窗口才重试。
                scheduleIncrementalRefresh(range, rangeKey);
            }
            return cached;
        }
        if (System.currentTimeMillis() - cached.cachedAt >= cached.ttlMillis) {
            // 同 loadStats：必须写回 incrementalCache，否则增量块永远停在冷启动那一次
            scheduleIncrementalRefresh(range, rangeKey);
        }
        return cached;
    }

    /**
     * 后台异步重算一次增量口径。
     *
     * <p>单飞由 {@link #incrementalGuard} 保证；失败（超时）不会抛出去，
     * 由 {@link #recomputeIncremental} 落成带退避 TTL 的「暂不可用」条目，
     * 避免下一个请求立刻又发起一次注定超时的 30 秒全表扫描。</p>
     */
    private void scheduleIncrementalRefresh(TimeRange range, String rangeKey) {
        long expectedVersion = incrementalVersion.get();
        refreshAsync(incrementalGuard, "增量口径", () -> {
            IncrementalCache rebuilt = recomputeIncremental(range, rangeKey);
            synchronized (incrementalLock) {
                if (incrementalVersion.get() != expectedVersion) {
                    log.info("[es-sync-stats] 增量口径后台重算结果已过期（期间发生同步刷新）version={}->{}，丢弃本次结果",
                            expectedVersion, incrementalVersion.get());
                    return;
                }
                incrementalCache = rebuilt;
            }
        });
    }

    /**
     * 执行一次增量口径聚合；失败时返回带退避 TTL 的「暂不可用」条目，本方法不抛异常。
     *
     * <p>专属出口的意义：二维分组在 {@code product_sync_record} 上会随表增长持续变慢，
     * 一旦超时只应降级这一块，绝不能把快照重算或 HTTP 请求线程一起拖死。</p>
     */
    private IncrementalCache recomputeIncremental(TimeRange range, String rangeKey) {
        IncrementalCache fresh = queryIncremental(range, rangeKey);
        return fresh != null ? fresh : IncrementalCache.unavailable(rangeKey);
    }

    /**
     * 增量口径聚合。状态与类型由同一条 (status, sync_type) 二维分组查询得出，总数取各状态 cnt 之和，三者同源同快照，避免多次独立查询之间的竞态导致总数与分项对不上。
     *
     * @return 聚合结果；查询失败（典型是语句超时）返回 {@code null}，由 {@link #recomputeIncremental} 降级处理
     */
    private IncrementalCache queryIncremental(TimeRange range, String rangeKey) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> rows;
        try {
            rows = statsMapper.countSyncRecordsByStatusAndType(range.start, range.end);
        } catch (Exception e) {
            // 这条 SQL 要在 product_sync_record 全表上做二维分组。该表只增不减，
            // 全表分组最终必然撞上 default-statement-timeout(30s) 被数据库中断。
            // 它只服务「增量同步」这一块附属展示，绝不允许它把整个快照重算或请求线程拖死，
            // 因此这里吞掉异常返回 null，由调用方降级为「暂不可用」并做退避。
            log.warn("[es-sync-stats] 增量口径聚合失败（cost={}ms，疑似全表分组撞语句超时），本次降级为「暂不可用」；"
                            + "product_sync_record 已达千万行级，需归档/分区或改口径才能恢复该区块",
                    System.currentTimeMillis() - start, e);
            return null;
        }
        // 单条二维分组查询同时产出状态与类型两个口径，二者与总数同源同快照，
        // 彻底消除多条 SQL 之间的竞态（总数/成功/失败/待同步、新增/更新/删除 全部自洽）
        Map<String, Long> byStatus = new HashMap<>();
        Map<String, Long> byType = new HashMap<>();
        for (Map<String, Object> row : safeMapList(rows)) {
            String status = row.get("status") == null ? "" : String.valueOf(row.get("status"));
            String type = row.get("syncType") == null ? "" : String.valueOf(row.get("syncType"));
            long cnt = toLong(row.get("cnt"));
            byStatus.merge(status, cnt, Long::sum);
            byType.merge(type, cnt, Long::sum);
        }
        // 总数 = 各状态 cnt 之和（= 各类型 cnt 之和），同源同快照
        long recordTotal = byStatus.values().stream().mapToLong(Long::longValue).sum();
        IncrementalCache cache = new IncrementalCache(System.currentTimeMillis(), rangeKey,
                recordTotal, byStatus, byType, LocalDateTime.now().format(DATE_TIME),
                true, INCREMENTAL_TTL_MILLIS);
        log.info("[es-sync-stats] 增量口径重算完成 cost={}ms 记录总数={}",
                System.currentTimeMillis() - start, recordTotal);
        return cache;
    }

    /**
     * 增量口径统计块（Canal → {@code product_sync_record}）。
     *
     * <p>「成功 + 失败 + 待同步 = 记录总数」由代码强制成立：状态列出现未知值时统一并入待同步，
     * 避免因为脏数据让一致性校验出现无法解释的差异。</p>
     */
    private Map<String, Object> buildIncrementalBlock(TimeRange range) {
        IncrementalCache cache = loadIncremental(range);
        if (cache == null || !cache.available) {
            return buildUnavailableIncrementalBlock();
        }
        long recordTotal = cache.recordTotal;
        long success = cache.byStatus.getOrDefault("success", 0L);
        long failed = cache.byStatus.getOrDefault("failed", 0L);
        long pending = cache.byStatus.getOrDefault("pending", 0L);
        long known = success + failed + pending;
        if (recordTotal > known) {
            // 历史脏状态（NULL / 已废弃文案）一律归入待同步，保证三项之和等于总数
            pending += recordTotal - known;
        }

        Map<String, Object> byType = new LinkedHashMap<>();
        byType.put("create", cache.byType.getOrDefault("create", 0L));
        byType.put("update", cache.byType.getOrDefault("update", 0L));
        byType.put("remove", cache.byType.getOrDefault("remove", 0L));
        long typeKnown = byType.values().stream().mapToLong(v -> (Long) v).sum();
        if (recordTotal > typeKnown) {
            byType.put("other", recordTotal - typeKnown);
        }

        Map<String, Object> incremental = new LinkedHashMap<>();
        incremental.put("source", "product_sync_record（Canal 增量）");
        incremental.put("available", true);
        incremental.put("recordTotal", recordTotal);
        incremental.put("success", success);
        incremental.put("failed", failed);
        incremental.put("pending", pending);
        incremental.put("byType", byType);
        incremental.put("lastSyncId", null);
        Map<String, Object> wm = safeWatermark();
        if (wm != null) {
            incremental.put("lastSyncId", wm.get("maxId"));
            incremental.put("lastSyncTime", wm.get("maxSyncTime"));
        }
        // 数据时间 = 这次聚合的执行时刻（不是渲染时刻），前端据此说明新鲜度
        incremental.put("dataTime", cache.dataTime);
        incremental.put("ttlSeconds", INCREMENTAL_TTL_MILLIS / 1000);
        return incremental;
    }

    /**
     * 增量块降级回执。
     *
     * <p>返回「暂不可用」而不是一片 0：0 会被误读成「真的没有增量事件」，
     * 而 {@code available=false} 明确告诉使用者是取数失败、不是数据为 0。
     * 数字全部给 {@code null}，前端据此渲染 {@code -}。</p>
     */
    private Map<String, Object> buildUnavailableIncrementalBlock() {
        Map<String, Object> incremental = new LinkedHashMap<>();
        incremental.put("source", "product_sync_record（Canal 增量）");
        incremental.put("available", false);
        incremental.put("recordTotal", null);
        incremental.put("success", null);
        incremental.put("failed", null);
        incremental.put("pending", null);
        incremental.put("byType", new LinkedHashMap<>());
        incremental.put("lastSyncId", null);
        // watermark 走主键倒序，代价极低，降级时仍能给出「最近一条记录」的新鲜度参考
        Map<String, Object> wm = safeWatermark();
        if (wm != null) {
            incremental.put("lastSyncId", wm.get("maxId"));
            incremental.put("lastSyncTime", wm.get("maxSyncTime"));
        }
        incremental.put("dataTime", null);
        incremental.put("ttlSeconds", INCREMENTAL_TTL_MILLIS / 1000);
        return incremental;
    }

    private List<Map<String, Object>> buildIncrementalChecks(Map<String, Object> incremental) {
        if (Boolean.FALSE.equals(incremental.get("available"))) {
            // 降级时数字全是 null，强行校验会得到「0 = 0 + 0 + 0」的假绿灯，不如不报
            return new ArrayList<>();
        }
        long recordTotal = toLong(incremental.get("recordTotal"));
        long sum = toLong(incremental.get("success")) + toLong(incremental.get("failed"))
                + toLong(incremental.get("pending"));
        List<Map<String, Object>> checks = new ArrayList<>();
        checks.add(check("增量：成功 + 失败 + 待同步 = 记录总数", recordTotal, sum, "required", null));
        return checks;
    }

    /**
     * 全量口径一致性校验（客户反馈第 10 条「统计数据一致性 待真实测试」）。
     *
     * <p>{@code required} 为必须相等项（不等即说明统计口径有 bug）；
     * {@code reference} 为参考项（不等是客观数据原因，页面会给出成因说明）。</p>
     */
    private List<Map<String, Object>> buildConsistencyChecks(long total, long synced, long syncedInScope,
                                                             long pending, long failedProducts,
                                                             Map<String, Object> typeStats,
                                                             Map<String, Object> categoryStats,
                                                             Map<String, Object> incremental) {
        List<Map<String, Object>> checks = new ArrayList<>();

        checks.add(check("已同步 + 未同步 + 同步失败 = 一共",
                total, syncedInScope + pending + failedProducts, "required",
                "已同步按 min(ES 文档数, 一共) 计入，ES 多出的部分单列为「ES 多余文档」"));

        checks.add(checkAtMost("ES 已同步 ≤ 一共",
                total, synced,
                "超出部分是 ES 中存在、但数据库中已不存在的残留文档，已单列为「ES 多余文档」"));

        long typeTotalSum = 0L;
        long typeSyncedSum = 0L;
        Object items = typeStats.get("items");
        if (items instanceof List) {
            for (Object item : (List<?>) items) {
                if (item instanceof Map) {
                    typeTotalSum += toLong(((Map<?, ?>) item).get("total"));
                    typeSyncedSum += toLong(((Map<?, ?>) item).get("synced"));
                }
            }
        }
        checks.add(check("商品类型分项总数之和 = 一共",
                total, typeTotalSum, "required", null));
        checks.add(check("商品类型显示已同步之和 = 已同步",
                synced, typeSyncedSum, "required",
                "「未标记」分项已包含 ES 中未回填 sourceType 的历史文档"));

        long categorized = toLong(categoryStats.get("categorizedProducts"));
        long uncategorized = toLong(categoryStats.get("uncategorizedProducts"));
        checks.add(check("已归类 + 未归类 = 一共",
                total, categorized + uncategorized, "required", null));

        long level1Total = toLong(getFromMapObject(categoryStats.get("level1"), "total"));
        long unknown = toLong(categoryStats.get("unknownProducts"));
        checks.add(check("大分类（含小分类）+ 未归类 + 失效分类 = 一共",
                total, level1Total + uncategorized + unknown, "required",
                "失效分类 = 商品引用了已删除分类，或小分类的父分类不存在"));

        checks.add(checkAtLeast("大分类（含小分类）已同步 ≥ 小分类已同步",
                toLong(getFromMapObject(categoryStats.get("level2"), "synced")),
                toLong(getFromMapObject(categoryStats.get("level1"), "synced")),
                "大分类含其下小分类，因此其已同步数不应小于小分类"));

        checks.add(checkAtMost("分类聚合已同步之和 ≤ 已同步总数",
                synced, toLong(categoryStats.get("syncedByCategorySum")),
                "差异 = ES 中存在但未回填 categoryId 的历史文档，共 "
                        + toLong(categoryStats.get("unmarkedSynced")) + " 个"));

        // 增量块被开关关闭（incremental == null）或降级时，它的失败数是「未知」而不是 0，
        // 拿未知当上界会得出假失败（0 上界），因此这两种情况都跳过该校验而不是报错
        if (incremental != null && !Boolean.FALSE.equals(incremental.get("available"))) {
            checks.add(checkAtMost("同步失败商品数 ≤ 增量失败记录数",
                    toLong(incremental.get("failed")), failedProducts, null));
        }

        return checks;
    }

    private Map<String, Object> wrapChecks(List<Map<String, Object>> checks) {
        boolean pass = true;
        for (Map<String, Object> c : checks) {
            if (!Boolean.TRUE.equals(c.get("pass")) && "required".equals(c.get("level"))) {
                pass = false;
                break;
            }
        }
        Map<String, Object> consistency = new LinkedHashMap<>();
        consistency.put("pass", pass);
        consistency.put("checks", checks);
        return consistency;
    }

    private Map<String, Object> check(String name, long expected, long actual, String level, String note) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("expected", expected);
        m.put("actual", actual);
        m.put("diff", actual - expected);
        m.put("pass", expected == actual);
        m.put("level", level);
        if (note != null) {
            m.put("note", note);
        }
        return m;
    }

    /** 参考型校验：只要求 actual ≤ bound（用于「客观数据原因」导致的不等）。 */
    private Map<String, Object> checkAtMost(String name, long bound, long actual, String note) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("expected", bound);
        m.put("actual", actual);
        m.put("diff", actual - bound);
        m.put("pass", actual <= bound);
        m.put("level", "reference");
        if (note != null) {
            m.put("note", note);
        }
        return m;
    }

    /** 大小关系校验：要求 actual ≥ floor（如「大分类已同步 ≥ 小分类已同步」）。 */
    private Map<String, Object> checkAtLeast(String name, long floor, long actual, String note) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", name);
        m.put("expected", floor);
        m.put("actual", actual);
        m.put("diff", actual - floor);
        m.put("pass", actual >= floor);
        m.put("level", "reference");
        if (note != null) {
            m.put("note", note);
        }
        return m;
    }

    private Map<String, Object> getFromMapObject(Object value, String key) {
        return value instanceof Map ? (Map<String, Object>) value : new HashMap<>();
    }

    private Map<String, Object> buildWatermark() {
        Map<String, Object> watermark = new LinkedHashMap<>();
        Map<String, Object> wm = safeWatermark();
        watermark.put("lastSyncId", wm == null ? null : wm.get("maxId"));
        watermark.put("lastSyncTime", wm == null ? null : wm.get("maxSyncTime"));
        long esDocCountAll = esUsable() ? countEs(QueryBuilders.matchAllQuery()) : 0L;
        watermark.put("esDocCount", esDocCountAll);
        log.info("[es-sync-stats] [诊断] countEs(matchAll)={}", esDocCountAll);
        watermark.put("snapshotUpdateTime", LocalDateTime.now().format(DATE_TIME));
        return watermark;
    }

    private Map<String, Object> safeWatermark() {
        try {
            return statsMapper.selectSyncRecordWatermark();
        } catch (Exception e) {
            log.warn("[es-sync-stats] 读取同步水位失败", e);
            return null;
        }
    }

    /** 各用户已同步商品数：ES 按 createUserId 聚合。 */
    private Map<Long, Long> aggSyncedByUser() {
        return aggTerms("createUserId", ES_TERMS_SIZE).buckets;
    }

    /** 批量判断商品是否存在于 ES（限定 deleted=0）。 */
    private Set<Long> findExistingInEs(List<Long> ids) {
        Set<Long> result = new HashSet<>();
        if (ids == null || ids.isEmpty() || !esUsable()) {
            return result;
        }
        List<String> docIds = ids.stream().map(String::valueOf).distinct().collect(Collectors.toList());
        try {
            IdsQueryBuilder idsQuery = QueryBuilders.idsQuery();
            docIds.forEach(idsQuery::addIds);
            BoolQueryBuilder bool = QueryBuilders.boolQuery()
                    .must(idsQuery)
                    .must(QueryBuilders.termQuery("deleted", 0));
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(bool)
                    // 只回 _id（下面只用 hit.getId()）：带完整 _source 时 500 个 id 的响应约 600KB，
                    // 实测客户端 104ms；不带 _source 只有 33KB / 71ms
                    .withSourceFilter(new FetchSourceFilter(new String[]{"id"}, null))
                    .withPageable(PageRequest.of(0, Math.min(docIds.size(), 1000)))
                    .build();
            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            hits.forEach(hit -> {
                Object id = hit.getId();
                if (id != null) {
                    result.add(Long.valueOf(String.valueOf(id)));
                }
            });
        } catch (Exception e) {
            markEsFailure("ids");
            log.debug("[es-sync-stats] 批量查询 ES 商品存在性失败, size={}", docIds.size(), e);
        }
        return result;
    }

    /** ES 计数（精确，不受 track_total_hits 默认 1 万上限影响）。 */
    private long countEs(QueryBuilder filter) {
        if (!esUsable()) {
            return 0L;
        }
        try {
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(filter)
                    .withPageable(PageRequest.of(0, 1))
                    .build();
            return elasticsearchOperations.count(query, ProductDocument.class);
        } catch (Exception e) {
            markEsFailure("count");
            log.debug("[es-sync-stats] ES 计数失败", e);
            return 0L;
        }
    }

    /**
     * 商品列表「已同步」的 ES 查询条件：{@code deleted=0} + 可选 {@code createUserId} + {@code id} 上界。
     *
     * <p>{@code id} 上界排除 ES 里超出业务库 id 空间的残留文档（实测环境存在这类文档），
     * 与概览卡「已同步」同一条件，保证卡片数字与列表 total 同源。</p>
     */
    private QueryBuilder buildSyncedFilter(String userId, Long maxProductId) {
        BoolQueryBuilder bool = QueryBuilders.boolQuery()
                .must(QueryBuilders.termQuery("deleted", 0));
        Long uid = parseLong(userId);
        if (uid != null) {
            bool.must(QueryBuilders.termQuery("createUserId", uid));
        }
        if (maxProductId != null) {
            bool.must(QueryBuilders.rangeQuery("id").lte(maxProductId));
        }
        return bool;
    }

    /**
     * ES 精确计数：{@code null} = ES 不可用 / 查询失败（与 {@link #countEs} 的「失败按 0 计」区分开）。
     *
     * <p>管理端列表必须能把「查不了」和「真的是 0」分开，否则筛选页会显示成「一条都没有」。
     * 走 ES count API，不受 {@code track_total_hits} 默认 1 万上限影响。</p>
     */
    private Long countEsExact(QueryBuilder filter) {
        if (!esUsable()) {
            return null;
        }
        try {
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(filter)
                    .withPageable(PageRequest.of(0, 1))
                    .build();
            return elasticsearchOperations.count(query, ProductDocument.class);
        } catch (Exception e) {
            markEsFailure("count:products");
            log.warn("[es-sync-stats] 商品列表「已同步」计数失败", e);
            return null;
        }
    }

    /**
     * 按条件从 ES 取一页商品 id（只回 {@code _id}）。
     *
     * <p>排序口径与 DB 路径一致：默认 {@code updateTime} 倒序（最近变更优先）、同刻再按 {@code id} 倒序；
     * {@code sortType=id} 时仅按 {@code id} 倒序（历史行为）。</p>
     *
     * <p>{@code from} 必须是 {@code size} 的整数倍（调用方按 {@code (page-1)*size} 传入）。
     * 返回 {@code null} = 查询失败，由调用方降级为抽样路径。</p>
     */
    private List<Long> searchEsProductIds(QueryBuilder filter, int from, int size, String sortType) {
        if (size <= 0) {
            return new ArrayList<>();
        }
        try {
            Sort sort = isIdSort(sortType)
                    ? Sort.by(Sort.Order.desc("id"))
                    : Sort.by(Sort.Order.desc("updateTime"), Sort.Order.desc("id"));
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(filter)
                    .withSourceFilter(new FetchSourceFilter(new String[]{"id"}, null))
                    .withPageable(PageRequest.of(from / size, size, sort))
                    .build();
            SearchHits<ProductDocument> hits =
                    elasticsearchOperations.search(query, ProductDocument.class);
            List<Long> ids = new ArrayList<>();
            if (hits != null) {
                hits.forEach(hit -> {
                    ProductDocument doc = hit.getContent();
                    if (doc != null && doc.getId() != null) {
                        ids.add(doc.getId());
                    }
                });
            }
            return ids;
        } catch (Exception e) {
            markEsFailure("search:products");
            log.warn("[es-sync-stats] 商品列表「已同步」分页查询失败 from={} size={}", from, size, e);
            return null;
        }
    }

    /**
     * 未归类商品的双口径快照（ES 存量 / 数据库），口径说明见接口注释。
     *
     * <p><b>刻意不缓存</b>：本接口只在页面挂载与手动刷新时调用（不进轮询），频率极低；
     * 另建缓存会让它与页面其它数据库数字来自不同时刻，反而更难解释。</p>
     */
    @Override
    public Map<String, Object> uncategorizedSnapshot() {
        long start = System.currentTimeMillis();
        boolean esAvailable = esUsable();
        long dbUncategorized = statsMapper.countUncategorizedProducts();
        long esUncategorized = 0L;
        if (esAvailable) {
            // deleted=0 且 categoryId 缺失 / 0 / 为负 → 未归类文档。
            // 用 mustNot(range > 0) 而不是「缺失 or =0」两条 should：语义等价，且只需一次 count。
            esUncategorized = countEs(QueryBuilders.boolQuery()
                    .must(QueryBuilders.termQuery("deleted", 0))
                    .mustNot(QueryBuilders.rangeQuery("categoryId").gt(0)));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("esAvailable", esAvailable);
        data.put("esUncategorized", esUncategorized);
        data.put("dbUncategorized", dbUncategorized);
        data.put("dataTime", LocalDateTime.now().format(DATE_TIME));
        data.put("costMillis", System.currentTimeMillis() - start);
        log.info("[es-sync-stats] 未归类快照 ES={}（esAvailable={}） 数据库={} cost={}ms",
                esUncategorized, esAvailable, dbUncategorized, System.currentTimeMillis() - start);
        return data;
    }

    /**
     * 按数值字段做 terms 聚合（限定 {@code deleted = 0}）。
     *
     * @param field 字段名
     * @param size  桶上限；返回桶数达到上限时标记 {@code truncated}，提示调用方结果被截断
     */
    private TermsResult aggTerms(String field, int size) {
        if (!esUsable()) {
            return TermsResult.empty();
        }
        try {
            NativeSearchQuery query = new NativeSearchQueryBuilder()
                    .withQuery(QueryBuilders.termQuery("deleted", 0))
                    .addAggregation(AggregationBuilders.terms("byField").field(field).size(size))
                    .withPageable(PageRequest.of(0, 1))
                    .build();
            SearchHits<ProductDocument> hits = elasticsearchOperations.search(query, ProductDocument.class);
            Terms terms = extractTerms(hits, "byField");
            if (terms == null) {
                return TermsResult.empty();
            }
            Map<Long, Long> buckets = new HashMap<>();
            for (Terms.Bucket bucket : terms.getBuckets()) {
                buckets.put(bucket.getKeyAsNumber().longValue(), bucket.getDocCount());
            }
            return new TermsResult(buckets, buckets.size() >= size);
        } catch (Exception e) {
            markEsFailure("terms:" + field);
            log.debug("[es-sync-stats] ES 字段聚合失败, field={}", field, e);
            return TermsResult.empty();
        }
    }

    /**
     * 从查询结果中取 terms 聚合。
     *
     * <p>Spring Data Elasticsearch 4.x 的 {@code SearchHits#getAggregations()} 返回的是
     * {@code AggregationsContainer<?>}，需再取一次才是原生 {@code Aggregations}。</p>
     */
    private Terms extractTerms(SearchHits<ProductDocument> hits, String name) {
        AggregationsContainer<?> container = hits == null ? null : hits.getAggregations();
        if (container == null) {
            return null;
        }
        Object aggregations = container.aggregations();
        if (!(aggregations instanceof Aggregations)) {
            return null;
        }
        return ((Aggregations) aggregations).get(name);
    }

    /**
     * 当页商品的 ES 文档元数据（是否存在 / ES 写入次数）。
     *
     * <p><b>纯 ES 取数</b>：一次 {@code _search} 同时完成两件事，替换原先只判存在性的那次查询，
     * 净增 0 次 ES 请求。</p>
     * <ul>
     *   <li>是否存在：命中即存在（{@code deleted = 0}），用于判定「已同步」；</li>
     *   <li>{@code _version}：ES 为每个文档维护的写入版本号（每写一次 +1）→ 列表「ES 写入次数」。</li>
     * </ul>
     *
     * <p>不取 {@code _source}（元数据够用），响应体最小。</p>
     *
     * <p>口径提醒：{@code _version} 计的是「文档被写入 ES 的次数」，不是业务变更次数 ——
     * 同一批处理（100ms / 500 条）内同一商品的多次变更会被合并成一次写入；全量同步 / 重跑 /
     * 重试等非业务写入也会计入；失败与待同步的事件不计入。</p>
     */
    private Map<Long, EsDocMeta> loadEsDocMeta(List<Long> productIds) {
        Map<Long, EsDocMeta> result = new HashMap<>();
        if (productIds == null || productIds.isEmpty() || !esUsable()) {
            return result;
        }
        RestHighLevelClient client = restHighLevelClientProvider.getIfAvailable();
        if (client == null) {
            log.warn("[es-sync-stats] 未装配 RestHighLevelClient，商品「ES 写入次数」本次按不可用处理");
            return result;
        }
        try {
            String[] docIds = productIds.stream().map(String::valueOf).distinct().toArray(String[]::new);
            SearchRequest request = new SearchRequest("products");
            request.source(new SearchSourceBuilder()
                    .query(QueryBuilders.boolQuery()
                            .must(QueryBuilders.idsQuery().addIds(docIds))
                            .must(QueryBuilders.termQuery("deleted", 0)))
                    .fetchSource(false)
                    .version(true)
                    .size(docIds.length));
            SearchResponse response = client.search(request, RequestOptions.DEFAULT);
            for (org.elasticsearch.search.SearchHit hit : response.getHits().getHits()) {
                Long productId = parseLong(hit.getId());
                if (productId == null) {
                    continue;
                }
                EsDocMeta meta = new EsDocMeta();
                meta.version = hit.getVersion();
                result.put(productId, meta);
            }
        } catch (Exception e) {
            markEsFailure("docMeta");
            log.warn("[es-sync-stats] 读取商品 ES 文档元数据失败, size={}", productIds.size(), e);
        }
        return result;
    }

    /**
     * 加载商品所属分类信息：分类昵称（「大分类 / 小分类」）+ 分类归属用户昵称。
     *
     * <p>客户反馈第 7 条：商品列表需要标记「所属分类昵称」。</p>
     */
    private CategoryDetails loadCategoryDetails(List<Product> products) {
        CategoryDetails details = new CategoryDetails();
        Set<Long> categoryIds = products.stream()
                .map(Product::getCategoryId)
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
        if (categoryIds.isEmpty()) {
            return details;
        }
        try {
            List<ProductCategory> categories = categoryMapper.selectBatchIds(categoryIds);
            Map<Long, ProductCategory> byId = categories.stream()
                    .collect(Collectors.toMap(ProductCategory::getId, c -> c, (a, b) -> a));
            Set<Long> parentIds = categories.stream()
                    .map(ProductCategory::getParentId)
                    .filter(id -> id != null && id > 0)
                    .collect(Collectors.toSet());
            Map<Long, String> parentNames = new HashMap<>();
            if (!parentIds.isEmpty()) {
                categoryMapper.selectBatchIds(parentIds).forEach(
                        c -> parentNames.put(c.getId(), c.getCategoryName()));
            }
            Set<Long> ownerIds = new LinkedHashSet<>();
            for (ProductCategory category : categories) {
                String name = category.getCategoryName();
                Long parentId = category.getParentId();
                if (parentId != null && parentId > 0 && parentNames.containsKey(parentId)) {
                    name = parentNames.get(parentId) + " / " + name;
                }
                details.names.put(category.getId(), name);
                // 分类级别：优先取 level 字段，历史数据缺失时按 parentId 推导（有父级即小分类）
                Integer level = category.getLevel();
                if (level == null) {
                    level = (parentId != null && parentId > 0) ? 2 : 1;
                }
                details.levels.put(category.getId(), level);
                if (category.getUserId() != null) {
                    details.owners.put(category.getId(), category.getUserId());
                    ownerIds.add(category.getUserId());
                }
            }
            if (!ownerIds.isEmpty()) {
                for (User user : userMapper.selectBatchIds(ownerIds)) {
                    String display = hasText(user.getNickname()) ? user.getNickname() : user.getUsername();
                    details.ownerNames.put(user.getId(), display);
                }
            }
        } catch (Exception e) {
            log.warn("[es-sync-stats] 加载分类信息失败", e);
        }
        return details;
    }

    private boolean isEsAvailable() {
        return elasticsearchConfig.isEnabled() && elasticsearchConfig.isProductEnabled();
    }

    /**
     * 本次请求是否可以真正去调 ES：既要求开关打开，也要求不在熔断冷却期内。
     *
     * <p>背景：ES 不可用时（实测被网关拦截返回 403），概览接口原本会连发 4 次必然失败的
     * 请求（每次约 200ms 且带 TLS 握手），并且每次都往日志里写异常堆栈。
     * 熔断后这段时间直接返回空结果，既提速也止住日志噪音。</p>
     */
    private boolean esUsable() {
        return isEsAvailable() && System.currentTimeMillis() >= esCooldownUntil;
    }

    /** 记录一次 ES 失败并进入熔断冷却期（仅在首次失败时打日志，避免刷屏）。 */
    private void markEsFailure(String operation) {
        long now = System.currentTimeMillis();
        if (now >= esCooldownUntil) {
            log.warn("[es-sync-stats] ES 调用失败（{}），{} 秒内跳过 ES 查询以免拖慢统计接口；"
                            + "请检查管理端「系统设置 → ES采集配置」中的地址与凭据",
                    operation, ES_COOLDOWN_MILLIS / 1000);
        }
        esCooldownUntil = now + ES_COOLDOWN_MILLIS;
    }

    /**
     * 后台组装全量快照前，先把底层指标刷新到「本周期」（允许阻塞数秒，<b>只能由后台线程调用</b>）。
     *
     * <p>buildSnapshot 内部会经过 {@link #loadTotalByUser()} 与 {@link #loadStats(TimeRange)}，
     * 而它们在缓存过期时的策略是「先返回旧值 + 再挂一次后台刷新」。若不在组装前就地刷新，
     * 这份新快照就是用<b>上一代</b>的分母与维度数据拼出来的，界面表现为
     * 「快照时间更新了，但数字还是上一轮」，要再等一个 60 秒周期才追上 —— 这正是
     * 「全量统计看不到变化」的第二种成因。</p>
     *
     * <p>代价：过期周期里，这段内联刷新可能与各缓存自己的异步刷新重复一次同样的查询。
     * 由于 {@link #cacheRefreshExecutor} 是单线程，两者<b>串行</b>执行，DB 压力封顶为
     * 「每分钟最多 2 次覆盖索引扫描」，且命中各自的单飞标记不会无限叠加，可以接受。</p>
     */
    private void refreshUnderlyingBeforeSnapshot(TimeRange range, String rangeKey) {
        if (totalByUserCache == null
                || System.currentTimeMillis() - totalByUserCachedAt >= USER_METRICS_TTL_MILLIS) {
            queryTotalByUser();
        }
        StatsCache current = statsCache;
        if (current == null
                || !current.rangeKey.equals(rangeKey)
                || System.currentTimeMillis() - current.cachedAt >= USER_METRICS_TTL_MILLIS) {
            long expectedVersion = statsVersion.get();
            StatsCache rebuilt = buildStats(range, rangeKey, esUsable());
            synchronized (statsLock) {
                if (statsVersion.get() == expectedVersion) {
                    statsCache = rebuilt;
                }
            }
        }
    }

    /**
     * 单飞 + 异步刷新公共实现：已在刷新中或提交失败时静默跳过，绝不影响本次请求。
     *
     * <p><b>调用方必须自己在 task 里把重算结果写回缓存字段</b>（本方法收的是 {@link Runnable}，
     * 返回值会被丢弃）。写成 {@code refreshAsync(flag, () -> buildXxx(), name)} 会导致
     * 「重算真的跑了、日志也打了，但结果被丢掉、缓存永远停在冷启动那一次」——
     * 这正是「全量统计看不到变化」的成因。</p>
     *
     * <p><b>调用方还要自己防「旧结果覆盖新结果」</b>：后台重算耗时数秒，它代表提交时刻的数据。
     * 若期间发生同步写入（冷启动 / 强制刷新），应比对版本号后丢弃本次结果。</p>
     *
     * <p><b>看门狗</b>：单飞标记只在任务跑完后复位。若某次重算卡死（DB/ES 一直不返回），
     * 标记会一直是 {@code true}，此后所有刷新都被静默跳过 —— 缓存再次永久冻结，且日志里
     * 连重算记录都没有。这里比对任务已运行时长，超过 {@value #REFRESH_WATCHDOG_MILLIS}
     * 毫秒就强制复位（不重试，避免雪崩，交给下一次请求重新触发）。</p>
     */
    private void refreshAsync(RefreshGuard guard, String name, Runnable task) {
        if (snapshotComputing && guard != slowDimsGuard && guard != totalByUserGuard
                && guard != categoryEsGuard) {
            // 已有重算在飞：它自己会刷新快层，这里不再叠加第二次同表扫描。
            // 慢层两个 guard 除外（重算不负责慢层，它们要照常 SWR 自刷）；判据不能用 snapshotGuard，
            // 否则旧任务一结束 guard 空闲，并发请求会再提交一次完整重算。
            // categoryEs 同理除外：重算能命中它的缓存，但缓存过期后的刷新必须照常进行，
            // 否则这条 11~22 秒的 _mget 会被「重算期间一律跳过」永久冻结在过期值上。
            return;
        }
        if (!guard.refreshing.compareAndSet(false, true)) {
            // startedAt == 0 表示「刚抢到标记、还没来得及写入开始时间戳」，此时不能按卡死处理，
            // 否则会误复位标记并让第二个任务重复提交（CAS 成功到 set(startedAt) 之间存在这个窗口）
            long startedAt = guard.startedAt.get();
            long runningMillis = startedAt > 0 ? System.currentTimeMillis() - startedAt : 0L;
            if (runningMillis > REFRESH_WATCHDOG_MILLIS) {
                guard.refreshing.set(false);
                log.warn("[es-sync-stats] 后台刷新{}疑似卡死（已运行 {}ms > {}ms），强制复位单飞标记，交由下次请求重新触发",
                        name, runningMillis, REFRESH_WATCHDOG_MILLIS);
            }
            return;
        }
        guard.startedAt.set(System.currentTimeMillis());
        try {
            cacheRefreshExecutor.submit(() -> {
                try {
                    task.run();
                } catch (Exception e) {
                    log.warn("[es-sync-stats] 后台刷新{}失败，沿用旧值", name, e);
                } finally {
                    guard.refreshing.set(false);
                }
            });
        } catch (Exception e) {
            guard.refreshing.set(false);
            log.warn("[es-sync-stats] 提交{}后台刷新任务失败", name, e);
        }
    }

    @PreDestroy
    public void shutdownCacheExecutor() {
        cacheRefreshExecutor.shutdownNow();
        snapshotRefreshExecutor.shutdownNow();
    }

    private boolean matchUserStatus(String status, long synced, long pending, long failed) {
        if (!hasText(status) || "all".equalsIgnoreCase(status)) {
            return true;
        }
        if ("failed".equalsIgnoreCase(status)) {
            return failed > 0;
        }
        if ("pending".equalsIgnoreCase(status)) {
            return pending > 0;
        }
        if ("synced".equalsIgnoreCase(status)) {
            return isFullySynced(synced, pending, failed);
        }
        if ("partial".equalsIgnoreCase(status)) {
            return synced > 0 && !isFullySynced(synced, pending, failed);
        }
        return true;
    }

    /**
     * 用户同步状态（四态）。
     *
     * <p><b>为什么改</b>：旧规则是「只要还有未同步的商品，状态就是未同步」，
     * 而全平台商品约 767 万、ES 里只有几十万，<b>几乎没有用户能全部同步完</b>，
     * 于是状态列永远显示「未同步」，哪怕「已同步」列已经有几十万条数据 —— 会让人误判成同步没生效。</p>
     *
     * <p>现改为四态，让「已有部分商品同步成功」这件事在状态列上可见：</p>
     * <ul>
     *   <li>{@code success} 全部已同步：有已同步、且无未同步、无失败</li>
     *   <li>{@code partial} 部分同步：有已同步，但仍存在未同步或失败</li>
     *   <li>{@code failed} 同步失败：一条都没同步成功，且存在失败</li>
     *   <li>{@code pending} 未同步：一条都没同步成功，也没有失败</li>
     * </ul>
     */
    private String resolveUserStatus(long synced, long pending, long failed) {
        if (isFullySynced(synced, pending, failed)) {
            return "success";
        }
        if (synced > 0) {
            return "partial";
        }
        if (failed > 0) {
            return "failed";
        }
        return pending > 0 ? "pending" : "none";
    }

    /** 是否「全部已同步」：有已同步商品，且没有未同步、没有失败。 */
    private boolean isFullySynced(long synced, long pending, long failed) {
        return synced > 0 && pending == 0 && failed == 0;
    }

    private String sourceTypeText(Integer type) {
        if (type == null) {
            return "未标记";
        }
        return TYPE_NAMES.getOrDefault(type, "未知");
    }

    private TimeRange resolveTimeRange(String dateType, String startDate, String endDate) {
        if (!hasText(dateType) || "total".equalsIgnoreCase(dateType)) {
            return new TimeRange(null, null);
        }
        LocalDate today = LocalDate.now();
        switch (dateType.toLowerCase()) {
            case "today":
                return new TimeRange(today.atStartOfDay(), LocalDateTime.now());
            case "yesterday":
                return new TimeRange(today.minusDays(1).atStartOfDay(), today.atStartOfDay().minusNanos(1));
            case "last7days":
                return new TimeRange(today.minusDays(6).atStartOfDay(), LocalDateTime.now());
            case "last30days":
                return new TimeRange(today.minusDays(29).atStartOfDay(), LocalDateTime.now());
            case "custom":
            default:
                return new TimeRange(parseDateTime(startDate), parseDateTime(endDate));
        }
    }

    private String rangeKey(TimeRange range) {
        if (range.start == null && range.end == null) {
            return "total";
        }
        return (range.start == null ? "" : range.start.format(DATE_TIME))
                + "~" + (range.end == null ? "" : range.end.format(DATE_TIME));
    }

    private LocalDateTime parseDateTime(String text) {
        if (!hasText(text)) {
            return null;
        }
        try {
            String trimmed = text.trim();
            if (trimmed.length() <= 10) {
                return LocalDate.parse(trimmed, DATE_ONLY).atStartOfDay();
            }
            return LocalDateTime.parse(trimmed, DATE_TIME);
        } catch (Exception e) {
            log.warn("[es-sync-stats] 解析时间失败: {}", text);
            return null;
        }
    }

    /**
     * 分类树：父分类 id → 子分类 id 列表（仅保留父分类真实存在的边）。
     *
     * <p>小分类可挂多个大分类，按父集合逐个登记，只用于展示「含其下 N 个小分类」。</p>
     */
    private Map<Long, List<Long>> buildChildrenMap(Map<Long, CategoryBrief> briefs) {
        Map<Long, List<Long>> children = new HashMap<>();
        for (CategoryBrief brief : briefs.values()) {
            Set<Long> parentIds = brief.parentIds;
            if (parentIds == null || parentIds.isEmpty()) {
                continue;
            }
            for (Long parentId : parentIds) {
                if (briefs.containsKey(parentId)) {
                    children.computeIfAbsent(parentId, k -> new ArrayList<>()).add(brief.id);
                }
            }
        }
        return children;
    }

    /** 按 key 列表对 map 求和（key 为空时返回 0，不抛异常）。 */
    private long sumValues(Collection<Long> scopeIds, Map<Long, Long> map) {
        long sum = 0L;
        for (Long id : scopeIds) {
            Long value = map.get(id);
            if (value != null) {
                sum += value;
            }
        }
        return sum;
    }

    private long sumValues(Collection<Long> values) {
        long sum = 0L;
        for (Long value : values) {
            if (value != null) {
                sum += value;
            }
        }
        return sum;
    }

    /** 把 DB 的 source_type 值归一为内部键：NULL → {@link #TYPE_UNMARKED}。 */
    private int toTypeKey(Object value) {
        Long parsed = toLongOrNull(value);
        return parsed == null ? TYPE_UNMARKED : parsed.intValue();
    }

    private boolean hasText(String s) {
        return StringUtils.hasText(s);
    }

    private Long parseLong(String s) {
        if (!hasText(s)) {
            return null;
        }
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseInteger(String s) {
        if (!hasText(s)) {
            return null;
        }
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private Long toLongOrNull(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private <T> List<T> safeList(List<T> list) {
        return list == null ? new ArrayList<>() : list;
    }

    private List<Map<String, Object>> safeMapList(List<Map<String, Object>> list) {
        return list == null ? new ArrayList<>() : list;
    }

    // ==================== 内部数据结构 ====================

    /** 本人商品总数缓存条目：既存结果，也充当同一 userId 的单飞锁（见 {@link #cachedCountProductsByUser(Long)}）。
     *  字段 volatile 是为了让「超限清理」能无锁读写入时间；最坏只是把刚写入的时间戳读旧（判过期清掉），
     *  代价是下次多查一次库，不会产生错误数字。 */
    /** 本人分类列表基础数据缓存条目：既存结果，也充当同一 userId 的单飞锁（见 {@link #getUserCategoryData(Long)}）。
     *  字段 volatile 是为了让「超限清理」能无锁读写入时间；最坏只是把刚写入的时间戳读旧（判过期清掉），
     *  代价是下次多查一次库，不会产生错误数字。 */
    private static final class UserCategoryData {
        /** 用户全部分类行（含 categoryIcon），LinkedHashMap 保序 */
        private volatile Map<Long, Map<String, Object>> rawById;
        /** ES 分类索引里存在的分类 id */
        private volatile Set<Long> syncedCategoryIds;
        /** 分类索引开关是否打开 */
        private volatile boolean categoryEsEnabled;
        /** 状态是否可信（开关打开且查询成功）；false 时前端显示 -- */
        private volatile boolean categoryEsAvailable;
        /** 商品侧 ES 可用状态 */
        private volatile boolean esAvailable;
        /** 成功写入的时间戳（毫秒）；为 0 表示尚未成功加载（含上次查询失败） */
        private volatile long cachedAt;
    }

    private static final class UserProductCountEntry {
        /** 已成功取到的商品总数 */
        private volatile long count;
        /** 成功写入的时间戳（毫秒）；为 0 表示尚未成功加载（含上次查询失败） */
        private volatile long cachedAt;
    }

    /** 本人「同步失败商品 id 集合」缓存条目：既存结果，也充当同一 userId 的单飞锁
     *  （见 {@link #loadUserFailedIds(Long)}）。字段 volatile 是为了让「超限清理」能无锁读写入时间。 */
    private static final class UserFailedIdsEntry {
        /** 已成功取到的失败商品 id 集合 */
        private volatile Set<Long> ids;
        /** 成功写入的时间戳（毫秒）；为 0 表示尚未成功加载（含上次查询失败） */
        private volatile long cachedAt;
    }

    /** 本人失败商品 id 取数结果：id 集合 + 是否触到 {@link #FAILED_ID_LIMIT} 上限（触顶说明真实失败更多）。 */
    private static final class UserFailedIds {
        private final Set<Long> ids;
        private final boolean truncated;

        private UserFailedIds(Set<Long> ids, boolean truncated) {
            this.ids = ids;
            this.truncated = truncated;
        }
    }

    /** 「单字 / 切不出 ngram」关键字的有界 LIKE 扫描结果（见 {@link #scanUserProductsByLike(Long, String, int)}）。 */
    private static final class LikeScanResult {
        /** 命中商品 id（id 倒序） */
        private final List<Long> matchedIds;
        /** 实际扫描过的商品行数（前端据此提示「已扫描 N 件商品」） */
        private final int scanned;
        /** 是否扫到了该用户商品的末尾（false = 只扫了一段，结果可能不完整） */
        private final boolean exhausted;

        private LikeScanResult(List<Long> matchedIds, int scanned, boolean exhausted) {
            this.matchedIds = matchedIds;
            this.scanned = scanned;
            this.exhausted = exhausted;
        }
    }

    /** 单个商品在 ES 侧的文档元数据。 */
    private static final class EsDocMeta {
        /** ES 文档版本号（写入次数）。 */
        private long version;
    }

    /** 用户行基础指标（全部来自 {@link StatsCache}），供「用户列表」与「用户经营总览」共用。 */
    private static final class UserBaseRow {
        private final User user;
        private final long total;
        private final long synced;
        private final long pending;
        private final long failed;
        private final int level1Categories;
        private final int level2Categories;
        /** 已写入分类索引的大分类数；{@code null} = 分类索引不可用（前端显示「-」） */
        private final Integer level1SyncedCategories;
        /** 已写入分类索引的小分类数；{@code null} = 分类索引不可用（前端显示「-」） */
        private final Integer level2SyncedCategories;
        private final String status;

        private UserBaseRow(User user, long total, long synced, long pending, long failed,
                            int level1Categories, int level2Categories,
                            Integer level1SyncedCategories, Integer level2SyncedCategories,
                            String status) {
            this.user = user;
            this.total = total;
            this.synced = synced;
            this.pending = pending;
            this.failed = failed;
            this.level1Categories = level1Categories;
            this.level2Categories = level2Categories;
            this.level1SyncedCategories = level1SyncedCategories;
            this.level2SyncedCategories = level2SyncedCategories;
            this.status = status;
        }
    }

    /**
     * 当页用户经营指标（今日上新 / 我的关注 / 我的粉丝 / 人气）。
     *
     * <p>Map 中<b>缺失</b>的 key 表示该指标不可用（ES 未命中且降级开关关闭）→ 前端显示 `-`；
     * 关注与人气是纯 DB 指标，缺省按 0 处理。</p>
     */
    private static final class BusinessMetrics {
        private final Map<Long, Long> newToday = new HashMap<>();
        private final Map<Long, Long> followingCount = new HashMap<>();
        private final Map<Long, Long> fansCount = new HashMap<>();
        private final Map<Long, Long> popularity = new HashMap<>();
        /** 本页走了主库兜底的用户（排障用） */
        private final Set<Long> degradedUserIds = new LinkedHashSet<>();
        /** 本页 ES 命中的用户数（排障用） */
        private int esHitCount;
    }

    /** 分类层级精简信息（用于把商品分类上卷到一级分类）。 */
    private static final class CategoryBrief {
        private Long id;
        private Long userId;
        private Long parentId;
        /** 关联的全部父分类 ID（含主父），小分类可挂多个大分类 */
        private Set<Long> parentIds = new LinkedHashSet<>();
        private int level = 1;
        private String name;
    }

    /** 商品所属分类的展示信息。 */
    private static final class CategoryDetails {
        private final Map<Long, String> names = new HashMap<>();
        private final Map<Long, Long> owners = new HashMap<>();
        private final Map<Long, String> ownerNames = new HashMap<>();
        /** 分类级别：1-大分类，2-小分类（商品列表行的大/小分类标签用） */
        private final Map<Long, Integer> levels = new HashMap<>();
    }

    /** terms 聚合结果：桶 + 是否被 size 截断。 */
    private static final class TermsResult {
        private final Map<Long, Long> buckets;
        private final boolean truncated;

        private TermsResult(Map<Long, Long> buckets, boolean truncated) {
            this.buckets = buckets;
            this.truncated = truncated;
        }

        private static TermsResult empty() {
            return new TermsResult(new HashMap<>(), false);
        }
    }

    /**
     * 全量维度指标缓存快照。
     *
     * <p>所有字段都只取决于「当前数据状态 + 统计时间段」，与分页/筛选无关，因此可整体缓存。</p>
     */
    private static final class StatsCache {
        private final long cachedAt;
        private final String rangeKey;
        private final boolean esAvailable;
        private final Map<Long, Long> totalByUser;
        private final Map<Long, Long> syncedByUser;
        private final Map<Long, Long> failedByUser;
        private final Map<Integer, Long> failedByType;
        private final Map<Integer, Long> totalByType;
        private final Map<Integer, Long> syncedByType;
        private final Map<Long, Long> totalByCategory;
        private final Map<Long, Long> syncedByCategory;
        private final boolean categoryEstimated;
        private final Map<Long, Long> failedCountByCategory;
        private final long uncategorizedProducts;
        private final Map<Long, CategoryBrief> categoryBrief;
        private final Map<Long, int[]> categoryCountByUser;
        private final long failedProducts;
        private final Set<Long> failedIdSet;
        private final Set<Long> failedCategoryIds;
        /** 失败商品取数是否触到 {@code FAILED_ID_LIMIT} 上限（触顶说明真实失败数更多） */
        private final boolean failedTruncated;
        /** 数据库应同步分类清单中、已存在于 ES 分类索引的 id 集合；{@code null} = 分类索引不可用（开关未开 / 查询失败） */
        private final Set<Long> esCategoryIds;
        /** 分类索引本次是否可用（用于「分类自身同步状态」显示「不可用」而非 0） */
        private final boolean categoryEsAvailable;

        private StatsCache(long cachedAt, String rangeKey, boolean esAvailable,
                           Map<Long, Long> totalByUser, Map<Long, Long> syncedByUser,
                           Map<Long, Long> failedByUser, Map<Integer, Long> failedByType,
                           Map<Integer, Long> totalByType, Map<Integer, Long> syncedByType,
                           Map<Long, Long> totalByCategory,
                           Map<Long, Long> syncedByCategory, boolean categoryEstimated,
                           Map<Long, Long> failedCountByCategory, long uncategorizedProducts,
                           Map<Long, CategoryBrief> categoryBrief,
                           Map<Long, int[]> categoryCountByUser,
                           long failedProducts, Set<Long> failedIdSet, Set<Long> failedCategoryIds,
                           boolean failedTruncated,
                           Set<Long> esCategoryIds, boolean categoryEsAvailable) {
            this.cachedAt = cachedAt;
            this.rangeKey = rangeKey;
            this.esAvailable = esAvailable;
            this.totalByUser = totalByUser;
            this.syncedByUser = syncedByUser;
            this.failedByUser = failedByUser;
            this.failedByType = failedByType;
            this.totalByType = totalByType;
            this.syncedByType = syncedByType;
            this.totalByCategory = totalByCategory;
            this.syncedByCategory = syncedByCategory;
            this.categoryEstimated = categoryEstimated;
            this.failedCountByCategory = failedCountByCategory;
            this.uncategorizedProducts = uncategorizedProducts;
            this.categoryBrief = categoryBrief;
            this.categoryCountByUser = categoryCountByUser;
            this.failedProducts = failedProducts;
            this.failedIdSet = failedIdSet;
            this.failedCategoryIds = failedCategoryIds;
            this.failedTruncated = failedTruncated;
            this.esCategoryIds = esCategoryIds;
            this.categoryEsAvailable = categoryEsAvailable;
        }
    }

    /**
     * 分类索引存在性缓存条目。
     *
     * <p>单独一个类而不是直接缓存 {@code Set<Long>}：需要把「已经查过、结果是不可用」与
     * 「还没查过」区分开 —— 前者要沿用（否则每次重算都会重打已经挂掉的 ES），
     * 后者才触发一次真正查询。</p>
     */
    private static final class CategoryEsCache {
        private final long cachedAt;
        /** 已存在于分类索引的 id 集合；{@code null} = 分类索引不可用（开关未开 / 查询失败） */
        private final Set<Long> ids;

        private CategoryEsCache(long cachedAt, Set<Long> ids) {
            this.cachedAt = cachedAt;
            this.ids = ids;
        }
    }

    /**
     * 增量口径缓存快照（{@code product_sync_record}）。
     *
     * <p>独立于 {@link StatsCache} 与 {@link Snapshot}：正常条目 TTL 只有
     * {@value #INCREMENTAL_TTL_MILLIS} 毫秒，让页面「刷新」能拿到近实时值；
     * 聚合失败（超时）的降级条目改用 {@link #INCREMENTAL_BACKOFF_MILLIS} 做失败退避，
     * 避免读请求持续重试一条注定超时的全表分组。</p>
     */
    private static final class IncrementalCache {
        private final long cachedAt;
        private final String rangeKey;
        private final long recordTotal;
        private final Map<String, Long> byStatus;
        private final Map<String, Long> byType;
        /** 本次查询执行时刻（页面展示「增量统计时间」，与实际数据新鲜度一致） */
        private final String dataTime;
        /** 本次聚合是否成功。{@code false} = 全表分组超时被中断，页面显示「暂不可用」而不是一片 0 */
        private final boolean available;
        /** 本条目有效期：正常为 {@value #INCREMENTAL_TTL_MILLIS}，失败退避为 {@value #INCREMENTAL_BACKOFF_MILLIS} */
        private final long ttlMillis;

        private IncrementalCache(long cachedAt, String rangeKey, long recordTotal,
                                 Map<String, Long> byStatus, Map<String, Long> byType,
                                 String dataTime, boolean available, long ttlMillis) {
            this.cachedAt = cachedAt;
            this.rangeKey = rangeKey;
            this.recordTotal = recordTotal;
            this.byStatus = byStatus;
            this.byType = byType;
            this.dataTime = dataTime;
            this.available = available;
            this.ttlMillis = ttlMillis;
        }

        /**
         * 「暂不可用」条目：聚合失败（超时）时占位并做失败退避。
         *
         * <p>TTL 用 {@link #INCREMENTAL_BACKOFF_MILLIS} 而不是 30 秒，是为了避免
         * 每个读请求都重新触发一次注定超时的全表扫描。</p>
         */
        private static IncrementalCache unavailable(String rangeKey) {
            return new IncrementalCache(System.currentTimeMillis(), rangeKey, 0L,
                    new HashMap<>(), new HashMap<>(), null, false, INCREMENTAL_BACKOFF_MILLIS);
        }
    }

    /** 全量统计快照（客户反馈：「根据下方统计做个全量统计，可以理解是个快照」）。 */
    private static final class Snapshot {
        private final long snapshotAt;
        private final String rangeKey;
        private final Map<String, Object> payload;

        private Snapshot(long snapshotAt, String rangeKey, Map<String, Object> payload) {
            this.snapshotAt = snapshotAt;
            this.rangeKey = rangeKey;
            this.payload = payload;
        }
    }

    /** 统计时间范围，start/end 可为 null 表示不限制 */
    private static final class TimeRange {
        private final LocalDateTime start;
        private final LocalDateTime end;

        private TimeRange(LocalDateTime start, LocalDateTime end) {
            this.start = start;
            this.end = end;
        }
    }
}
