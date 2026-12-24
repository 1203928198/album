package com.example.ht.shopstat.service;

import com.example.ht.shopstat.dto.ShopStatDTO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ShopStatService {
    ShopStatDTO getByShopId(Long shopId);
    ShopStatDTO getByUserId(Long userId);
    ShopStatDTO getByShopLink(String shopLink);

    /**
     * 店铺「商品总数」（统一口径）：优先取 ES 商品索引 {@code products} 的实测计数
     * （{@code createUserId + deleted=0}，含下架），与「店铺统计」页「全部数量」同源、时效好；
     * ES 不可用时回落 {@code shop_stat_view} 预聚合 {@code product_total}。
     *
     * @param userId 店主 userId
     * @return 商品总数；userId 为空返回 0
     */
    long getShopProductTotal(Long userId);

    void applyProductDeltaByUserId(Long userId, long productDelta, long onSaleDelta,
                                   Long dynamicProductId, boolean dynamicActive);
    void applyProductBatchDeltaByUserId(Long userId, long productDelta, long onSaleDelta,
                                        Collection<Long> dynamicProductIds, boolean dynamicActive);
    void incrementPopularityByUserId(Long userId);
    void updatePopularityBaseByUserId(Long userId, long popularityBase);
    void refreshPopularityBases();

    void syncAllToRedis();
    /** 全量同步 shop_stat 到 shop_stat_view ES 索引（启动预热 + 每日兜底用）。 */
    void syncAllShopStatView();
    /**
     * 将单个店铺标记为待同步；若当前处于数据库事务中，会在提交后再写入增量队列。
     * 同一店铺在 Redis Set 中自动去重。
     */
    void queueShopStatViewSync(Long shopId);
    /** 按店主用户标记 shop_stat_view 增量同步（关注数等非 shop_stat 变更使用）。 */
    void queueShopStatViewSyncByUserId(Long userId);

    /**
     * 按 userId 立即（异步）刷新 shop_stat_view ES 文档。
     *
     * <p>用于关注/取关等需要秒级生效的场景：内部带 Redis 去抖，失败或线程池拒绝时
     * 自动回落 Redis 脏集合并由 5 秒轮询重试。调用方无需关心异常。</p>
     *
     * @param userId 店主 userId（即 shop_stat_view 文档 _id）
     */
    void refreshShopStatViewByUserId(Long userId);

    /**
     * 按 shopId 立即（异步）刷新 shop_stat_view ES 文档。
     *
     * <p>用于 shop_stat 表 Canal binlog 链路：binlog 行只带 {@code shop_id}，由本方法在异步线程内
     * 完成 {@code shopId → userId} 解析、shop_stat 行回查、粉丝数现算与 ES upsert，避免阻塞
     * canal 消费线程。行为（去抖 key 统一用 userId / 失败回落脏集合 / 日志语义）与
     * {@link #refreshShopStatViewByUserId(Long)} 完全一致。</p>
     *
     * @param shopId 店铺 ID（shop_stat 主键）
     */
    void refreshShopStatViewByShopId(Long shopId);

    /** 将全部店铺分批放入 ES 增量队列（每日动态清零等全局变更使用）。 */
    void queueAllShopStatViewSync();
    /** 消费一批待同步店铺并写入 ES；失败项会重新入队重试。 */
    int syncPendingShopStatViews();

    /**
     * 按 userId 标记店铺统计待精确重建（Redis Set 自动去重）。
     *
     * <p>用于 sys_product 变更的<b>外部写入兜底</b>：外部商品同步进程 / 直接 SQL 写库不会发
     * 统计事件，由 sys_product 的 Canal 链路只调用本方法入队，再由定时任务按 userId 去重后
     * 调用 {@link #rebuildByUserId(Long)} 精确重建，避免逐条 binlog 触发重建压库。</p>
     */
    void queueShopStatRebuildByUserId(Long userId);

    /**
     * 取出一批待重建的店主 userId（Set 去重后逐个 pop，最多 {@code max} 个）。
     *
     * <p>与 {@link #syncPendingShopStatViews()} 同一模式：调用方（定时任务）逐个调用
     * {@link #rebuildByUserId(Long)}，失败回队重试；本方法不直接重建，保证 rebuildByUserId
     * 的事务代理生效（避免同类自调用丢失 {@code @Transactional}）。</p>
     */
    List<Long> popPendingShopStatRebuildUserIds(int max);
    /**
     * 新商家初始化：异步写入 ES 默认统计文档（需求：新商家由异步任务初始化，不靠用户访问生成）。
     * 已存在文档则跳过；调用方（店铺创建）在事务提交后异步调用。
     */
    void initShopStatForNewShop(Long userId, Long shopId);
    void resetDailyDynamic();
    void rebuildByUserId(Long userId);
    void rebuildAll();

    /**
     * 分层 DB 对账（小时增量校验 + 每日兜底全量），只读从库，绝不在主库扫描商品大表。
     *
     * <p>基准来源：
     * <ul>
     *   <li>{@code onlyRecentHour=true}（小时校验）：取最近 1 小时发生变更的店铺
     *       （shop_stat.sync_time 落在窗口内，主库小表单行），逐店从从库 sys_product
     *       索引读真实计数比对，不一致投递重建 MQ；</li>
     *   <li>{@code onlyRecentHour=false}（每日兜底）：对比 shop_stat 与从库预聚合小表
     *       {@code product_user_summary}（由聚合任务在从库 GROUP BY 产出），发现漂移
     *       批量投递重建 MQ。</li>
     * </ul>
     * 漂移店铺统一投递重建 MQ（独立队列消费限流 + DLQ），由消费端执行
     * {@link #rebuildByUserId(Long)}；单次上限 {@code MAX_DIVERGE_REBUILD_PER_RUN}，
     * 超限分轮消化。MQ 不可用时降级直跑（低频兜底）。从库未配置时整体跳过。</p>
     */
    void reconcileDrift(boolean onlyRecentHour);

    /**
     * 记录一次店铺访问（请求路径只写 Redis + 投递 MQ，不落 DB）。
     *
     * <p>人气计数走 Redis 原子自增（按店铺维度 key），异步由定时任务刷入统计小表；
     * 访问明细经 RabbitMQ 批量消费降频落库。店铺不存在时静默忽略。</p>
     */
    void recordShopVisit(Long visitorUserId, Long shopUserId, String pageUrl,
                         String referrerUrl, String deviceType, String userAgent, String ipAddress);

    /**
     * 把 Redis 中待刷新的店铺人气增量批量合并进 shop_stat 小表（单调不减）。
     *
     * <p>通过 GETDEL 原子取走 delta，避免与并发访问/多实例重复计数；取到后
     * {@code popularity = GREATEST(popularity + delta, 0)} 并刷新 Redis 读缓存。</p>
     */
    void flushPendingPopularityDeltas();

    /**
     * 批量取「Redis 中尚未落库的人气增量」（key = {@code shop:stat:popdelta:{shopId}}）。
     *
     * <p>与小程序 {@code /user/shop/visit-count → getByUserId} 的 {@code addPendingPopularity}
     * 同一口径（写后即时可见补偿）；Redis 不可用或该店铺无待落库增量时返回 0，不抛异常。
     * 管理端「用户经营总览」人气列借此与小程序人气口径对齐。</p>
     *
     * @param userIds 店主 userId 集合（内部批量解析 userId→shopId，不按用户循环）
     * @return userId → 待落库增量（仅含有增量且能解析到店铺的用户）
     */
    Map<Long, Long> getPendingPopularityDeltas(Collection<Long> userIds);
}
