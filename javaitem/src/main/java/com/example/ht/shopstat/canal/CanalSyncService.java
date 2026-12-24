package com.example.ht.shopstat.canal;

import com.example.ht.shopstat.dto.ShopStatDTO;

/**
 * Canal 增量同步链路预留接口（需求 6）。
 *
 * <p><b>现状</b>：首页统计采用「预聚合定时任务 + 启动预热」写入 ES，
 * 实时增量目前由 RabbitMQ 事件驱动（{@code ShopStatProductChangedListener} → 消费端刷新 shop_stat）。
 * 后续若引入 <b>Canal / binlog 增量同步</b>（例如直接消费 MySQL binlog 的
 * shop_stat / sys_product / user_follow 变更），统一通过本接口接入，避免散落各处。</p>
 *
 * <p><b>接入约定</b>：实现类在收到单店统计变化（新增/修改/删除）时，
 * 调用统计模块刷新对应店铺的 ES 文档；具体 binlog 订阅（Canal client、表映射、
 * 过滤条件、位点管理）由后续实现补全，本接口只定义业务入口。</p>
 */
public interface CanalSyncService {

    /**
     * 单店统计变更增量同步入口：某店铺统计变化后刷新其 ES 文档。
     *
     * <p>幂等：重复调用仅覆盖同一 userId 文档，不产生副作用。</p>
     *
     * @param shopId 店铺 ID（shop_stat 主键）
     */
    void onShopStatChanged(Long shopId);

    /**
     * 单店商品变更增量同步入口：商品新增/修改/删除/上下架后刷新统计。
     *
     * @param userId 店主 userId
     */
    void onProductChanged(Long userId);

    /**
     * 粉丝变更增量同步入口：关注/取关后刷新粉丝数。
     *
     * @param userId 店主 userId
     */
    void onFollowerChanged(Long userId);

    /**
     * 全量重建入口：供 Canal 初始化/对齐阶段调用，等价于 {@code syncAllShopStatView}。
     */
    void rebuildAll();
}
