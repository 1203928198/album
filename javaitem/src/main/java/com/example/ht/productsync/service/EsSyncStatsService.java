package com.example.ht.productsync.service;

import java.util.Map;

/**
 * ES 同步统计（管理端「ES同步统计」页面只读数据源）。
 *
 * <p><b>双口径</b>（客户反馈：「cai增量 ES全量按照下面需要统计分别统计 …… 你可以理解是个快照」）：</p>
 * <ul>
 *   <li><b>ES 全量</b>：DB 分组统计为分母 + ES 聚合为分子，整体合成一份带时间戳的
 *       <b>内存快照</b>（不落库、重启失效），对应 {@code /overview} 的平铺字段；</li>
 *   <li><b>Canal 增量</b>：直接读 {@code product_sync_record}（由 Canal 增量同步链路写入），
 *       对应 {@code /overview} 的 {@code incremental} 块，实时值。</li>
 * </ul>
 *
 * <p>全量口径：</p>
 * <ul>
 *   <li>一共 = 数据库 {@code sys_product} 有效商品数（{@code deleted = 0}，按 create_user_id 精确分组求和）；</li>
 *   <li>已同步 = ES {@code products} 索引中 {@code deleted = 0} 的文档数；</li>
 *   <li>同步失败 = 商品失败数 + 大分类数 + 小分类数（分类由商品 {@code category_id} 关联反推）；</li>
 *   <li>未同步 = 一共 − 已同步 − 同步失败。</li>
 * </ul>
 *
 * <p>所有指标均走索引并带进程内缓存（stale-while-revalidate + 单飞锁），无全表扫描、无定时任务。</p>
 */
public interface EsSyncStatsService {

    /**
     * 卡片 + 水位 + 一致性校验。
     *
     * @param mode {@code all}（默认，全量快照 + 增量块）/ {@code full}（仅全量快照）/
     *             {@code incremental}（仅增量块），用于「分别测试」
     */
    Map<String, Object> overview(String dateType, String startDate, String endDate, String mode);

    /**
     * 提交一次重算（管理端「刷新」）：立刻返回回执
     * {@code {accepted, pendingTargetSeq, snapshotSeq, computing, snapshotAt}}，计算在后台线程完成；
     * 调用方凭 {@code pendingTargetSeq} 轮询 {@link #overview} 直到 {@code snapshotSeq} 达成；幂等，不叠加第二次。
     * 只重算「快层」（ES 聚合 / 失败集合 / 增量），商品表侧分母沿用 ≤60 秒缓存（{@code denominatorAgeSeconds}）。
     */
    Map<String, Object> refreshSnapshot(String dateType, String startDate, String endDate);

    /**
     * 用户维度的同步情况（分页）。
     */
    Map<String, Object> users(int page, int size, String keyword, String status,
                              String dateType, String startDate, String endDate);

    /**
     * 商品维度的同步情况（分页）。
     *
     * @param sortType 排序口径：{@code updated}（默认，按最近变更时间恢复倒序——编辑/下架/删除/改分类过的
     *                 商品会置顶，避免「修改后看不到最新变更数据」）/ {@code id}（按商品ID倒序，历史行为）
     */
    Map<String, Object> products(int page, int size, String keyword, String userId,
                                 String syncStatus, String sourceType, String sortType,
                                 String dateType, String startDate, String endDate);

    /**
     * 分类<b>自身</b>的 ES 同步情况（分页）：每行 = 分类本体字段 + 该分类是否已写入
     * {@code product_category} 索引（{@code categorySynced} / {@code categorySyncStatus}）。
     *
     * <p>与「分类下商品」的同步无关；行枚举走数据库应同步清单（否则「未同步的分类」无法成行），
     * 同步状态由 ES 分类索引判定，索引不可用时状态显示为未知、<b>不降级数据库</b>。</p>
     *
     * @param level 1-大分类、2-小分类，null 表示全部
     */
    Map<String, Object> categories(int page, int size, Integer level, String userId, String keyword);

