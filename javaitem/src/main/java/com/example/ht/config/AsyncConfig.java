package com.example.ht.config;

import com.example.ht.canal.CanalEsSyncMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig {

    /** 全量同步分段并行池容量上限，须不小于 EsFullSyncRunner 的 MAX_FULL_SYNC_CONCURRENCY */
    private static final int MAX_FULL_SYNC_SEGMENTS = 8;

    @Bean("taskExecutor")
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("Async-Inbox-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * Canal → ES 同步专用执行器（{@code canalEsExecutor}）。
     *
     * <p>与共享 {@code taskExecutor} 隔离：避免与其它 {@code @Async} 业务任务争抢线程；
     * 同时避免共享池的 CallerRunsPolicy 在满载时把任务回退到调用线程（canal 消费线程）
     * 同步执行、再次阻塞 binlog 消费。</p>
     *
     * <p>参数按 ES 写入能力调整：corePoolSize 48、maxPoolSize 816、队列 5000。
     * 拒绝时不再静默丢弃，而是记录拒绝 metric 并抛异常；调用方（Canal handler）捕获后
     * 将事件转入死信队列，由定时任务重试/全量同步接口兜底。</p>
     */
    @Bean("canalEsExecutor")
    public ThreadPoolTaskExecutor canalEsExecutor(@Lazy CanalEsSyncMetrics metrics) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(48);
        executor.setMaxPoolSize(816);
        executor.setQueueCapacity(5000);
        executor.setThreadNamePrefix("Canal-ES-");
        executor.setRejectedExecutionHandler((r, poolExecutor) -> {
            metrics.recordRejected();
            log.error("[Canal] Canal-ES 执行器队列已满，事件被拒绝，将由调用方转入死信队列重试");
            throw new java.util.concurrent.RejectedExecutionException("Canal-ES 执行器队列已满");
        });
        executor.initialize();
        return executor;
    }

    @Bean("vectorIndexExecutor")
    public Executor vectorIndexExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("Vector-Index-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * SWR 缓存后台刷新专用执行器（{@code swrRefreshExecutor}）。
     *
     * <p>与 {@code taskExecutor} 的 CallerRunsPolicy 不同：SWR 刷新任务较重（buildHomeDTO 含 DB 查询），
     * 若采用回落策略会把刷新任务塞给请求线程同步执行，拖慢缓存命中请求。
     * 本执行器：核心/最大各 2 线程 + 队列 50，满载时 {@link ThreadPoolExecutor.DiscardPolicy} 丢弃多余
     * 刷新请求（缓存保留旧值，30s 后再次刷新兜底），保证请求线程永远不被刷新任务阻塞。</p>
     */
    @Bean("swrRefreshExecutor")
    public Executor swrRefreshExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("SWR-Refresh-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * ES 全量同步专用执行器（{@code asyncExecutor}）。
     *
     * <p>用于应用启动时在后台异步执行 ES 全量同步任务，避免阻塞 ApplicationReadyEvent。
     * 单线程执行，确保同步任务串行化，避免多个同步任务并发执行导致数据不一致。
     * 队列容量设为 1，同一时间只允许一个同步任务等待执行。
     * 满载时使用 DiscardPolicy 丢弃新任务（避免重复触发）。</p>
     */
    /**
     * 商品列表 ES 查询专用执行器（{@code productEsQueryExecutor}）。
     *
     * <p>关注商品列表（getProductslistWithEs 轮询模式）会对每个关注人单独发起一次 ES 查询
     * （最多 ROUND_ROBIN_MAX_USERS=50 次）。串行执行时接口延迟随关注人数线性增长，
     * 这里将相互独立的 per-user 查询并行化，显著降低接口延迟。</p>
     *
     * <p>与 canal 同步、异步业务任务隔离，避免互相争抢；满载时 CallerRunsPolicy
     * 回退到请求线程执行，保证不丢查询。</p>
     */
    @Bean("productEsQueryExecutor")
    public Executor productEsQueryExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(128);
        executor.setThreadNamePrefix("Product-ES-Query-");
        executor.setKeepAliveSeconds(60);
        executor.setAllowCoreThreadTimeOut(true);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    @Bean("asyncExecutor")
    public Executor asyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setThreadNamePrefix("ES-Full-Sync-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * ES 分类同步专用执行器（{@code categorySyncExecutor}）。
     *
     * <p>分类（6900+ 条）与商品写入的是<b>不同索引</b>，互不依赖。
     * 把它从商品全量同步的主流程中剥离到这个独立单线程池，避免分类写入耗时（20 秒以上）
     * 阻塞商品同步进度 —— 否则每轮开启后要空等 20 多秒才看到商品条数增长。</p>
     *
     * <p>分类同步失败不影响商品同步（调用方已独立 catch）。</p>
     */
    @Bean("categorySyncExecutor")
    public Executor categorySyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setThreadNamePrefix("ES-Category-Sync-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * ES 全量同步分段并行执行器（{@code fullSyncSegmentExecutor}）。
     *
     * <p>商品 ID 区间被切成 N 段，每段交给本池一个线程扫描写入 ES，从而把单线程顺序扫描改为并行，
     * 显著缩短百万级商品的同步耗时。核心/最大线程固定为 {@link #MAX_FULL_SYNC_SEGMENTS}（8），
     * 队列容量为 0 + CallerRunsPolicy：N 段（≤8）全部落到独立线程，不会堆积；极端情况下若线程占满，
     * 提交方（协调线程）就地执行，不会丢任务。</p>
     *
     * <p>与 {@code asyncExecutor}（协调）、{@code categorySyncExecutor}（分类）隔离，互不争抢线程。
     * 并行度（N）由 es-collect 配置下发到 {@code ElasticsearchConfig.fullSyncConcurrency}，
     * 本池容量只需不小于其上限即可，故固定为 8。</p>
     */
    @Bean("fullSyncSegmentExecutor")
    public Executor fullSyncSegmentExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(MAX_FULL_SYNC_SEGMENTS);
        executor.setMaxPoolSize(MAX_FULL_SYNC_SEGMENTS);
        executor.setQueueCapacity(0);
        executor.setThreadNamePrefix("ES-Full-Sync-Seg-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * 管理端搜图统计专用执行器（{@code imageSearchStatsExecutor}）。
     *
     * <p>【2026-10-31 新增｜管理端 image-search-service 页面很慢】</p>
     *
     * <p>两个用途：</p>
     * <ol>
     *   <li><b>SWR 后台重建</b>：{@code ImageSearchStatsSwrCache} 用它执行"过期的统计在后台重新拉一次"，
     *       主请求线程立即返回旧值。</li>
     *   <li><b>并行预取</b>：概览接口除了 Python {@code /stats/overview}（实测 5.8~7.3s），
     *       在 Python 镜像未返回 Qdrant 字段时还要补一次 {@code /stats/canonical}（0.7s）。
     *       这两次请求互不依赖，用本池并行执行，省掉串行叠加的 0.7s。</li>
     * </ol>
     *
     * <p>为什么单独开池：这两个动作都是"数秒级"的外部调用，塞进 {@code swrRefreshExecutor}
     * （2 线程 + DiscardPolicy）会与店铺首页刷新互相挤占，被丢弃时表现为"缓存永远不更新"。
     * 本池核心/最大各 2 线程、队列 32，满载时 CallerRunsPolicy 就地执行（不丢任务）。</p>
     */
    @Bean("imageSearchStatsExecutor")
    public Executor imageSearchStatsExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(32);
        executor.setThreadNamePrefix("ImageSearch-Stats-");
        executor.setKeepAliveSeconds(60);
        executor.setAllowCoreThreadTimeOut(true);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }
}
