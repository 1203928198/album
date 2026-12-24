package com.example.ht.canal;

import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.EsFullSyncLock;
import com.example.ht.product.service.ProductCategoryEsService;
import com.example.ht.product.service.ProductEsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * ES 采集兜底巡检任务（商品 / 分类）。
 *
 * <h3>要解决的问题</h3>
 * <p>Canal 靠消费 MySQL binlog 做增量同步，而 binlog 有保留期。一旦 Canal 位点落后于
 * binlog 保留窗口（客户端长时间停机、Canal Server 故障等），被清理掉的 binlog 事件
 * <b>永远无法补回</b>，ES 会静默漏数据。现有 {@link CanalEsMonitorTask} 只监控「收到事件后写 ES
 * 是否失败」，<b>完全不监控「事件有没有被收到」</b>，所以这种漏同步无法被感知。</p>
 *
 * <h3>兜底思路（代价小、延迟小）</h3>
 * <ol>
 *   <li><b>常态（代价≈0）</b>：每 60s 比对一次 MySQL 与 ES 的数据水位。
 *       MySQL 侧取 {@code MAX(id)}（走主键，O(1)，商品侧<b>不做 COUNT</b>），
 *       ES 侧取 {@code max(id)} 聚合（doc_values，极快）。</li>
 *   <li><b>异常时（按需付费）</b>：水位差超阈值即判定「同步停摆」，打告警日志并
 *       自动触发一次<b>定向增量补齐</b>——按主键区间 {@code id > esMaxId} 分批拉取 MySQL
 *       并批量补写 ES（复用既有 bulk 写入路径，幂等）。</li>
 *   <li><b>分类残留对账</b>：分类表在水位之外另做 COUNT 与 ES count 比对——COUNT 对
 *       「删除中间段 id」敏感，可发现水位盲区的 ES 残留；不一致时以 ES 为驱动做一次
 *       全量对账，删除 MySQL 已不存在的文档（见 {@link #cleanupCategoryResiduals()}）。</li>
 * </ol>
 *
 * <p>关键点：补齐走的是<b>主键区间</b>而非 binlog，因此天然免疫「binlog 被清理」；
 * 且只有发现异常时才产生写开销，正常情况每分钟只做 2 次极小的查询。</p>
 *
 * <h3>已知取舍</h3>
 * <ul>
 *   <li><b>主键水位只能发现「新增被漏」</b>，发现不了「已有商品的更新被漏」。
 *       要覆盖后者需开启 {@link #UPDATE_TIME_WATERMARK_ENABLED}，其前提是
 *       {@code sys_product} 已建 {@code update_time} 单列索引（否则 MySQL 侧会全表扫 769 万行）。</li>
 *   <li><b>ES 索引为空时不自动补齐</b>：{@code maxId} 为 null 既可能是「索引被清空」也可能是
 *       「ES 未启用」，无法区分；自动补齐可能触发百万级任务，故只告警、提示人工走全量接口。</li>
 * </ul>
 *
 * <p>阈值与批量参数全部以常量写死（不注册到管理端「ES 采集配置」，避免增加运维配置项）。</p>
 *
 * @author ht
 * @since 2026-09-19
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CanalEsFallbackTask {

    // ==================== 阈值与批量参数（写死） ====================

    /** 商品主键水位落后告警阈值（条）。Canal 正常时 ES 水位应在 1~2 秒内追平，落后数千条即异常。 */
    public static final long PRODUCT_ID_LAG_THRESHOLD = 2000L;

    /** 分类主键水位落后告警阈值（条）。分类表体量小、变更少，阈值可更灵敏。 */
    public static final long CATEGORY_ID_LAG_THRESHOLD = 200L;

    /** 对账清洗时单批送 MySQL 做主键 IN 点查的 ES id 条数（控制单条 SQL 长度）。 */
    private static final int RESIDUAL_CHECK_BATCH_SIZE = 1000;

    /** 对账清洗时单轮最多删除的残留文档数（超出留待下轮，防止 bulk 过大拖长巡检）。 */
    private static final int RESIDUAL_DELETE_BATCH_SIZE = 10000;

    /** 时间水位落后告警阈值（分钟）：MySQL 最新变更时间比 ES 最新变更时间新出该值时判定停摆。 */
    public static final long TIME_LAG_THRESHOLD_MINUTES = 30L;

    /** 单批从 MySQL 拉取并写入 ES 的条数。 */
    public static final int REFILL_BATCH_SIZE = 1000;

    /** 单次巡检最多执行多少批（避免单次 tick 占用过久，剩余量留给下一轮）。 */
    public static final int REFILL_MAX_BATCHES = 10;

    /** 单次巡检最多补写多少条（硬上限，与 {@link #REFILL_MAX_BATCHES} 共同兜底）。 */
    public static final int REFILL_MAX_RECORDS = 5000;

    /**
     * 是否启用「商品更新时间水位」（<b>已开启</b>）。
     *
     * <p>开启后可发现「已有商品的更新被漏」（主键水位只能发现「新增被漏」）。前提是
     * {@code sys_product} 已建 {@code update_time} 单列索引
     * （见 {@code db/sys_product_update_time_index_20260919.sql}）：现有
     * {@code idx_product_stats_update_time} 以 {@code create_user_id} 打头，
     * 不满足 {@code MAX(update_time)} 的索引优化条件。</p>
     *
     * <p><b>安全护栏</b>：运行时先探测索引是否就绪（{@link #isUpdateTimeIndexReady()}），
     * 未就绪则自动降级为「仅主键水位」，避免每 60s 全表扫描 769 万行打爆数据库。</p>
     */
    public static final boolean UPDATE_TIME_WATERMARK_ENABLED = true;

    /** 索引探测未通过后的重试间隔（毫秒）：让「建好索引后无需重启」即可自动生效。 */
    private static final long INDEX_PROBE_RETRY_MILLIS = 10 * 60 * 1000L;

    /** 段级巡检失败后的最大尝试次数（含首次）。连接被静默掐断时，重试会重新从连接池借连接。 */
    private static final int RETRY_MAX_ATTEMPTS = 3;

    /** 段级巡检重试前的等待时长（毫秒）。 */
    private static final long RETRY_BACKOFF_MILLIS = 300L;

    // ==================== 依赖 ====================

    private final ProductMapper productMapper;
    private final ProductCategoryMapper productCategoryMapper;
    private final ProductEsService productEsService;
    private final ProductCategoryEsService productCategoryEsService;
    private final EsFullSyncLock esFullSyncLock;
    private final CanalEsAlertService alertService;
    private final ElasticsearchConfig elasticsearchConfig;
    /** 巡检结果缓存：供管理端健康监控读取，避免重复查询 */
    private final CanalEsFallbackStatus fallbackStatus;

    /** 防重入：补齐未结束时跳过本轮（单实例内 @Scheduled 本身串行，此处为双保险）。 */
    private final AtomicBoolean running = new AtomicBoolean(false);

    /** {@code idx_product_update_time} 是否就绪（null=尚未探测；false 时按间隔重试探测）。 */
    private volatile Boolean updateTimeIndexReady;

    /** 上次索引探测时间戳（毫秒）。 */
    private volatile long lastIndexProbeAt = 0L;

    /**
     * 每 60s 巡检一次：比对 MySQL 与 ES 水位，发现停摆则告警并定向补齐。
     *
     * <p>每轮固定输出一行 INFO 汇总（与 {@link CanalEsMonitorTask} 的水位日志同一风格），
     * 便于确认兜底机制是否在运行、当前水位是否正常。</p>
     */
    @Scheduled(fixedDelay = 60000)
    public void inspectAndRefill() {
        if (!running.compareAndSet(false, true)) {
            log.debug("[es-fallback] 上一轮巡检尚未结束，跳过本轮");
            return;
        }
        try {
            String productState;
            String categoryState;
            boolean roundOk = true;
            try {
                productState = withRetry("products", this::inspectProducts);
            } catch (Exception e) {
                log.warn("[es-fallback] 商品兜底巡检异常", e);
                roundOk = false;
                productState = "异常(商品巡检异常: " + e.getMessage() + ")";
                fallbackStatus.markError("products", "商品巡检异常: " + e.getMessage());
            }
            try {
                categoryState = withRetry("product_category", this::inspectCategories);
            } catch (Exception e) {
                log.warn("[es-fallback] 分类兜底巡检异常", e);
                roundOk = false;
                categoryState = "异常(分类巡检异常: " + e.getMessage() + ")";
                fallbackStatus.markError("product_category", "分类巡检异常: " + e.getMessage());
            }
            fallbackStatus.markInspected(roundOk);
            log.info("[es-fallback] 兜底巡检: products={}, product_category={}", productState, categoryState);
        } finally {
            // 必须放在最外层 finally：即使抛出 Error（如 OOM）导致上面两段 catch 未接住，
            // 也要保证 running 复位，否则会永久卡 true、兜底任务从此再也不跑。
            running.set(false);
        }
    }

    /**
     * 段级重试：数据库连接被服务端/中间设备静默掐断后，复用旧连接会抛
     * 「No operations allowed after connection closed」；每次重试都会重新从连接池借一条连接，
     * 通常第 2 次即可成功，从而避免整轮巡检被判为失败。
     */
    private String withRetry(String scope, Supplier<String> action) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= RETRY_MAX_ATTEMPTS; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException e) {
                last = e;
                if (attempt < RETRY_MAX_ATTEMPTS) {
                    log.warn("[es-fallback] {} 巡检第 {}/{} 次失败（{}），{}ms 后重试",
                            scope, attempt, RETRY_MAX_ATTEMPTS, e.getMessage(), RETRY_BACKOFF_MILLIS);
                    sleepQuietly(RETRY_BACKOFF_MILLIS);
                }
            }
        }
        throw last;
    }

    /** 短暂休眠；被中断时恢复中断标志后立即返回。 */
    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }



    // ==================== 商品 products ====================

    /** @return 本轮商品巡检结果的一句话描述（用于汇总日志与健康面板） */
    private String inspectProducts() {
        Long mysqlMaxId = null;
        Long esMaxId = null;
        Long idLag = null;
        Long timeLagMinutes = null;
        String state;
        // 本轮是否启用了「更新时间水位」（依赖 idx_product_update_time，未就绪自动降级）
        boolean timeWatermarkActive = false;

        if (!isProductEsEnabled()) {
            state = "跳过(ES商品开关未启用)";
        } else {
            mysqlMaxId = productMapper.selectMaxId();
            if (mysqlMaxId == null) {
                state = "跳过(MySQL无商品数据)";
            } else {
                esMaxId = productEsService.maxId();
                if (esMaxId == null) {
                    // ES 索引为空（或查询失败）：可能是索引被清空，也可能是 ES 刚启用尚未灌数据。
                    // 不自动补齐（可能触发百万级任务），只告警提示人工走全量接口。
                    alertService.rateLimited("fallback-products-empty",
                            "products 索引水位为空（MySQL 最大 id={}），ES 可能尚未灌数据或索引被清空；"
                                    + "如确认索引异常，请调用 POST /api/product/es-sync/sync-all 手动全量重建", mysqlMaxId);
                    state = "告警(ES水位为空, MySQL最大id=" + mysqlMaxId + ")";
                } else {
                    idLag = mysqlMaxId - esMaxId;
                    if (idLag < 0) {
                        // ES 是 MySQL 的副本，正常应满足 esMaxId <= mysqlMaxId。
                        // 出现 ES 水位反超，多为索引残留（全量同步只 upsert、从不删旧文档）或 ES/DB 环境不一致；
                        // 属异常，需人工核查，不能当「正常」静默放过，否则基于 id 的停摆检测会一直失真。
                        alertService.rateLimited("fallback-products-es-ahead",
                                "products ES 水位({}) 高于 MySQL({})，疑似索引残留或 ES/DB 环境不一致，"
                                        + "请核查两端是否同源（如本地 ES 是否误连空表 DB）", esMaxId, mysqlMaxId);
                        state = "异常(ES水位高于MySQL, mysql=" + mysqlMaxId + ", es=" + esMaxId + ")";
                    } else if (idLag >= PRODUCT_ID_LAG_THRESHOLD) {
                        if (esFullSyncLock.isLocked()) {
                            // 启动同步 / 手动全量进行中：ES 水位落后属预期，不判为停摆（避免误报告警）
                            state = "跳过(全量同步进行中, lag=" + idLag + ")";
                            fallbackStatus.markSkipped("products 滞后 " + idLag + " 条已达阈值 "
                                    + PRODUCT_ID_LAG_THRESHOLD + "，但全量同步锁被占用，本轮跳过定向补齐");
                        } else {
                            state = stallAndRefillProducts(mysqlMaxId, esMaxId, idLag,
                                    "主键水位落后 " + idLag + " 条（阈值 " + PRODUCT_ID_LAG_THRESHOLD + "）");
                        }
                    } else if (UPDATE_TIME_WATERMARK_ENABLED && isUpdateTimeIndexReady()) {
                        // 更新时间水位：前提是 idx_product_update_time 索引就绪；未就绪时自动降级为「仅主键水位」
                        timeWatermarkActive = true;
                        timeLagMinutes = productTimeLagMinutes();
                        if (timeLagMinutes != null && timeLagMinutes >= TIME_LAG_THRESHOLD_MINUTES) {
                            state = stallAndRefillProducts(mysqlMaxId, esMaxId, idLag,
                                    "更新时间水位落后 " + timeLagMinutes + " 分钟（阈值 " + TIME_LAG_THRESHOLD_MINUTES + "）");
                        } else {
                            state = "正常(mysql=" + mysqlMaxId + ", es=" + esMaxId + ", lag=" + idLag + ")";
                            if (idLag > 0 || (timeLagMinutes != null && timeLagMinutes > 0)) {
                                String timePart = timeLagMinutes == null ? "时间水位未计算"
                                        : "时间 lag=" + timeLagMinutes + "/" + TIME_LAG_THRESHOLD_MINUTES + " 分钟";
                                fallbackStatus.markSkipped("products 滞后未达阈值（主键 lag=" + idLag + "/"
                                        + PRODUCT_ID_LAG_THRESHOLD + " 条，" + timePart + "），未触发定向补齐");
                            }
                        }
                    } else {
                        state = "正常(mysql=" + mysqlMaxId + ", es=" + esMaxId + ", lag=" + idLag + ")";
                        if (idLag > 0) {
                            fallbackStatus.markSkipped("products 主键滞后 " + idLag + " 条未达阈值 "
                                    + PRODUCT_ID_LAG_THRESHOLD + "，且更新时间水位未生效"
                                    + "（idx_product_update_time 未就绪或开关关闭），未触发定向补齐");
                        }
                    }
                }
            }
        }

        // 复用本轮已算好的 timeWatermarkActive，避免再调一次 isUpdateTimeIndexReady()
        fallbackStatus.updateProduct(mysqlMaxId, esMaxId, idLag, timeLagMinutes, state, timeWatermarkActive);
        return state;
    }

    /** 商品同步停摆：告警 + 定向补齐，返回结果描述。 */
    private String stallAndRefillProducts(long mysqlMaxId, long esMaxId, long idLag, String reason) {
        alertService.rateLimited("fallback-products",
                "检测到 products 同步停摆（{}），MySQL 最大 id={} / ES 最大 id={}，开始定向补齐",
                reason, mysqlMaxId, esMaxId);
        int refilled = refillProducts(esMaxId);
        fallbackStatus.updateRefill("products", refilled, reason);
        return "停摆(" + reason + ")已补齐" + refilled + "条";
    }

    /** 商品更新时间水位差（分钟）；ES/MySQL 任一侧不可用返回 null。 */
    private Long productTimeLagMinutes() {
        LocalDateTime mysqlMaxUpdate = productMapper.selectMaxUpdateTime();
        LocalDateTime esMaxUpdate = productEsService.maxUpdateTime();
        if (mysqlMaxUpdate == null || esMaxUpdate == null) {
            return null;
        }
        return Duration.between(esMaxUpdate, mysqlMaxUpdate).toMinutes();
    }

    /**
     * 安全护栏：{@code idx_product_update_time} 索引是否已就绪。
     *
     * <p>开启 {@link #UPDATE_TIME_WATERMARK_ENABLED} 后，若索引未建，
     * {@code SELECT MAX(update_time) FROM sys_product} 会<b>全表扫描 769 万行</b>，
     * 每 60s 一次足以打爆数据库。因此先探测索引，未就绪则降级为「仅主键水位」。</p>
     *
     * <p>探测结果做缓存：就绪则长期复用；未就绪时每 {@link #INDEX_PROBE_RETRY_MILLIS}
     * 重试一次，这样索引建成后<b>无需重启</b>即可自动生效。</p>
     */
    private boolean isUpdateTimeIndexReady() {
        Boolean cached = updateTimeIndexReady;
        if (Boolean.TRUE.equals(cached)
                || (Boolean.FALSE.equals(cached) && System.currentTimeMillis() - lastIndexProbeAt < INDEX_PROBE_RETRY_MILLIS)) {
            return Boolean.TRUE.equals(cached);
        }
        synchronized (this) {
            Boolean recheck = updateTimeIndexReady;
            if (Boolean.TRUE.equals(recheck)
                    || (Boolean.FALSE.equals(recheck) && System.currentTimeMillis() - lastIndexProbeAt < INDEX_PROBE_RETRY_MILLIS)) {
                return Boolean.TRUE.equals(recheck);
            }
            lastIndexProbeAt = System.currentTimeMillis();
            try {
                boolean ready = productMapper.countUpdateTimeIndex() > 0;
                updateTimeIndexReady = ready;
                if (ready) {
                    log.info("[es-fallback] 已检测到索引 idx_product_update_time，「商品更新时间水位」生效");
                } else {
                    log.warn("[es-fallback] 未检测到索引 idx_product_update_time，已自动降级为「仅主键水位」，"
                            + "避免 MAX(update_time) 全表扫描 sys_product（769 万行）；"
                            + "请先执行 db/sys_product_update_time_index_20260919.sql，建好后 10 分钟内自动生效");
                }
                return ready;
            } catch (Exception e) {
                log.warn("[es-fallback] 探测 idx_product_update_time 索引失败，本轮回退为「仅主键水位」", e);
                updateTimeIndexReady = false;
                return false;
            }
        }
    }

    /**
     * 按主键区间定向补齐商品到 ES。
     *
     * <p>等价于「只对 {@code id > esMaxId} 的部分做一次缩量全量同步」：走主键索引，
     * 零 DDL、零深分页，且复用既有 bulk 写路径（幂等，重复写无害）。</p>
     *
     * @return 本次实际补写的条数
     */
    private int refillProducts(long esMaxId) {
        if (!esFullSyncLock.tryLock()) {
            // 手动全量/启动同步正在进行，避免互相打爆，留给下一轮
            log.warn("[es-fallback] 全量同步锁被占用，本轮跳过 products 定向补齐");
            return 0;
        }
        long lastId = esMaxId;
        int total = 0;
        try {
            for (int round = 0; round < REFILL_MAX_BATCHES && total < REFILL_MAX_RECORDS; round++) {
                List<Product> batch = productMapper.selectAllIncludeDeleted(lastId, REFILL_BATCH_SIZE);
                if (batch == null || batch.isEmpty()) {
                    break;
                }
                productEsService.syncProducts(batch);
                lastId = batch.get(batch.size() - 1).getId();
                total += batch.size();
                if (batch.size() < REFILL_BATCH_SIZE) {
                    break;
                }
            }
            if (total > 0) {
                log.warn("[es-fallback] products 定向补齐完成: esMaxId={} -> lastId={}, 本次补写 {} 条", esMaxId, lastId, total);
            }
            return total;
        } catch (Exception e) {
            log.error("[es-fallback] products 定向补齐失败（进度 lastId={}），下一轮巡检将自动重试", lastId, e);
            return total;
        } finally {
            esFullSyncLock.release();
        }
    }

    // ==================== 分类 product_category ====================

    private String inspectCategories() {
        Long mysqlMaxId = null;
        Long esMaxId = null;
        Long idLag = null;
        Long timeLagMinutes = null;
        String state;

        if (!isCategoryEsEnabled()) {
            state = "跳过(ES分类开关未启用)";
        } else {
            mysqlMaxId = productCategoryMapper.selectMaxId();
            if (mysqlMaxId == null) {
                state = "跳过(MySQL无分类数据)";
            } else {
                esMaxId = productCategoryEsService.maxId();
                if (esMaxId == null) {
                    // 走到这里说明分类 ES 开关已开启（见上方 isCategoryEsEnabled 判断），且 ES 查询异常
                    // 已在 ProductCategoryEsServiceImpl 内向上抛出，因此 null 只可能是「索引为空」。
                    // 索引为空时按水位 0 进入下方补齐逻辑，避免此类故障永不自愈。
                    alertService.rateLimited("fallback-categories-empty",
                            "product_category 索引水位为空（MySQL 最大 id={}），判定为索引尚未灌数据，本轮按水位 0 自动全量补齐", mysqlMaxId);
                    esMaxId = 0L;
                }
                idLag = mysqlMaxId - esMaxId;
                // 分类表无 update_time 索引，MAX(update_time) 为全表扫描，耗时随表增长线性增加，当前量级可接受
                LocalDateTime mysqlMaxUpdate = productCategoryMapper.selectMaxUpdateTime();
                LocalDateTime esMaxUpdate = productCategoryEsService.maxUpdateTime();
                if (mysqlMaxUpdate != null && esMaxUpdate != null) {
                    timeLagMinutes = Duration.between(esMaxUpdate, mysqlMaxUpdate).toMinutes();
                }
                // 数量比对：COUNT 对「删中间段 id」敏感，补齐主键/时间水位的盲区；ES 多则对账删除残留
                Long mysqlCount = productCategoryMapper.selectTotalCount();
                Long esCount = productCategoryEsService.countAll();
                if ((esCount != null && mysqlCount != null && esCount > mysqlCount)
                        || idLag < 0
                        || (timeLagMinutes != null && timeLagMinutes < 0)) {
                    cleanupCategoryResiduals();
                }
                if (idLag < 0) {
                    // 同商品：ES 水位反超 MySQL 属异常（索引残留 / 环境不一致），需人工核查。
                    alertService.rateLimited("fallback-categories-es-ahead",
                            "product_category ES 水位({}) 高于 MySQL({})，疑似索引残留或 ES/DB 环境不一致，"
                                    + "请核查两端是否同源", esMaxId, mysqlMaxId);
                    state = "异常(ES水位高于MySQL, mysql=" + mysqlMaxId + ", es=" + esMaxId + ")";
                } else if (idLag >= CATEGORY_ID_LAG_THRESHOLD) {
                    if (esFullSyncLock.isLocked()) {
                        state = "跳过(全量同步进行中, lag=" + idLag + ")";
                        fallbackStatus.markSkipped("product_category 滞后 " + idLag + " 条已达阈值 "
                                + CATEGORY_ID_LAG_THRESHOLD + "，但全量同步锁被占用，本轮跳过定向补齐");
                    } else {
                        state = stallAndRefillCategories(mysqlMaxId, esMaxId, idLag,
                                "主键水位落后 " + idLag + " 条（阈值 " + CATEGORY_ID_LAG_THRESHOLD + "）");
                    }
                } else if (timeLagMinutes != null && timeLagMinutes >= TIME_LAG_THRESHOLD_MINUTES) {
                    state = stallAndRefillCategories(mysqlMaxId, esMaxId, idLag,
                            "更新时间水位落后 " + timeLagMinutes + " 分钟（阈值 " + TIME_LAG_THRESHOLD_MINUTES + "）");
                } else {
                    state = "正常(mysql=" + mysqlMaxId + ", es=" + esMaxId + ", lag=" + idLag + ")";
                    if (idLag > 0 || (timeLagMinutes != null && timeLagMinutes > 0)) {
                        String timePart = timeLagMinutes == null ? "时间水位未计算"
                                : "时间 lag=" + timeLagMinutes + "/" + TIME_LAG_THRESHOLD_MINUTES + " 分钟";
                        fallbackStatus.markSkipped("product_category 滞后未达阈值（主键 lag=" + idLag + "/"
                                + CATEGORY_ID_LAG_THRESHOLD + " 条，" + timePart + "），未触发定向补齐");
                    }
                }
            }
        }

        fallbackStatus.updateCategory(mysqlMaxId, esMaxId, idLag, timeLagMinutes, state);
        return state;
    }

    /** 分类同步停摆：告警 + 定向补齐，返回结果描述。 */
    private String stallAndRefillCategories(long mysqlMaxId, long esMaxId, long idLag, String reason) {
        alertService.rateLimited("fallback-categories",
                "检测到 product_category 同步停摆（{}），MySQL 最大 id={} / ES 最大 id={}，开始定向补齐",
                reason, mysqlMaxId, esMaxId);
        int refilled = refillCategories(esMaxId);
        fallbackStatus.updateRefill("product_category", refilled, reason);
        return "停摆(" + reason + ")已补齐" + refilled + "条";
    }

    /**
     * 按主键区间定向补齐分类到 ES。
     *
     * <p>与商品同一套思路：分类<b>不走「定时全量重灌」</b>，而是同样走 {@code id > esMaxId}
     * 的增量区间，因此即使分类涨到百万级也不会产生「每次全量重灌」的写入放大与快照覆盖问题。</p>
     *
     * @return 本次实际补写的条数
     */
    private int refillCategories(long esMaxId) {
        if (!esFullSyncLock.tryLock()) {
            log.warn("[es-fallback] 全量同步锁被占用，本轮跳过 product_category 定向补齐");
            return 0;
        }
        long lastId = esMaxId;
        int total = 0;
        try {
            for (int round = 0; round < REFILL_MAX_BATCHES && total < REFILL_MAX_RECORDS; round++) {
                List<ProductCategory> batch = productCategoryMapper.selectAllAfterId(lastId, REFILL_BATCH_SIZE);
                if (batch == null || batch.isEmpty()) {
                    break;
                }
                productCategoryEsService.syncCategories(batch);
                lastId = batch.get(batch.size() - 1).getId();
                total += batch.size();
                if (batch.size() < REFILL_BATCH_SIZE) {
                    break;
                }
            }
            if (total > 0) {
                log.warn("[es-fallback] product_category 定向补齐完成: esMaxId={} -> lastId={}, 本次补写 {} 条", esMaxId, lastId, total);
            }
            return total;
        } catch (Exception e) {
            log.error("[es-fallback] product_category 定向补齐失败（进度 lastId={}），下一轮巡检将自动重试", lastId, e);
            return total;
        } finally {
            esFullSyncLock.release();
        }
    }

    /**
     * 对账清洗 ES 分类索引中 MySQL 已不存在的残留文档。
     *
     * <p>分类为物理删除，若 after-commit 同步失败（ES 抖动）或分类开关被关，ES 文档会残留，
     * 导致小程序列表仍展示已删分类、点击修改报「分类不存在」。主键/时间水位发现不了中间段 id
     * 的残留，由数量比对触发；对账以 ES 为驱动：search_after 翻页枚举 doc id，分批主键 IN 点查
     * MySQL，差集即残留。任何一步失败只记日志、跳过本轮，不影响巡检主流程。</p>
     */
    private void cleanupCategoryResiduals() {
        if (!esFullSyncLock.tryLock()) {
            return;
        }
        try {
            Set<Long> esIds = productCategoryEsService.findAllIds();
            if (esIds == null || esIds.isEmpty()) {
                return;
            }
            List<Long> residuals = new ArrayList<>();
            List<Long> batch = new ArrayList<>(RESIDUAL_CHECK_BATCH_SIZE);
            for (Long esId : esIds) {
                if (esId == null) {
                    continue;
                }
                batch.add(esId);
                if (batch.size() >= RESIDUAL_CHECK_BATCH_SIZE) {
                    collectResiduals(batch, residuals);
                    batch.clear();
                }
            }
            if (!batch.isEmpty()) {
                collectResiduals(batch, residuals);
            }
            if (residuals.isEmpty()) {
                return;
            }
            // 删除同样限量：超出部分留待下轮——异常持续会再次触发，且已删文档移出索引后
            // 下轮枚举窗口自然前移，等价于断点续传
            int deleted = 0;
            for (int from = 0; from < residuals.size(); from += RESIDUAL_DELETE_BATCH_SIZE) {
                int to = Math.min(from + RESIDUAL_DELETE_BATCH_SIZE, residuals.size());
                productCategoryEsService.deleteCategories(residuals.subList(from, to));
                deleted = to;
            }
            log.warn("[es-fallback] 清洗ES分类残留文档: 本轮删除={}/{}, ids={}",
                    deleted, residuals.size(), residuals.size() <= 20 ? residuals : "过多从略");
            alertService.rateLimited("fallback-categories-residual",
                    "清洗 ES 分类索引文档 {} 条（MySQL 中已不存在），剩余下轮继续", deleted);
        } catch (Exception e) {
            log.error("[es-fallback] 清洗ES分类残留失败", e);
        } finally {
            esFullSyncLock.release();
        }
    }

    /** 一批 ES id 中筛出 MySQL 已不存在的：主键 IN 点查，命中集合作差集。 */
    private void collectResiduals(List<Long> esBatch, List<Long> residuals) {
        if (esBatch == null || esBatch.isEmpty()) {
            return;
        }
        List<Long> existingIds = productCategoryMapper.selectExistingIds(esBatch);
        Set<Long> existingSet = new HashSet<>(existingIds);
        for (Long esId : esBatch) {
            if (!existingSet.contains(esId)) {
                residuals.add(esId);
            }
        }
    }

    // ==================== 开关判断 ====================

    private boolean isProductEsEnabled() {
        try {
            return elasticsearchConfig.isEnabled() && elasticsearchConfig.isProductEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isCategoryEsEnabled() {
        try {
            return elasticsearchConfig.isEnabled() && elasticsearchConfig.isCategoryEnabled();
        } catch (Exception e) {
            return false;
        }
    }
}