    /**
     * 用户经营总览（分页）：在用户维度的同步情况之上，追加经营指标。
     *
     * <p>每行 = 用户标识 + 今日上新 / 一共 / 我的关注 / 我的粉丝 / 人气统计
     * + ES 情况（已同步 / 未同步 / 失败 / 状态）。</p>
     *
     * <p>口径：一共 = 数据库未删除商品数（与本页「一共」同源）；今日上新、我的粉丝优先取 ES
     * {@code shop_stat_view} 预聚合值，未命中时按「查询失败降级 MySQL」开关改读
     * {@code shop_stat} / {@code user_follow}；我的关注固定查库；人气复用管理端现有人气口径。
     * 经营指标只对当页 userIds 批量补齐，<b>不支持按经营指标排序</b>。</p>
     */
    Map<String, Object> usersOverview(int page, int size, String keyword, String status,
                                      String dateType, String startDate, String endDate);

    /**
     * 未归类商品的双口径快照：ES 侧文档数 + 数据库侧商品数（均为「当前」值，与同步轮次无关）。
     *
     * <p><b>ES 侧是裸存量</b>：{@code products} 索引中 {@code deleted = 0} 且 {@code categoryId}
     * 缺失 / 为 0 / 为负的文档数，<b>包含数据库已删除的残留文档</b>。它与 {@code /overview} 的
     * {@code categoryStats.uncategorizedSynced}（被数据库数钳过的「成员关系」口径）<b>必然不等</b>，
     * 两者不是同一个指标，不要互相平账。</p>
     *
     * <p><b>数据库侧</b>：{@code sys_product} 中 {@code deleted = 0} 且 {@code category_id}
     * 为空或 0 的商品数（走 {@code idx_deleted_category} 覆盖索引）。
     * 「什么叫未归类」在两侧的定义本就不同（写入 ES 时按 {@code category_id <= 0} 判定），
     * 加上 ES 残留文档，两个数字对不平属正常。</p>
     *
     * <p>只读、不触发同步。<b>不做缓存</b>：调用方仅在页面挂载与手动刷新时调用（不参与轮询），
     * 频率极低；若另建一套缓存，会让它与旁边的数字来自不同时刻，反而更难解释。</p>
     *
     * @return {@code { esAvailable, esUncategorized, dbUncategorized, dataTime, costMillis }}
     */
    Map<String, Object> uncategorizedSnapshot();

    // ==================== 小程序端「本人视角」（客户需求：小程序端搜图/ES 同步统计） ====================

    /**
     * 本人商品 ES 同步统计概览（小程序端）。
     *
     * <p>口径与管理端「ES同步统计」一致，但<b>只算当前登录用户自己</b>：
     * 商品总数 = DB 该用户 {@code deleted=0} 商品数（走 {@code idx_user_del_status} 覆盖索引）；
     * 已同步 = ES 中 {@code createUserId} 命中且未删除的文档数；
     * 同步失败 = 该用户失败记录中「当前仍不在 ES」的商品数；未同步 = 总数 − 已同步 − 失败。
     * 另返回该用户的大分类数 / 小分类数。</p>
     *
     * <p>与管理端不同：这里<b>不</b>依赖全平台缓存（那需要一次约 4.5 秒的全库分组统计），
     * 全部是该用户自己那一段索引/ES 过滤，毫秒级返回。</p>
     *
     * @param userId 当前登录用户 id（必填，由 Controller 从登录态取，不接受前端传入）
     */
    Map<String, Object> userOverview(Long userId);

    /**
     * 本人商品维度的同步情况（小程序端，分页）。
     *
     * @param userId     当前登录用户 id
     * @param syncStatus 同步状态筛选：synced-已同步 / pending-未同步 / failed-同步失败，空或 all 表示全部
     * @param keyword    商品名模糊 / 纯数字按商品ID
     */
    Map<String, Object> userProducts(Long userId, int page, int size, String keyword, String syncStatus);

    /**
     * 本人分类维度的同步情况（小程序端，分页）。
     *
     * @param userId  当前登录用户 id
     * @param level   1-大分类、2-小分类，null 表示全部
     * @param keyword 分类名模糊匹配
     */
    Map<String, Object> userCategories(Long userId, int page, int size, Integer level, String keyword);
}
