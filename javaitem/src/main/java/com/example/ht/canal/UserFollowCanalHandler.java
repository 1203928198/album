package com.example.ht.canal;

import com.example.ht.shopstat.service.ShopStatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import top.javatool.canal.client.annotation.CanalTable;
import top.javatool.canal.client.handler.EntryHandler;

/**
 * user_follow（关注关系）表的 Canal binlog 处理器。
 *
 * <p>目的：关注 / 取关后<b>秒级</b>刷新被关注者的 {@code shop_stat_view} ES 文档（粉丝数）。</p>
 *
 * <p>为什么用 Canal 而不是只靠业务代码：{@code UserFollowServiceImpl} 里已经会调用
 * {@code queueShopStatViewSyncByUserId} 投递 Redis 脏集合，但那是一条「5 秒轮询 + 可能漏投」的链路；
 * 一旦漏投，只能等每日 02:20 的全量同步才会纠正。binlog 订阅属于旁路兜底，不依赖业务代码显式调用，
 * 从根上避免漏投。</p>
 *
 * <p>口径说明：粉丝数统计的是 {@code following_id = userId}（被关注者），
 * 所以受影响的是行数据里的 {@code following_id} 对应用户。</p>
 *
 * <p>启用前提：管理端「系统设置 → ES采集配置」中
 * ①「启用采集」（{@code es_collect_enabled}，默认 false）已打开；
 * ②「订阅表 filter」包含 {@code .*\.user_follow}；
 * 两者均需<b>重启 Java</b> 生效。</p>
 *
 * @author ht
 * @since 2026-09-19
 */
@Slf4j
@Component
@CanalTable("user_follow")
@ConditionalOnProperty(prefix = "feature.canal", name = "enabled", havingValue = "true")
public class UserFollowCanalHandler implements EntryHandler<CanalUserFollow> {

    /** 统计服务：required=false，避免统计模块被裁剪时导致整个 Canal 链路启动失败。 */
    @Autowired(required = false)
    private ShopStatService shopStatService;

    @Override
    public void insert(CanalUserFollow userFollow) {
        refresh(userFollow, "insert");
    }

    @Override
    public void update(CanalUserFollow before, CanalUserFollow after) {
        // 用户可能把 following_id 改到别人身上，两个用户都需要刷新
        refresh(before, "update(before)");
        refresh(after, "update(after)");
    }

    @Override
    public void delete(CanalUserFollow userFollow) {
        refresh(userFollow, "delete");
    }

    /**
     * 触发被关注者的统计刷新。异常一律不抛出（Canal 线程不能因单条消息中断消费），
     * 失败时回落到 Redis 脏集合由 5 秒轮询重试。
     */
    private void refresh(CanalUserFollow userFollow, String operation) {
        if (shopStatService == null || userFollow == null) {
            return;
        }
        Long userId = userFollow.getFollowingId();
        if (userId == null) {
            log.warn("[Canal] user_follow {} 事件缺少 following_id，忽略: {}", operation, userFollow);
            return;
        }
        try {
            shopStatService.refreshShopStatViewByUserId(userId);
            log.info("[Canal] user_follow {} 事件触发 shop_stat_view 立即刷新: userId={}", operation, userId);
        } catch (Exception e) {
            // 线程池拒绝（TaskRejectedException）等场景：异步刷新没跑起来，必须回投脏集合兜底
            log.warn("[Canal] user_follow {} 事件立即刷新提交失败，回落 Redis 脏集合: userId={}",
                    operation, userId, e);
            try {
                shopStatService.queueShopStatViewSyncByUserId(userId);
            } catch (Exception ex) {
                log.warn("[Canal] 回落 Redis 脏集合亦失败: userId={}", userId, ex);
            }
        }
    }
}
