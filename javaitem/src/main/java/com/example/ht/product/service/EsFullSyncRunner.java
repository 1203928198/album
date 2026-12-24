package com.example.ht.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.productsync.entity.ProductSyncBatchCategory;
import com.example.ht.productsync.service.EsFullSyncRoundService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * ES 全量同步执行器（商品 + 分类）。
 *
 * <p>统一承接三条触发路径（手动接口 / 管理端开关 / 重启自动同步），
 * 共用同一份循环体、进度文件与 {@link EsFullSyncLock}。</p>
 *
 * <p><b>可中断、可续跑</b>：循环中随时检查 {@code stopRequested}，停止后进度保留，
 * 再次开启从断点续跑。整批异常就地重试，连续 {@value #MAX_CONSECUTIVE_ERRORS} 次仍失败
 * 才停轮；部分失败（多为脏数据）不重试，随批次跳过并计入统计。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EsFullSyncRunner {

    /** 进度文件路径（与启动同步监听器共用，支持断点续传）：v2 为 JSON 多段格式，旧版为单数字 */
    private static final String PROGRESS_FILE = "es_sync_progress.txt";
    private static final int BATCH_SIZE = 1000;
    private static final int SYNC_BATCH_SIZE = 100;
    private static final int MAX_CONSECUTIVE_ERRORS = 5;
    /** 整批失败就地重试前的退避间隔（毫秒） */
    private static final long SYNC_RETRY_BACKOFF_MILLIS = 1000L;
    /** 进度落库节流步长：每同步这么多条才把进度写一次库（内存进度仍每批刷新） */
    private static final long PROGRESS_PERSIST_STEP = 5000L;
    /** 全量同步默认并发段数（可通过 es-collect 配置调整） */
    private static final int DEFAULT_FULL_SYNC_CONCURRENCY = 4;
    /** 全量同步并发段数上限：受 HikariCP 连接池约束，过大将导致连接争抢 */
    private static final int MAX_FULL_SYNC_CONCURRENCY = 8;
    /** 「商品索引」开关在本轮中途被关闭时的结束文案 */
    private static final String SWITCH_OFF_MESSAGE = "商品索引开关已关闭，本轮提前结束，进度保留可续跑";

    // ===== 一轮的结束方式（落库到 product_sync_batch.outcome） =====
    /** 自然跑完（含「无剩余商品」） */
    public static final String OUTCOME_COMPLETED = "completed";
    /** 被 {@link #stop()} 请求中断（进度保留，可续跑） */
    public static final String OUTCOME_STOPPED = "stopped";
    /** 连续错误达上限或异常中断 */
    public static final String OUTCOME_FAILED = "failed";
    /** 前置条件未满足，本轮什么都没做 */
    public static final String OUTCOME_SKIPPED = "skipped";
    /** 分布式锁被占用，本轮根本没启动（不落库、不回写开关） */
    public static final String OUTCOME_LOCKED = "locked";

    private final ProductMapper productMapper;
    private final ProductEsService productEsService;
    private final EsFullSyncLock fullSyncLock;
    private final ElasticsearchConfig elasticsearchConfig;
    private final EsFullSyncRoundService roundService;
    private final ProductCategoryMapper categoryMapper;
    private final ProductCategoryEsService categoryEsService;

    @Autowired
    @Qualifier("asyncExecutor")
    private Executor asyncExecutor;

    /** 分类同步专用池：与商品同步并行，避免 6900+ 条分类的写入阻塞商品进度 */
    @Autowired
    @Qualifier("categorySyncExecutor")
    private Executor categorySyncExecutor;

    /** 全量同步分段并行池：每个商品 ID 段一个 worker；有界（上限 MAX_FULL_SYNC_CONCURRENCY），
     *  与 asyncExecutor（协调）、categorySyncExecutor（分类）隔离，避免相互争抢线程 */
    @Autowired
    @Qualifier("fullSyncSegmentExecutor")
    private Executor fullSyncSegmentExecutor;

    /** 是否有全量同步正在执行 */
    private volatile boolean running;
    /** 是否收到停止请求 */
    private volatile boolean stopRequested;
    /**
     * 是否来自「用户主动停止」（管理端关闭开关）。
     *
     * <p>与 {@link #stopRequested} 的区别：后者也会被「连续错误达上限」内部置位，
     * 无法区分「用户要求停」与「错误自停」。本标志只在 {@link #stop()}（用户关开关）时置位，
     * 用于结束方式判定时让「用户主动停止」优先于并发错误 / 查询超时，避免手动停止被改判成「中断」。</p>
     */
    private volatile boolean userStopRequested;
    /**
     * 进程内执行体互斥（兜底 Redis 锁）。
     *
     * <p>不同入口（开关 {@code start()} vs 手动接口 {@code runFullSync()} vs 启动自动同步）
     * 只靠分布式锁把关；而 {@code tryLock()} 在 Redis 异常时是"默认放行"的，此时两个执行体会并发跑，
     * 互相覆盖共享的 {@code segments} / 进度文件，导致进度被写回段首。用进程内 CAS 彻底堵住。</p>
     */
    private final AtomicBoolean executing = new AtomicBoolean(false);

    // ===== 运行中的进度（供前端轮询，纯内存，随每轮重置） =====
    private final AtomicLong progressSynced = new AtomicLong(0);
    private final AtomicLong progressFailed = new AtomicLong(0);
    private volatile long progressTotal;
    private volatile Long currentBatchId;
    /** 上一次落库时的已处理条数（成功 + 失败），用于进度写库节流 */
    private final AtomicLong lastPersistedProgress = new AtomicLong(0);
    /** 本轮分段（并行扫描单位），启动后只读、各段自更新 cursor */
    private volatile List<SegmentProgress> segments;
    /**
     * 各段「已落盘游标」的下限（按段下界 lo 记录）。落盘时游标只增不减：
     * 任何路径想把某段游标写回段首都会被拦下并打 WARN，避免进度被清零后自我锁死
     * （表现为「每轮都从段首重扫、待处理恒等于总量」）。
     */
    private final Map<Long, Long> persistedCursorFloor = new ConcurrentHashMap<>();
    /**
     * 最近一次成功读到/写出的进度快照。
     *
     * <p>文件临时不可读（被占用 / 正在写入 / 被误删）时用它兜底，
     * 避免把"有历史进度"误判成"没有进度"从而从段首全新重扫。</p>
     */
    private volatile ProgressData lastProgressData;
    /** 进度文件锚点：ID 区间的起止（续跑时复用，保证分区边界稳定） */
    private volatile Long progressMinId;
    private volatile Long progressMaxId;
    /** 进度文件序列化（JSON），独立于业务 ObjectMapper，避免循环依赖 */
    private static final ObjectMapper PROGRESS_MAPPER = new ObjectMapper();

    public boolean isRunning() {
        return running;
    }

    /**
     * 后台异步启动一次全量同步。已在执行则忽略，避免重复触发。
     *
     * @param trigger  触发来源，决定结束后是否回写「全量同步」开关
     * @param onFinish 一轮结束后的回调（可为 null）；回调内异常被吞掉，不影响同步结果
     */
    public void start(FullSyncTrigger trigger, Consumer<FullSyncResult> onFinish) {
        if (running) {
            log.info("[es-full-sync] 已有全量同步在执行，忽略本次启动");
            return;
        }
        stopRequested = false;
        userStopRequested = false;
        asyncExecutor.execute(() -> {
            try {
                runFullSync(trigger, false, onFinish);
            } catch (Exception e) {
                log.error("[es-full-sync] 后台全量同步异常", e);
            }
        });
    }

    /** 无需结束回调的启动（如后端重启自动同步） */
    public void start(FullSyncTrigger trigger) {
        start(trigger, null);
    }

    /**
     * 请求停止（管理端开关关闭时调用）。
     * 循环下一轮检查到即退出，已同步进度保留，再次开启可续跑。
     *
     * <p><b>无条件置位</b>：{@code running} 要等异步线程抢到锁之后才为 true，
     * 而用户可能在线程真正启动之前就点了关闭。若像早期实现那样在未运行时把标志复位，
     * 停止请求会被直接丢弃、同步照跑不误。这里改为无条件置位 ——
     * {@link #execute()} 在真正开跑前会再检查一次，因此对「尚未开始」同样有效。
     * 标志由 {@link #start(FullSyncTrigger, Consumer)} 在提交任务前复位。</p>
     */
    public void stop() {
        stopRequested = true;
        userStopRequested = true;
        if (!running) {
            log.info("[es-full-sync] 同步尚未开始执行，已记录停止请求（线程启动后将立即退出）");
            return;
        }
        log.info("[es-full-sync] 收到停止请求，将在当前批次结束后中断（进度已保存，可再次开启续跑）");
    }

    /**
     * 执行一次全量同步（同步阻塞，直到完成/中断/失败）。
     *
     * @param reset 是否清除进度从头开始
     */
    public FullSyncResult runFullSync(boolean reset) {
        return runFullSync(FullSyncTrigger.MANUAL, reset, null);
    }

    /**
     * 执行一次全量同步，并在退出后落库本轮统计、触发结束回调。
     *
     * @param trigger  触发来源
     * @param reset    是否清除进度从头开始
     * @param onFinish 结束回调（可为 null）
     */
    public FullSyncResult runFullSync(FullSyncTrigger trigger, boolean reset,
                                      Consumer<FullSyncResult> onFinish) {
        FullSyncResult result;
        try {
            result = execute(trigger, reset);
        } catch (Throwable t) {
            // 兜底：execute 抛出未捕获错误（如 OOM 等 Error，注意 execute 内部只 catch Exception）
            // 时也必须收尾本轮，否则轮次会永远停在 running，页面一直显示「同步中」。
            log.error("[es-full-sync] 全量同步执行体抛出未捕获错误，按失败收尾", t);
            saveProgressFile();
            result = FullSyncResult.builder()
                    .code(500).message("同步失败: " + t.getMessage())
                    .outcome(OUTCOME_FAILED).batchId(currentBatchId).build();
        }
        // 所有结束方式都落库（含 locked 空轮次），batchId 为 null 时 close 内部直接跳过
        roundService.close(result.getBatchId(), result.getOutcome(), result.getSynced(),
                result.getFailed(), result.getEndLastId(), result.getMessage(),
                result.getCategoryCounters());
        // 本轮已收尾，顺带淘汰超出上限的旧轮次，避免明细表持续膨胀
        roundService.evictOverflowRounds();
        if (onFinish != null) {
            try {
                onFinish.accept(result);
            } catch (Exception e) {
                log.error("[es-full-sync] 全量同步结束回调执行失败", e);
            }
        }
        return result;
    }

    /**
     * 分批同步主循环。所有退出点只负责返回结果，落库与回调统一在 {@link #runFullSync} 处理。
     */
    private FullSyncResult execute(FullSyncTrigger trigger, boolean reset) {
        if (!fullSyncLock.tryLock()) {
            log.warn("[es-full-sync] 全量同步分布式锁已被占用，跳过本次同步");
            // 仍开一个空轮次留痕：否则用户只看到开关自己关了、列表却什么都没有，无从排查
            Long lockedBatchId = roundService.open(trigger, 0, null);
            return FullSyncResult.builder()
                    .code(423)
                    .message("已有其它全量同步在执行（分布式锁被占用），本轮未执行；请稍后重试")
                    .outcome(OUTCOME_LOCKED).batchId(lockedBatchId).build();
        }
        // 进程内互斥（兜底）：同一时刻只允许一个执行体，避免并发 execute 互相覆盖
        // 共享的 segments / 进度文件（历史上表现为进度被写回段首、续跑不生效）。
        if (!executing.compareAndSet(false, true)) {
            log.warn("[es-full-sync] 本进程已有全量同步在执行，忽略本次启动");
            fullSyncLock.release();
            return FullSyncResult.builder()
                    .code(423).message("已有全量同步在执行").outcome(OUTCOME_LOCKED).build();
        }
        running = true;
        progressSynced.set(0);
        progressFailed.set(0);
        progressTotal = 0;
        currentBatchId = null;
        lastPersistedProgress.set(0);
        segments = null;
        try {
            // 开启后极短时间内就被关闭的场景：线程启动时用户已点了停止，此处直接退出
            if (stopRequested) {
                log.info("[es-full-sync] 启动前已收到停止请求，本轮不执行同步");
                return FullSyncResult.builder()
                        .code(200).message("已中断，本轮未执行同步")
                        .outcome(OUTCOME_STOPPED).build();
            }
            int concurrency = resolveConcurrency();

            // 解析进度文件：v2 多段格式续跑；旧单数字格式过渡（清掉后从断点全量重扫）；
            // 无文件（或 reset）则从零 / 断点开始
            ProgressData v2 = reset ? null : loadProgressV2();
            if (v2 == null && !reset) {
                // 关键语义区分：
                //   · 文件不存在            → 真的没进度，可以全新扫描；
                //   · 文件存在但本次读不出来 → 进度还在，只是这次没读到，绝不能当成"没进度"。
                // 旧逻辑把后者也当"没进度"处理：全新扫描 + 顺手 clearProgress() 删文件，
                // 于是进度被一次性清零，此后每轮都从段首(121110)开始 —— 这正是本次问题的根源。
                if (Files.exists(Paths.get(PROGRESS_FILE))) {
                    if (lastProgressData != null) {
                        log.warn("[es-full-sync] 进度文件存在但本次未解析成功，改用内存中的最近快照续跑（不从头扫）");
                        v2 = lastProgressData;
                    } else {
                        log.error("[es-full-sync] 进度文件存在但无法解析；为免进度被清零，本轮中止；文件={}",
                                Paths.get(PROGRESS_FILE).toAbsolutePath());
                        return FullSyncResult.builder()
                                .code(500)
                                .message("进度文件无法解析，为避免从头重扫已中止；请检查 "
                                        + Paths.get(PROGRESS_FILE).toAbsolutePath())
                                .outcome(OUTCOME_FAILED).build();
                    }
                }
            }
            boolean fresh;
            Long minId;
            Long maxId;
            if (v2 != null) {
                fresh = false;
                minId = v2.minId;
                maxId = v2.maxId;
                segments = toSegments(v2);
                // 游标只增不减（进程内自愈）：以「本进程已确认的最大游标」为下限，
                // 把读到的游标抬到不低于它。这样即使文件被某次落盘写回段首，
                // 续跑也不会真的从段首重来。
                for (SegmentProgress s : segments) {
                    Long floor = persistedCursorFloor.get(s.lo);
                    if (floor != null && s.cursor < floor) {
                        log.warn("[es-full-sync] 段[{}] 进度文件游标({}) 低于已确认进度({})，已按 {} 续跑（进度不会被清零）",
                                s.lo, s.cursor, floor, floor);
                        s.cursor = floor;
                    } else {
                        persistedCursorFloor.put(s.lo, s.cursor);
                    }
                }
            } else {
                fresh = true;
                // 真正全新扫描：清掉游标下限
                persistedCursorFloor.clear();
                Long legacy = reset ? null : loadLegacyCursor();
                if (legacy != null) {
                    clearProgress();
                }
                minId = (legacy == null) ? 0L : legacy;
                maxId = productMapper.selectMaxId();
                if (maxId == null) {
                    maxId = minId;
                }
                clearProgress();
                segments = partition(minId, maxId, concurrency);
            }
            progressMinId = minId;
            progressMaxId = maxId;

            // 续跑：基于旧段游标重算每段的 safeStart（fresh 时每段起点即 lo，无需重算）
            if (!fresh) {
                recomputeSafeStart(segments);
            }
            // 启动即落盘一次：即便立刻崩溃也能从多段游标精确续跑
            saveProgressFile();

            if (!elasticsearchConfig.isProductEnabled()) {
                log.info("[es-full-sync] 商品索引开关已关闭，跳过全量同步");
                Long batchId = roundService.open(trigger, 0, minId);
                currentBatchId = batchId;
                return FullSyncResult.builder()
                        .code(405).message("商品索引开关已关闭，未执行同步")
                        .outcome(OUTCOME_SKIPPED).batchId(batchId).startLastId(minId).build();
            }

            long remaining = computeRemaining(segments);
            if (remaining == 0) {
                log.info("[es-full-sync] 所有商品已同步完成，无需继续");
                clearProgress();
                Long batchId = roundService.open(trigger, 0, minId);
                currentBatchId = batchId;
                return FullSyncResult.builder()
                        .code(200).message("所有商品已同步完成")
                        .outcome(OUTCOME_COMPLETED).batchId(batchId).startLastId(minId).build();
            }

            log.info("[es-full-sync] 开始分批并行同步商品到ES，并发段数={}，剩余约: {}", concurrency, remaining);
            Long batchId = roundService.open(trigger, remaining, minId);
            currentBatchId = batchId;
            progressTotal = remaining;

            // 分类与商品写入不同索引、互不依赖：独立池并行，避免分类写入阻塞商品进度
            CompletableFuture<Long> categoryFuture =
                    CompletableFuture.supplyAsync(this::syncCategories, categorySyncExecutor);

            // 各 ID 段提交到分段并行池并发扫描
            List<CompletableFuture<SegmentResult>> futures = new ArrayList<>(segments.size());
            for (SegmentProgress seg : segments) {
                futures.add(CompletableFuture.supplyAsync(() -> runSegment(seg, batchId), fullSyncSegmentExecutor));
            }

            // 等待所有段完成（异常已在 runSegment 内吞掉，future 不会抛）
            try {
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            } catch (Exception e) {
                log.error("[es-full-sync] 等待分段同步完成异常", e);
            }

            // 聚合各段结果
            boolean stopped = false;
            boolean failed = false;
            long totalSynced = 0;
            long totalFailed = 0;
            long deletedCount = 0;
            String failMessage = null;
            Map<Long, EsFullSyncRoundService.CategoryCounter> merged = new HashMap<>();
            for (CompletableFuture<SegmentResult> f : futures) {
                SegmentResult r;
                try {
                    r = f.get();
                } catch (Exception e) {
                    failed = true;
                    continue;
                }
                totalSynced += r.synced;
                totalFailed += r.failed;
                deletedCount += r.deleted;
                mergeCounters(merged, r.counters);
                if (r.stopped) {
                    stopped = true;
                }
                if (r.failedOutcome) {
                    failed = true;
                    if (r.message != null) {
                        failMessage = r.message;
                    }
                }
            }
            long endLastId = minCursor();

            // 自然跑完：清理进度文件，下一轮从零开始
            if (!stopped && !failed) {
                clearProgress();
                log.info("[es-full-sync] 商品同步到ES完成，本次同步 {} 条", totalSynced);
                return FullSyncResult.builder()
                        .code(200).message("共同步 " + totalSynced + " 条商品")
                        .outcome(OUTCOME_COMPLETED).batchId(batchId)
                        .synced(totalSynced).failed(totalFailed).deletedCount(deletedCount)
                        .categoryCount(categoryFuture.getNow(0L))
                        .startLastId(minId).endLastId(endLastId)
                        .counters(merged).build();
            }

            // 中断 / 失败：保留进度文件，可再次触发续跑
            saveProgressFile();
            if (failed) {
                log.error("[es-full-sync] 全量同步失败，进度已保存，可再次触发继续同步");
                return FullSyncResult.builder()
                        .code(500).message(failMessage == null ? "同步中断" : failMessage)
                        .outcome(OUTCOME_FAILED).batchId(batchId)
                        .synced(totalSynced).failed(totalFailed).deletedCount(deletedCount)
                        .categoryCount(categoryFuture.getNow(0L))
                        .startLastId(minId).endLastId(endLastId)
                        .counters(merged).build();
            }
            String message = failMessage != null ? failMessage
                    : "已中断，本次同步 " + totalSynced + " 条，进度已保存可续跑";
            log.info("[es-full-sync] 本轮结束（{}），本次同步 {} 条，进度已保存", message, totalSynced);
            return FullSyncResult.builder()
                    .code(200).message(message)
                    .outcome(OUTCOME_STOPPED).batchId(batchId)
                    .synced(totalSynced).failed(totalFailed).deletedCount(deletedCount)
                    .categoryCount(categoryFuture.getNow(0L))
                    .startLastId(minId).endLastId(endLastId)
                    .counters(merged).build();
        } catch (Exception e) {
            saveProgressFile();
            if (userStopRequested) {
                // 用户已请求停止：兜底异常不改判为失败，按「已停止」收尾
                log.warn("[es-full-sync] 本轮同步因用户主动停止而中断，已保存进度", e);
                return FullSyncResult.builder()
                        .code(200).message("已中断，进度已保存可续跑")
                        .outcome(OUTCOME_STOPPED).batchId(currentBatchId).build();
            }
            log.error("[es-full-sync] 同步商品到ES失败，已保存进度，可再次触发继续同步", e);
            return FullSyncResult.builder()
                    .code(500).message("同步失败: " + e.getMessage())
                    .outcome(OUTCOME_FAILED).batchId(currentBatchId).build();
        } finally {
            running = false;
            stopRequested = false;
            userStopRequested = false;
            executing.set(false);
            fullSyncLock.release();
        }
    }

    /**
     * 同步商品分类到 ES（千级小表，一次全量）。
     *
     * <p>原 {@code ProductEsSyncListener} 在分类同步失败时直接抛出、中断整轮同步；
     * 这里改为记录错误后继续同步商品 —— 分类索引缺失只影响分类检索，
     * 不值得让百万级商品同步整轮失败。</p>
     *
     * @return 同步成功的分类数
     */
    private long syncCategories() {
        if (!elasticsearchConfig.isCategoryEnabled()) {
            log.info("[es-full-sync] 分类索引开关已关闭，跳过分类同步");
            return 0;
        }
        try {
            LambdaQueryWrapper<ProductCategory> wrapper = new LambdaQueryWrapper<>();
            wrapper.orderByAsc(ProductCategory::getId);
            List<ProductCategory> categories = categoryMapper.selectList(wrapper);
            if (categories.isEmpty()) {
                log.info("[es-full-sync] 数据库中没有商品分类，跳过分类同步");
                return 0;
            }
            categoryEsService.syncCategories(categories);
            log.info("[es-full-sync] 商品分类同步到ES完成，共同步 {} 条", categories.size());
            return categories.size();
        } catch (Exception e) {
            log.error("[es-full-sync] 同步商品分类到ES失败，继续同步商品", e);
            return 0;
        }
    }

    // ==================== 本轮分类计数 ====================

    private void countSuccess(Map<Long, EsFullSyncRoundService.CategoryCounter> counters, Product product) {
        counter(counters, categoryKeyOf(product)).addSuccess(isDeleted(product));
    }

    /** 整批失败：整批商品计入失败（连接异常 / bulk 报告整批失败，此时拿不到具体失败ID） */
    private void countFailed(Map<Long, EsFullSyncRoundService.CategoryCounter> counters, List<Product> batch) {
        if (batch.isEmpty()) {
            return;
        }
        Map<Long, Integer> grouped = new LinkedHashMap<>();
        for (Product product : batch) {
            grouped.merge(categoryKeyOf(product), 1, Integer::sum);
        }
        for (Map.Entry<Long, Integer> entry : grouped.entrySet()) {
            counter(counters, entry.getKey()).addFailed(entry.getValue());
        }
    }

    /**
     * 按失败ID集合把本批中的失败商品计入分类。
     *
     * <p>用 {@code Set} 判定成员，不用 {@code List.contains} —— 本批最多 100 条但分类分散，
     * Set 直接命中，且语义上就是「这条商品是否失败」。</p>
     */
    private void countFailedByIds(Map<Long, EsFullSyncRoundService.CategoryCounter> counters,
                                  Set<Long> failedIds, List<Product> batch) {
        if (failedIds == null || failedIds.isEmpty() || batch.isEmpty()) {
            return;
        }
        for (Product product : batch) {
            if (!failedIds.contains(product.getId())) {
                continue;
            }
            counter(counters, categoryKeyOf(product)).addFailed(1);
        }
    }

    /**
     * 多分类商品按主 {@code category_id} 计一次 —— 保证各分类求和等于本轮总处理数，
     * 不会出现「同一条商品被多个分类各算一次」导致的总数膨胀。
     */
    private long categoryKeyOf(Product product) {
        Long categoryId = product.getCategoryId();
        return (categoryId == null || categoryId <= 0) ? ProductSyncBatchCategory.UNCATEGORIZED_ID : categoryId;
    }

    private boolean isDeleted(Product product) {
        Integer deleted = product.getDeleted();
        return deleted != null && deleted != 0;
    }

    private EsFullSyncRoundService.CategoryCounter counter(
            Map<Long, EsFullSyncRoundService.CategoryCounter> counters, long categoryId) {
        return counters.computeIfAbsent(categoryId, key -> new EsFullSyncRoundService.CategoryCounter());
    }

    // ==================== 进度 ====================

    /** 当前进度快照（供管理端轮询） */
    public Map<String, Object> progressSnapshot() {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("running", running);
        snapshot.put("synced", progressSynced.get());
        snapshot.put("failed", progressFailed.get());
        snapshot.put("total", progressTotal);
        snapshot.put("lastId", segments == null || segments.isEmpty() ? null : minCursor());
        snapshot.put("segments", segments == null ? 0 : segments.size());
        snapshot.put("batchId", currentBatchId);
        long base = progressSynced.get() + progressFailed.get();
        snapshot.put("percent", progressTotal <= 0 ? 0
                : (int) Math.min(100, Math.round(base * 100.0 / progressTotal)));
        return snapshot;
    }

    // ==================== 进度文件（多段游标） ====================

    /**
     * 落盘多段进度：优先「写临时文件再原子改名」，改名不可用时退回普通覆盖写，
     * 确保进度一定能写成功（否则会退化成「每轮全新重扫」——待处理恒等于总量）。
     */
    private synchronized void saveProgressFile() {
        if (segments == null) {
            return;
        }
        try {
            ProgressData data = new ProgressData();
            data.minId = progressMinId;
            data.maxId = progressMaxId;
            data.segs = new ArrayList<>();
            for (SegmentProgress s : segments) {
                long floor = persistedCursorFloor.getOrDefault(s.lo, Long.MIN_VALUE);
                if (s.cursor < floor) {
                    // 兜底：任何路径想把游标写回退，一律按下限保留并告警（否则进度会被清零）
                    log.warn("[es-full-sync] 段[{}] 游标拟回退（{} → {}），已按下限 {} 保留，避免进度丢失",
                            s.lo, floor, s.cursor, floor);
                }
                long cursor = Math.max(s.cursor, floor);
                data.segs.add(Arrays.asList(s.lo, s.hi == null ? -1L : s.hi, cursor));
                persistedCursorFloor.put(s.lo, cursor);
            }
            // 记住最近一次成功写出的快照：文件临时不可读时用它兜底
            lastProgressData = data;
            byte[] bytes = PROGRESS_MAPPER.writeValueAsString(data).getBytes(StandardCharsets.UTF_8);
            Path path = Paths.get(PROGRESS_FILE);
            Path tmp = Paths.get(PROGRESS_FILE + ".tmp");
            boolean done = false;
            try {
                Files.write(tmp, bytes);
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                done = true;
            } catch (Exception moveEx) {
                log.warn("[es-full-sync] 原子改名进度文件失败，改用普通覆盖写: {}", moveEx.toString());
            }
            if (!done) {
                Files.write(path, bytes);
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignore) {
                    // 临时文件残留不影响读取（读取只看正式文件名）
                }
            }
        } catch (Exception e) {
            log.error("[es-full-sync] 保存分段进度失败，本轮未能记录续跑进度（下轮可能重新全量扫描）", e);
        }
    }

    /** 读取 v2 多段进度；非 v2 / 损坏 / 不存在均返回 null（走 fresh 逻辑） */
    private ProgressData loadProgressV2() {
        try {
            Path p = Paths.get(PROGRESS_FILE);
            if (!Files.exists(p)) {
                return null;
            }
            String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).trim();
            if (content.isEmpty() || !content.startsWith("{")) {
                return null;
            }
            ProgressData data = PROGRESS_MAPPER.readValue(content, ProgressData.class);
            if (data != null && data.version == 2 && data.segs != null && !data.segs.isEmpty()) {
                return data;
            }
            return null;
        } catch (Exception e) {
            log.warn("[es-full-sync] 读取 v2 分段进度失败，将重新开始", e);
            return null;
        }
    }

    /** 读取旧版单数字进度（过渡用）；非数字格式返回 null */
    private Long loadLegacyCursor() {
        try {
            Path p = Paths.get(PROGRESS_FILE);
            if (!Files.exists(p)) {
                return null;
            }
            String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).trim();
            if (content.isEmpty() || content.startsWith("{")) {
                return null;
            }
            return Long.parseLong(content);
        } catch (Exception e) {
            return null;
        }
    }

    private void clearProgress() {
        try {
            Files.deleteIfExists(Paths.get(PROGRESS_FILE));
            log.info("[es-full-sync] 已清除同步进度文件");
        } catch (IOException e) {
            log.warn("[es-full-sync] 清除同步进度文件失败", e);
        }
    }

    // ==================== 分段并行扫描 ====================

    /** 解析运行时并发段数，并约束在 [1, MAX_FULL_SYNC_CONCURRENCY] */
    private int resolveConcurrency() {
        int c = elasticsearchConfig.getFullSyncConcurrency();
        if (c < 1) {
            c = DEFAULT_FULL_SYNC_CONCURRENCY;
        }
        if (c > MAX_FULL_SYNC_CONCURRENCY) {
            c = MAX_FULL_SYNC_CONCURRENCY;
        }
        return c;
    }

    /**
     * 将 {@code [minId, maxId]} 切成 n 段。最后一段无上限（hi=null），
     * 兜底捕获续跑期间新插入的商品（自增主键只增不减，新 ID 必 ≥ 当前 maxId）。
     */
    private List<SegmentProgress> partition(long from, long to, int n) {
        List<SegmentProgress> segs = new ArrayList<>();
        if (to < from) {
            // 续跑基准已越过当前最大 ID（多为历史商品被删除）：单段扫描即可，自然无数据
            segs.add(new SegmentProgress(from, null));
            return segs;
        }
        long total = to - from + 1;
        // 段数不超过区间宽度，避免产生 lo>hi 的空段（小表/空表场景）
        int actualN = (int) Math.max(1, Math.min(n, total));
        long step = Math.max(1, total / actualN);
        long lo = from;
        for (int k = 0; k < actualN; k++) {
            boolean last = (k == actualN - 1);
            Long hi = last ? null : Math.min(lo + step - 1, to);
            segs.add(new SegmentProgress(lo, hi));
            if (last) {
                break;
            }
            lo = hi + 1;
        }
        return segs;
    }

    /**
     * 续跑重算每段的起点 safeStart。
     *
     * <p>以「本段自己的首个未同步 ID」(cursor+1) 为基准，再与所有「与本段有交集的旧段」
     * 的首个未同步 ID 取最小值：既保证不漏商品，又不会把起点错误地拉回段首。</p>
     */
    private void recomputeSafeStart(List<SegmentProgress> segs) {
        // 先快照各段的「读入游标」：本方法会把 cursor 改写成 safeStart-1，
        // 若边遍历边就地读写同一集合，结果会随遍历顺序被污染，故先快照再算。
        long[] cursorSnapshot = new long[segs.size()];
        for (int i = 0; i < segs.size(); i++) {
            cursorSnapshot[i] = segs.get(i).cursor;
        }
        for (int i = 0; i < segs.size(); i++) {
            SegmentProgress ns = segs.get(i);
            long a = ns.lo;
            Long b = ns.hi;
            // 【关键修正】起点初值取「本段自己的首个未同步 ID」(cursor+1)，而不是段下界 lo。
            // 原实现初值取 lo、且下面只做 min（只取更小的值），而"首个未同步 ID"必然 >= lo，
            // 所以结果恒等于 lo —— 无论跑到哪，续跑永远从段首开始。
            // 这正是"每次重开都回到 121110 / 待处理恒等于总量"的根因。
            long safeStart = Math.max(a, cursorSnapshot[i] + 1);
            for (int j = 0; j < segs.size(); j++) {
                SegmentProgress os = segs.get(j);
                long oLo = os.lo;
                Long oHi = os.hi;
                long oCursor = cursorSnapshot[j];
                long l = Math.max(a, oLo);
                // 交集上界（null = 无上界）：b / oHi 各自可能无界，需正确取交集上界。
                // 不能简单地"任一为 null 就当整体无界"，否则当旧段整体位于本段之下
                // （oHi < a，交集为空）时会被误判成有交集。
                Long r;
                if (b == null && oHi == null) {
                    r = null;
                } else if (b == null) {
                    r = oHi;
                } else if (oHi == null) {
                    r = b;
                } else {
                    r = Math.min(b, oHi);
                }
                // 区间无交集（旧段整体在本段之下）：不参与本段 safeStart。
                // 否则下面 oCursor < l 分支会把起点错误拉回本段段首，
                // 使续跑几乎从头重扫、待处理数≈总数。
                if (r != null && r < l) {
                    continue;
                }
                long firstUndone;
                if (oCursor >= l) {
                    firstUndone = (r == null) ? (oCursor + 1) : Math.min(oCursor + 1, r + 1);
                } else {
                    firstUndone = l;
                }
                if (firstUndone < safeStart) {
                    safeStart = firstUndone;
                }
            }
            ns.start = safeStart;
            ns.cursor = safeStart - 1;
        }
    }

    /** 进度分母：各段剩余（start, hi] 计数之和（段间不重叠，可加） */
    private long computeRemaining(List<SegmentProgress> segs) {
        long total = 0;
        for (SegmentProgress s : segs) {
            total += productMapper.countAllIncludeDeletedRange(s.start, s.hi);
        }
        return total;
    }

    private List<SegmentProgress> toSegments(ProgressData data) {
        List<SegmentProgress> list = new ArrayList<>();
        for (List<Long> row : data.segs) {
            long lo = row.get(0);
            Long hi = row.get(1) < 0 ? null : row.get(1);
            SegmentProgress s = new SegmentProgress(lo, hi);
            s.cursor = row.get(2);
            list.add(s);
        }
        return list;
    }

    /** 将各段局部计数并入全局结果（段间无共享，线程安全） */
    private void mergeCounters(Map<Long, EsFullSyncRoundService.CategoryCounter> merged,
                               Map<Long, EsFullSyncRoundService.CategoryCounter> local) {
        for (Map.Entry<Long, EsFullSyncRoundService.CategoryCounter> e : local.entrySet()) {
            counter(merged, e.getKey()).merge(e.getValue());
        }
    }

    /** 所有段游标的最小值 = 已保证同步到的连续前沿（供进度展示与 endLastId） */
    private long minCursor() {
        if (segments == null || segments.isEmpty()) {
            return 0L;
        }
        long min = Long.MAX_VALUE;
        for (SegmentProgress s : segments) {
            if (s.cursor < min) {
                min = s.cursor;
            }
        }
        return min == Long.MAX_VALUE ? 0L : min;
    }

    /**
     * 单段扫描：与单线程循环体一致的「取数 → 切片 → bulk」，在分段并行池线程上运行。
     * 失败 / 中断均就地消化为 {@link SegmentResult}，future 绝不抛异常。
     */
    private SegmentResult runSegment(SegmentProgress seg, Long batchId) {
        long segSynced = 0;
        long segFailed = 0;
        long segDeleted = 0;
        Map<Long, EsFullSyncRoundService.CategoryCounter> counters = new HashMap<>();
        int consecutiveErrors = 0;
        boolean stopped = false;
        boolean failedOutcome = false;
        String message = null;
        long cursor = seg.start - 1;

        try {
            outer:
            while (true) {
                if (stopRequested) {
                    stopped = true;
                    break;
                }
                if (!elasticsearchConfig.isProductEnabled()) {
                    stopped = true;
                    message = SWITCH_OFF_MESSAGE;
                    break;
                }
                List<Product> products = productMapper.selectAllIncludeDeletedRange(cursor, seg.hi, BATCH_SIZE);
                if (products.isEmpty()) {
                    break;
                }
                for (int i = 0; i < products.size(); i += SYNC_BATCH_SIZE) {
                    if (stopRequested) {
                        stopped = true;
                        break outer;
                    }
                    if (!elasticsearchConfig.isProductEnabled()) {
                        stopped = true;
                        message = SWITCH_OFF_MESSAGE;
                        break outer;
                    }
                    List<Product> batch = products.subList(i, Math.min(i + SYNC_BATCH_SIZE, products.size()));
                    int batchSize = batch.size();
                    Long batchLastId = batch.get(batchSize - 1).getId();

                    // 整批异常就地重试：抛异常时本批未写入、未计数、游标未推进，退避后重试即可补回；
                    // 连续 MAX_CONSECUTIVE_ERRORS 次仍失败判定 ES 不可用：整批计失败，置位 stopRequested
                    // 使所有段整体停轮，游标停在当前成功位，该批下次续跑原样重试（不会被永久跳过）。
                    // 部分失败不抛，走下方正常分支按真实结果计数（与单线程语义一致）。
                    ProductEsService.SyncResult result = null;
                    while (true) {
                        try {
                            result = productEsService.syncProductsWithResult(batch);
                            break;
                        } catch (Exception e) {
                            consecutiveErrors++;
                            log.error("[es-full-sync] 分段同步批次失败（第{}次连续错误），段[{}], 批大小={}, ID范围=[{}, {}]",
                                    consecutiveErrors, seg.lo, batchSize, batch.get(0).getId(), batchLastId, e);
                            // 用户主动停止优先：即便此刻恰逢错误累积 / 查询超时，也按「已停止」结束，不改判为失败
                            if (userStopRequested) {
                                stopped = true;
                                break outer;
                            }
                            if (consecutiveErrors >= MAX_CONSECUTIVE_ERRORS) {
                                log.error("[es-full-sync] 分段连续错误达上限({})，停止同步", MAX_CONSECUTIVE_ERRORS);
                                countFailed(counters, batch);
                                segFailed += batchSize;
                                failedOutcome = true;
                                message = "同步中断: 连续错误次数过多，已保存进度，可再次触发继续同步";
                                stopRequested = true;
                                break outer;
                            }
                            if (stopRequested) {
                                stopped = true;
                                break outer;
                            }
                            if (!elasticsearchConfig.isProductEnabled()) {
                                stopped = true;
                                message = SWITCH_OFF_MESSAGE;
                                break outer;
                            }
                            sleepQuietly(SYNC_RETRY_BACKOFF_MILLIS);
                        }
                    }
                    if (result == null) {
                        stopped = true;
                        break outer;
                    }
                    // 前置检查通过之后开关才被关掉的竞态：这批既没写进 ES，也不能算「已处理」，
                    // 必须不推进进度，否则这批商品会被永久跳过
                    if (result.isDisabled()) {
                        stopped = true;
                        message = SWITCH_OFF_MESSAGE;
                        break outer;
                    }

                    Set<Long> failedIds = result.getFailedIds();
                    segSynced += result.getIndexed();
                    segFailed += result.getFailed();
                    for (Product product : batch) {
                        if (failedIds.contains(product.getId())) {
                            continue;
                        }
                        countSuccess(counters, product);
                        if (isDeleted(product)) {
                            segDeleted++;
                        }
                    }
                    countFailedByIds(counters, failedIds, batch);
                    consecutiveErrors = 0;
                    cursor = batchLastId;
                    seg.cursor = cursor;
                    onBatchDone(result.getIndexed(), result.getFailed());
                }
                if (stopped) {
                    break;
                }
                if (products.size() < BATCH_SIZE) {
                    break;
                }
            }
        } catch (Throwable t) {
            if (userStopRequested) {
                // 用户已请求停止：并发异常不改判为失败（异常细节仅记日志，如 SQL 超时是停止期间的连带现象）
                log.warn("[es-full-sync] 分段同步因用户主动停止而中断，段[{}]", seg.lo, t);
                stopped = true;
            } else {
                log.error("[es-full-sync] 分段同步异常，段[{}]", seg.lo, t);
                failedOutcome = true;
                message = "分段同步异常: " + t.getMessage();
            }
        }
        seg.cursor = cursor;
        return new SegmentResult(segSynced, segFailed, segDeleted, counters, stopped, failedOutcome, message, seg.start);
    }

    /**
     * 每小批次后刷新聚合进度，并按 {@link #PROGRESS_PERSIST_STEP} 节流地把进度写库 + 写多段进度文件。
     */
    private void onBatchDone(long batchSynced, long batchFailed) {
        progressSynced.addAndGet(batchSynced);
        progressFailed.addAndGet(batchFailed);
        long done = progressSynced.get() + progressFailed.get();
        long prev = lastPersistedProgress.get();
        if (done - prev >= PROGRESS_PERSIST_STEP) {
            if (lastPersistedProgress.compareAndSet(prev, done)) {
                if (currentBatchId != null) {
                    roundService.updateProgress(currentBatchId, progressSynced.get(), progressFailed.get());
                }
                saveProgressFile();
                log.info("[es-full-sync] 已处理 {} 条（成功 {} / 失败 {}），分段数: {}",
                        done, progressSynced.get(), progressFailed.get(),
                        segments == null ? 0 : segments.size());
            }
        }
    }

    // ==================== 分段 / 进度数据结构 ====================

    /** 单段扫描进度：lo/hi 为固定区间边界；start 为本轮扫描起点；cursor 为已同步到的最大 ID */
    private static class SegmentProgress {
        final long lo;
        final Long hi; // null = 无上限，兜底捕获续跑期间新插入的商品
        volatile long start;  // 本轮扫描起点（含）
        volatile long cursor; // 已同步到的最大 ID（start-1 表示尚未开始）

        SegmentProgress(long lo, Long hi) {
            this.lo = lo;
            this.hi = hi;
            this.start = lo;
            this.cursor = lo - 1;
        }
    }

    /** 单段执行结果 */
    private static class SegmentResult {
        final long synced;
        final long failed;
        final long deleted;
        final Map<Long, EsFullSyncRoundService.CategoryCounter> counters;
        final boolean stopped;
        final boolean failedOutcome;
        final String message;
        final long start;

        SegmentResult(long synced, long failed, long deleted,
                      Map<Long, EsFullSyncRoundService.CategoryCounter> counters,
                      boolean stopped, boolean failedOutcome, String message, long start) {
            this.synced = synced;
            this.failed = failed;
            this.deleted = deleted;
            this.counters = counters;
            this.stopped = stopped;
            this.failedOutcome = failedOutcome;
            this.message = message;
            this.start = start;
        }
    }

    /** 进度文件格式（v2）：多段游标 */
    private static class ProgressData {
        public int version = 2;
        public Long minId;
        public Long maxId;
        public List<List<Long>> segs; // 每行 [lo, hi(<0 表示无上限), cursor]
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 全量同步结果：code 200 成功 / 405 开关关闭 / 423 锁占用 / 500 失败 */
    public static class FullSyncResult {

        private final int code;
        private final String message;
        private final long synced;
        private final long failed;
        private final long deletedCount;
        private final long categoryCount;
        private final String outcome;
        private final Long batchId;
        private final Long startLastId;
        private final Long endLastId;
        private final Map<Long, EsFullSyncRoundService.CategoryCounter> categoryCounters;

        private FullSyncResult(Builder builder) {
            this.code = builder.code;
            this.message = builder.message;
            this.synced = builder.synced;
            this.failed = builder.failed;
            this.deletedCount = builder.deletedCount;
            this.categoryCount = builder.categoryCount;
            this.outcome = builder.outcome;
            this.batchId = builder.batchId;
            this.startLastId = builder.startLastId;
            this.endLastId = builder.endLastId;
            this.categoryCounters = builder.categoryCounters;
        }

        public static Builder builder() {
            return new Builder();
        }

        public int getCode() {
            return code;
        }

        public String getMessage() {
            return message;
        }

        public long getSynced() {
            return synced;
        }

        public long getFailed() {
            return failed;
        }

        public long getDeletedCount() {
            return deletedCount;
        }

        public long getCategoryCount() {
            return categoryCount;
        }

        public String getOutcome() {
            return outcome;
        }

        public Long getBatchId() {
            return batchId;
        }

        public Long getStartLastId() {
            return startLastId;
        }

        public Long getEndLastId() {
            return endLastId;
        }

        public Map<Long, EsFullSyncRoundService.CategoryCounter> getCategoryCounters() {
            return categoryCounters;
        }

        /** 本轮未归类商品数（分类明细里以 ID=0 的行呈现） */
        public long getUncategorized() {
            if (categoryCounters == null) {
                return 0L;
            }
            EsFullSyncRoundService.CategoryCounter counter =
                    categoryCounters.get(ProductSyncBatchCategory.UNCATEGORIZED_ID);
            return counter == null ? 0L : counter.getTotal();
        }

        public static class Builder {
            private int code = 200;
            private String message = "";
            private long synced;
            private long failed;
            private long deletedCount;
            private long categoryCount;
            private String outcome = OUTCOME_COMPLETED;
            private Long batchId;
            private Long startLastId;
            private Long endLastId;
            private Map<Long, EsFullSyncRoundService.CategoryCounter> categoryCounters;

            public Builder code(int code) {
                this.code = code;
                return this;
            }

            public Builder message(String message) {
                this.message = message;
                return this;
            }

            public Builder synced(long synced) {
                this.synced = synced;
                return this;
            }

            public Builder failed(long failed) {
                this.failed = failed;
                return this;
            }

            public Builder deletedCount(long deletedCount) {
                this.deletedCount = deletedCount;
                return this;
            }

            public Builder categoryCount(long categoryCount) {
                this.categoryCount = categoryCount;
                return this;
            }

            public Builder outcome(String outcome) {
                this.outcome = outcome;
                return this;
            }

            public Builder batchId(Long batchId) {
                this.batchId = batchId;
                return this;
            }

            public Builder startLastId(Long startLastId) {
                this.startLastId = startLastId;
                return this;
            }

            public Builder endLastId(Long endLastId) {
                this.endLastId = endLastId;
                return this;
            }

            public Builder counters(Map<Long, EsFullSyncRoundService.CategoryCounter> counters) {
                this.categoryCounters = counters;
                return this;
            }

            public FullSyncResult build() {
                if (this.categoryCounters == null) {
                    this.categoryCounters = new HashMap<>();
                }
                return new FullSyncResult(this);
            }
        }
    }
}
