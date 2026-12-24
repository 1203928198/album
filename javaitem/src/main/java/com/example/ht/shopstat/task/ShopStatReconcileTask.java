package com.example.ht.shopstat.task;

import com.example.ht.config.RabbitMQConfig;
import com.example.ht.shopstat.event.ShopReconcileMessage;
import com.example.ht.shopstat.service.ShopStatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShopStatReconcileTask {

    private final ShopStatService shopStatService;
    private final RedissonClient redissonClient;
    private final RabbitTemplate rabbitTemplate;

    /** 默认关闭高成本全量重建；常规修复由低成本对账队列完成。 */
    @Value("${shop-stat.daily-rebuild-enabled:false}")
    private boolean dailyRebuildEnabled;

    /** 单轮最多重建的店铺数，避免外部写入批量触发时集中压库。 */
    @Value("${shop-stat.rebuild-batch-size:20}")
    private Integer rebuildBatchSize = 20;

    /** 应用启动完成后仅执行轻量缓存预热；ES 首次全量灌入由管理员在上线后手动触发。 */
    @Async("taskExecutor")
    @EventListener(ApplicationReadyEvent.class)
    public void warmUpAfterStartup() {
        runWithLock("lock:shop-stat:startup-warmup", 0, new Runnable() {
            @Override
            public void run() {
                shopStatService.syncAllToRedis();
            }
        });
    }

    /**
     * 每日兜底全量同步 shop_stat_view ES 索引（与 shop_stat 保持最终一致）。
     *
     * <p>02:20 执行，避开 00:02 每日重置与 03:25/03:30 对账窗口；
     * 仅当 shop-stat-view-sync-enabled=true 时实际执行，否则跳过。</p>
     */
    @Scheduled(cron = "0 20 2 * * ?")
    public void dailyShopStatViewSync() {
        runWithLock("lock:shop-stat:view-daily", 0, new Runnable() {
            @Override
            public void run() {
                shopStatService.syncAllShopStatView();
            }
        });
    }

    /**
     * 每小时用统计表覆盖校验Redis（不扫描商品和访问日志大表），投递对账消息由消费组执行。
     *
     * <p>对账不再由定时任务全量直跑 DB：本方法仅作为生产者投递对账消息到 RabbitMQ，
     * 消费组按可控速率执行（见 ShopStatReconcileConsumer）；MQ 不可用时降级直跑兜底。</p>
     */
    @Scheduled(cron = "0 7 * * * ?")
    public void hourlyRedisReconcile() {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.RECONCILE_EXCHANGE, RabbitMQConfig.RECONCILE_ROUTING_KEY,
                    ShopReconcileMessage.builder()
                            .bizType(ShopReconcileMessage.BIZ_SHOP_STAT_REDIS)
                            .idempotencyKey("shop-stat-redis:"
                                    + LocalDateTime.now().withMinute(0).withSecond(0).withNano(0))
                            .runAt(LocalDateTime.now())
                            .build());
            log.info("已投递统计对账消息");
        } catch (Exception e) {
            // MQ 不可用降级直跑（低频兜底），避免对账缺失
            log.warn("统计对账消息投递失败，降级直跑", e);
            runWithLock("lock:shop-stat:hourly", 50, new Runnable() {
                @Override
                public void run() {
                    shopStatService.syncAllToRedis();
                }
            });
        }
    }

    /** 每日零点重置“今日动态”，实时增量从新的一天重新累计。 */
    @Scheduled(cron = "0 2 0 * * ?")
    public void resetDailyDynamic() {
        runWithLock("lock:shop-stat:daily-reset", 10, new Runnable() {
            @Override
            public void run() {
                shopStatService.resetDailyDynamic();
                // resetDailyDynamic 的事务已提交；将全部店铺交给 ES 增量队列分批刷新，避免日切后长期展示昨日动态数。
                shopStatService.queueAllShopStatViewSync();
            }
        });
    }

    /**
     * 每小时增量 DB 对账：只校验最近 1 小时发生变更的店铺（从库逐店比对），不一致投递重建 MQ。
     *
     * <p>与 {@link #hourlyRedisReconcile()}（缓存覆盖）互补：缓存覆盖保证 Redis↔小表一致，
     * 本校验核对最近活跃店铺的 shop_stat↔从库 sys_product，修正增量事件漏发/重发导致的
     * DB 层漂移。45 分执行，与整点缓存对账错峰。从库未配置时自动跳过。</p>
     */
    @Scheduled(cron = "0 45 * * * ?")
    public void hourlyDriftVerify() {
        runWithLock("lock:shop-stat:hourly-db", 0, new Runnable() {
            @Override
            public void run() {
                shopStatService.reconcileDrift(true);
            }
        });
    }

    /**
     * 每日兜底全量 DB 对账：对比 shop_stat 与从库聚合小表 product_user_summary，漂移批量投递重建 MQ。
     *
     * <p>只读从库，绝不在主库扫描商品大表。03:30 执行，与 00:02 每日重置错峰，
     * 03:25 从库聚合小表已由 ProductUserSummaryTask 重建完成。从库未配置时自动跳过。</p>
     */
    @Scheduled(cron = "0 30 3 * * ?")
    public void dailyDbReconcile() {
        runWithLock("lock:shop-stat:daily-db", 0, new Runnable() {
            @Override
            public void run() {
                shopStatService.reconcileDrift(false);
            }
        });
    }

    /**
     * 每日低峰全量重建 shop_stat 并同步到 ES（不依赖从库）。
     *
     * <p>背景：每日 DB 对账（{@link #dailyDbReconcile}）依赖从库聚合小表，生产若未配置从库
     * 会整体跳过，导致"商品数滞后 / 今日动态未回填"等大店统计错误无法自动恢复（例：一家店
     * sys_product 近 240 万行，动态商品从未回填，dynamic_num 恒为 0）。本任务用主库分批聚合
     * 路径 {@code rebuildAll()} 兜底，与管理员手动触发的全量重建同一条代码路径，保证任何店铺
     * 统计在每日被校正为真实值，重建后立即同步 ES，避免等待次日 02:20。</p>
     *
     * <p>05:00 执行，错开 00:02 每日重置 / 02:20 ES 同步 / 03:30 DB 对账 / 整点小时任务。</p>
     */
    @Scheduled(cron = "0 0 5 * * ?")
    public void dailyRebuildAll() {
        if (!dailyRebuildEnabled) {
            log.info("每日店铺统计全量重建已关闭；如完成容量压测可设置 shop-stat.daily-rebuild-enabled=true 开启");
            return;
        }
        runWithLock("lock:shop-stat:daily-rebuild-all", 0, new Runnable() {
            @Override
            public void run() {
                shopStatService.rebuildAll();
                // 重建后立即把新值同步到 shop_stat_view ES，店铺页及时反映真实统计
                shopStatService.syncAllShopStatView();
            }
        });
    }

    /**
     * 周期性把 Redis 中的店铺人气增量合并进 shop_stat 小表。
     *
     * <p>请求路径只写 Redis 原子自增（<code>shop:stat:popdelta:{shopId}</code>），
     * 本任务用 GETDEL 原子取走 delta 后按 {@code popularity = GREATEST(popularity + delta, 0)}
     * 落库，保证人气值单调不减；读取口径 = DB/缓存人气 + 尚未刷盘的 Redis 增量。</p>
     */
    @Scheduled(fixedDelay = 15000)
    public void flushPendingPopularity() {
        runWithLock("lock:shop-stat:popflush", 0, new Runnable() {
            @Override
            public void run() {
                shopStatService.flushPendingPopularityDeltas();
            }
        });
    }

    /**
     * 全天增量同步：消费统计变更后的 ES dirty set。单店铺写入会在原事务提交后进入队列，
     * ES 短暂故障时任务保留店铺 ID 并在下一轮自动重试；同店高频变化由 Set 合并。
     */
    @Scheduled(fixedDelayString = "${shop-stat.es-sync-poll-delay-ms:5000}")
    public void syncPendingShopStatViews() {
        runWithLock("lock:shop-stat:view-incremental", 0, new Runnable() {
            @Override
            public void run() {
                int synced = shopStatService.syncPendingShopStatViews();
                if (synced > 0) {
                    log.debug("shop_stat_view ES 增量同步完成，店铺数={}", synced);
                }
            }
        });
    }

    /**
     * sys_product 外部写入兜底：消费「待重建 userId」脏集合，按 userId 去重后逐个精确重建。
     *
     * <p>外部商品同步进程 / 直接 SQL 写库不会发统计事件，由 sys_product 的 Canal 链路只把
     * userId 入队（见 {@code ProductCanalHandler}），本任务每 {@code shop-stat.rebuild-poll-delay-ms}
     * 批量取出去重后的 userId 重建；{@code rebuildByUserId} 内部会同步刷新 shop_stat_view ES。
     * 单轮上限 {@code shop-stat.rebuild-batch-size}，失败回队下轮重试。</p>
     */
    // 停用商品变更触发的周期整店重建，避免大店主库聚合超时后持续回队；页面沿用 ES 读数。
    // @Scheduled(fixedDelayString = "${shop-stat.rebuild-poll-delay-ms:5000}")
    public void rebuildPendingShopStats() {
        runWithLock("lock:shop-stat:rebuild-pending", 0, new Runnable() {
            @Override
            public void run() {
                int limited = rebuildBatchSize == null || rebuildBatchSize <= 0 ? 20 : rebuildBatchSize;
                List<Long> userIds = shopStatService.popPendingShopStatRebuildUserIds(limited);
                int rebuilt = 0;
                for (Long userId : userIds) {
                    try {
                        shopStatService.rebuildByUserId(userId);
                        rebuilt++;
                    } catch (Exception e) {
                        log.warn("店铺统计外部写入兜底重建失败，回队重试，userId={}", userId, e);
                        shopStatService.queueShopStatRebuildByUserId(userId);
                    }
                }
                if (rebuilt > 0) {
                    log.info("店铺统计外部写入兜底重建完成，店铺数={}", rebuilt);
                }
            }
        });
    }

    private void runWithLock(String lockName, int waitSeconds, Runnable task) {
        RLock lock = redissonClient.getLock(lockName);
        boolean locked = false;
        try {
            locked = lock.tryLock(waitSeconds, 30, TimeUnit.MINUTES);
            if (locked) {
                task.run();
            }
        } catch (Exception e) {
            log.error("店铺统计定时任务执行失败，lock={}", lockName, e);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
