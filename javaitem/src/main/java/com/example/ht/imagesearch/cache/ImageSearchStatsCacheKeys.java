package com.example.ht.imagesearch.cache;

/**
 * 管理端搜图统计 SWR 缓存的 key 生成器。
 *
 * <p>【2026-10-31 新增｜管理端 image-search-service 页面很慢】</p>
 *
 * <p><b>为什么单独一个类：</b>同一份 key 有两个产生点——真实请求（
 * {@code ImageSearchSyncStatsServiceImpl#overview / #userStats}）与定时预热任务
 * （{@code warmupStatsCache}）。两边只要有一处拼得不一样，预热就"预热到另一份 key"上，
 * 表现为"预热开了但页面还是慢"，而且很难从日志看出来。因此把拼 key 的规则收敛到这里，
 * 并由单元测试直接断言（含 null 与空串归一）。</p>
 *
 * <p><b>key 里必须包含所有会影响上游结果的维度：</b>serviceId、时间范围（dateType/startDate/endDate），
 * 用户列表还要加 page/size/keyword/status。少一个就会把别人的筛选结果串给当前请求。</p>
 */
public final class ImageSearchStatsCacheKeys {

    private ImageSearchStatsCacheKeys() {
    }

    /**
     * 概览统计的缓存 key。
     *
     * @param configId  搜图服务配置 ID
     * @param dateType  已归一化的时间范围（total/today/yesterday/7d/30d/custom…）
     * @param startDate 自定义开始日期，可空
     * @param endDate   自定义结束日期，可空
     * @return 形如 {@code overview:2:total::}
     */
    public static String overviewKey(Long configId, String dateType, String startDate, String endDate) {
        return "overview:" + configId + ':' + dateType + ':'
                + blankToEmpty(startDate) + ':' + blankToEmpty(endDate);
    }

    /**
     * 用户统计的缓存 key。
     *
     * @param configId  搜图服务配置 ID
     * @param page      页码
     * @param size      页大小
     * @param keyword   关键词（前端默认传空串，与 null 视为同一份缓存）
     * @param status    状态筛选，可空
     * @param dateType  已归一化的时间范围
     * @param startDate 自定义开始日期，可空
     * @param endDate   自定义结束日期，可空
     * @return 形如 {@code users:2:1:20::::total::}
     */
    public static String userStatsKey(Long configId, Integer page, Integer size, String keyword,
                                      String status, String dateType, String startDate, String endDate) {
        return "users:" + configId + ':' + page + ':' + size + ':'
                + blankToEmpty(keyword) + ':' + blankToEmpty(status) + ':'
                + dateType + ':' + blankToEmpty(startDate) + ':' + blankToEmpty(endDate);
    }

    /** null / 前后空格统一归一成空串，保证"null 与空串"命中同一份缓存。 */
    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
