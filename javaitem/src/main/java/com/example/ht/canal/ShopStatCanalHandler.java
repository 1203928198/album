package com.example.ht.canal;

import com.example.ht.shopstat.service.ShopStatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import top.javatool.canal.client.annotation.CanalTable;
import top.javatool.canal.client.handler.EntryHandler;

/**
 * shop_stat（店铺预聚合统计小表）的 Canal binlog 处理器。
 *
 * <p>目的：统计小表任一列变更（人气值 / 人气基数 / 全部数量 / 今日上新 / 今日动态）后，
 * <b>秒级</b>刷新对应店铺的 {@code shop_stat_view} ES 文档；在此之前这些指标只能依赖
 * 「业务代码投 Redis 脏集合 + 5 秒轮询」，最坏要等一个轮询周期。</p>
 *
 * <p>为什么订阅 shop_stat 而不是各业务表（sys_product / user_follow / shop_info）：
 * <ul>
 *   <li>{@code shop_stat} 是所有统计口径的<b>收敛点</b>——商品上下架、动态增减、人气增量落库
 *       （Redis 15 秒批量 flush）、人气基数刷新，最终都会 UPDATE 这一行；</li>
 *   <li>行数 = 店铺数，事件量小且天然去重（同店铺高频变更只产生有限条 UPDATE）；</li>
 *   <li>粉丝数不在此表，仍由 {@link UserFollowCanalHandler} 负责触发。</li>
 * </ul>
 * </p>
 *
 * <p>canal 客户端单线程顺序消费 binlog，handler 内任何同步查库 / 写 ES 都会阻塞后续事件，
 * 因此本类只做校验并立即提交给 {@code ShopStatService#refreshShopStatViewByShopId} 异步执行
 * （该方法带 {@code @Async("canalEsExecutor")}）；提交失败（线程池拒绝等）时回落 Redis 脏集合，
 * 由 5 秒轮询重试，保证事件不丢。</p>
 *
 * <p>启用前提：管理端「系统设置 → ES采集配置」中
 * ①「启用采集」（{@code es_collect_enabled}）已打开；
 * ②「订阅表 filter」包含 {@code .*\.shop_stat}；
 * 两者均需<b>重启 Java</b> 生效。</p>
 *
 * <p>兜底：本 handler 只提供实时性，现有 5 秒轮询（{@code syncPendingShopStatViews}）与
 * 每日 02:20 全量同步（{@code syncAllShopStatView}）保持不动，用于 filter 配错 / Canal 故障 /
 * 事件丢失场景下的自愈。</p>
 *
 * @author ht
 * @since 2026-09-20
 */
@Slf4j
@Component
@CanalTable("shop_stat")
@ConditionalOnProperty(prefix = "feature.canal", name = "enabled", havingValue = "true")
public class ShopStatCanalHandler implements EntryHandler<CanalShopStat> {

    /** 统计服务：required=false，避免统计模块被裁剪时导致整个 Canal 链路启动失败。 */
    @Autowired(required = false)
    private ShopStatService shopStatService;

    @Override
    public void insert(CanalShopStat shopStat) {
        refresh(shopStat, "insert");
    }

    @Override
    public void update(CanalShopStat before, CanalShopStat after) {
        // shop_id 是主键、不会变更，正常情况下 before/after 的 shopId 相同（去抖会合并）；
        // 仍两侧都刷新，防御异常 binlog 形态。
        refresh(before, "update(before)");
        refresh(after, "update(after)");
    }

    @Override
    public void delete(CanalShopStat shopStat) {
        // 行被删除（如全量重建里的孤儿行清理）时，刷新链路会因查不到 shop_stat 行而静默跳过，
        // 不会把 ES 文档误写成全 0。
        refresh(shopStat, "delete");
    }

    /**
     * 触发统计刷新。异常一律不抛出（Canal 线程不能因单条消息中断消费），
     * 失败时回落到 Redis 脏集合由 5 秒轮询重试。
     */
    private void refresh(CanalShopStat shopStat, String operation) {
        if (shopStatService == null || shopStat == null) {
            return;
        }
        Long shopId = shopStat.getShopId();
        if (shopId == null) {
            log.warn("[Canal] shop_stat {} 事件缺少 shop_id，忽略: {}", operation, shopStat);
            return;
        }
        try {
            shopStatService.refreshShopStatViewByShopId(shopId);
            log.info("[Canal] shop_stat {} 事件触发 shop_stat_view 立即刷新: shopId={}", operation, shopId);
        } catch (Exception e) {
            // 线程池拒绝（TaskRejectedException）等场景：异步刷新没跑起来，必须回投脏集合兜底
            log.warn("[Canal] shop_stat {} 事件立即刷新提交失败，回落 Redis 脏集合: shopId={}",
                    operation, shopId, e);
            try {
                shopStatService.queueShopStatViewSync(shopId);
            } catch (Exception ex) {
                log.warn("[Canal] 回落 Redis 脏集合亦失败: shopId={}", shopId, ex);
            }
        }
    }
}
