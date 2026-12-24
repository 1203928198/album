package com.example.ht.imagesearch.service;

import java.util.List;
import java.util.Map;

public interface ImageSearchSyncStatsService {

    Map<String, Object> overview(Long serviceId, String dateType, String startDate, String endDate);

    Map<String, Object> refresh(Long serviceId, String mode);

    Map<String, Object> userStats(Long serviceId, Integer page, Integer size, String keyword, String status, String dateType, String startDate, String endDate);

    Map<String, Object> imageItems(Long serviceId, Integer page, Integer size, Long userId, String status, String keyword, String transferSourceType, String nickname, String dateType, String startDate, String endDate);

    /**
     * 某个卖家（owner_user_id）的商品维度同步统计，转发 Python {@code /stats/products}。
     *
     * <p>聚合在 Elasticsearch(search_stat) 完成：商品索引取窗口 + search_stat 复合聚合。
     * 返回 records/total/page/size/statsSource，字段口径见 Python 侧
     * {@code SearchStatRepo.image_search_product_stats} 的注释。</p>
     */
    Map<String, Object> productStats(Long userId, Integer page, Integer size, String status, String keyword);

    /**
     * 单个卖家的图片/商品汇总（转发 Python {@code /stats/users?ownerUserIds=}）。
     *
     * <p>用于小程序「同步概览」卡片：imageSearchProducts / successProducts /
     * pendingProducts / failedProducts 都来自 ES 的 cardinality 聚合。</p>
     */
    Map<String, Object> singleOwnerStats(Long ownerUserId);

    Map<String, Object> workerStats(Long serviceId);

    Map<String, Object> workerHistory(Long serviceId, Integer hours);

    /** 当前登录卖家自己的图片同步小时历史（按 owner_user_id 强制隔离）。 */
    Map<String, Object> ownerHistory(Long serviceId, Long ownerUserId, Integer hours);

    /**
     * 「待同步 fact 行里没有任务行」的抽样占比（下发通道是否卡住的可观测口径）。
     *
     * <p>2026-09-30 甲方反馈「下发任务未修复」：管理端只显示"待同步"总数，看不出这些行
     * 有没有被下发。Python 侧用有界抽样（默认 2,000 行，按 index_id DESC）给出
     * {@code missingTaskRatio}；占比高 = 下发卡住，接近 0 = 下发正常。</p>
     *
     * @param sample 抽样行数（Python 侧夹取 [100, 20000]）
     */
    Map<String, Object> seedGap(Long serviceId, Integer sample);

    /**
     * 失败修复：把指定商品图片的永久失败(status=4)同步任务重置为可重试。
     * 转发 Python /sync/retry-failed。indexIds 为空表示仅返回约定。
     */
    Map<String, Object> retryFailed(Long serviceId, List<Integer> indexIds);

    /**
     * 预热管理端统计缓存（概览 + 用户首页），供定时任务调用。
     *
     * <p>【2026-10-31 新增｜管理端 image-search-service 页面很慢】只触发后台重建、不阻塞调用线程；
     * 目的是让运营打开页面时直接命中缓存（概览冷查实测 5.8~7.3s）。
     * 无缓存实现（单元测试环境）时为空操作。</p>
     */
    void warmupStatsCache();
}
