package com.example.ht.productsync.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.product.service.EsFullSyncLock;
import com.example.ht.product.service.FullSyncTrigger;
import com.example.ht.productsync.entity.ProductSyncBatch;
import com.example.ht.productsync.entity.ProductSyncBatchCategory;
import com.example.ht.productsync.mapper.EsFullSyncRoundMapper;
import com.example.ht.productsync.mapper.EsSyncStatsMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.util.UserAvatarResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.PostConstruct;

/**
 * ES 全量同步「一轮（开启 → 关闭）」结果的落库与查询。
 *
 * <p><b>一轮</b> = 一次 {@code EsFullSyncRunner.start()/runFullSync()} 从开始到退出。
 * 断点续跑会把一次完整全量切成多轮，每轮独立统计（不提供跨轮累计，按需求范围）。</p>
 *
 * <p><b>全部方法 try/catch 免疫</b>：统计属于旁路信息，任何失败都不得影响同步主流程，
 * 与 {@link ProductSyncRecordService} 的既有风格一致。</p>
 *
 * <p><b>层级口径</b>：大分类 = {@code parent_id} 为空或 0，小分类 = {@code parent_id > 0}。
 * 不使用 {@code product_category.level} 字段（历史数据脏）。小分类计数会上卷到其父大分类，
 * 因此大分类行 = 挂在自身上的商品 + 其下所有小分类的商品。</p>
 */
@Slf4j
@Service
public class EsFullSyncRoundService {

    /** 批量插入分片大小，避免单条 SQL 过大 */
    private static final int INSERT_CHUNK = 500;
    /** 与 ProductSyncRecordService 一致的默认服务ID */
    private static final long DEFAULT_SERVICE_ID = 0L;
    /** 结束方式：进程在同步途中中断（被 kill / 重启），由启动时修正补写 */
    public static final String OUTCOME_INTERRUPTED = "interrupted";

    /** 分类明细排序字段白名单（防 SQL 注入，仅允许已知列） */
    private static final Set<String> CATEGORY_SORT_FIELDS = new HashSet<>(Arrays.asList(
            "total_count", "success_count", "failed_count", "delete_count", "category_id", "id"));

    private final EsFullSyncRoundMapper roundMapper;
    private final EsSyncStatsMapper statsMapper;
    private final ProductSyncRecordService syncRecordService;
    private final EsFullSyncLock fullSyncLock;
    private final UserMapper userMapper;
    private final UserAvatarResolver userAvatarResolver;

    public EsFullSyncRoundService(EsFullSyncRoundMapper roundMapper,
                                  EsSyncStatsMapper statsMapper,
                                  ProductSyncRecordService syncRecordService,
                                  EsFullSyncLock fullSyncLock,
                                  UserMapper userMapper,
                                  UserAvatarResolver userAvatarResolver) {
        this.roundMapper = roundMapper;
        this.statsMapper = statsMapper;
        this.syncRecordService = syncRecordService;
        this.fullSyncLock = fullSyncLock;
        this.userMapper = userMapper;
        this.userAvatarResolver = userAvatarResolver;
    }

    /**
     * 启动时把残留的 {@code running} 轮次收敛为「进程中断」。
     *
     * <p><b>为什么需要</b>：进程在同步途中被 kill 或重启时 {@code close()} 来不及执行，
     * 批次会永远停在 running —— 前端会一直显示「同步运行中」并持续轮询。</p>
     *
     * <p><b>为什么安全</b>：{@code @PostConstruct} 发生在 bean 初始化阶段，早于
     * {@code ApplicationReadyEvent}，因此不会误伤启动自动同步即将新建的轮次；
     * 另外先判断分布式锁，锁被占用说明别的实例/进程确实在跑，此时不动任何行。</p>
     */
    @PostConstruct
    public void markStaleRunningAsInterrupted() {
        try {
            // 先清理「本机上已死进程」留下的陈旧锁，否则它会把下面的残留 running 收敛一直挡住，
            // 导致页面长时间卡在「同步中」。锁在别的实例手上时则不动（那边确实在跑）。
            if (fullSyncLock.isLocked() && !fullSyncLock.clearIfHeldByThisHost()) {
                log.info("[es-full-sync] 全量同步锁被其它实例占用，跳过残留 running 轮次修正");
                return;
            }
            LambdaUpdateWrapper<ProductSyncBatch> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(ProductSyncBatch::getBatchStatus, ProductSyncBatch.STATUS_RUNNING)
                    .set(ProductSyncBatch::getBatchStatus, ProductSyncBatch.STATUS_FAILED)
                    .set(ProductSyncBatch::getOutcome, OUTCOME_INTERRUPTED)
                    .set(ProductSyncBatch::getEndTime, LocalDateTime.now());
            int rows = roundMapper.update(null, wrapper);
            if (rows > 0) {
                log.warn("[es-full-sync] 发现 {} 条停留在 running 的轮次（进程中断未收尾），已收敛为「进程中断」", rows);
            }
        } catch (Exception e) {
            log.warn("[es-full-sync] 修正残留 running 轮次失败", e);
        }
    }

    /** 本轮按分类累计的计数器（纯内存，同步循环内累加） */
    public static class CategoryCounter {
        private long total;
        private long success;
        private long failed;
        private long deleted;

        public void addSuccess(boolean deletedProduct) {
            total++;
            success++;
            if (deletedProduct) {
                deleted++;
            }
        }

        public void addFailed(int count) {
            total += count;
            failed += count;
        }

        public long getTotal() {
            return total;
        }

        public long getSuccess() {
            return success;
        }

        public long getFailed() {
            return failed;
        }

        public long getDeleted() {
            return deleted;
        }

        /** 将另一个计数器的累加值合并到本计数器（多段并行同步聚合时使用） */
        public void merge(CategoryCounter other) {
            if (other == null) {
                return;
            }
            this.total += other.total;
            this.success += other.success;
            this.failed += other.failed;
            this.deleted += other.deleted;
        }
    }

    // ==================== 写入 ====================

    /**
     * 开启一轮。
     *
     * @return 批次ID；失败返回 null（后续写入全部跳过，不影响同步）
     */
    public Long open(FullSyncTrigger trigger, long totalCount, Long startLastId) {
        try {
            ProductSyncBatch batch = new ProductSyncBatch();
            batch.setServiceId(DEFAULT_SERVICE_ID);
            batch.setBatchType(ProductSyncBatch.TYPE_CREATE);
            batch.setBatchStatus(ProductSyncBatch.STATUS_RUNNING);
            batch.setTotalCount((int) Math.min(totalCount, Integer.MAX_VALUE));
            batch.setSuccessCount(0);
            batch.setFailedCount(0);
            batch.setStartTime(LocalDateTime.now());
            // 来源与起点随插入一并写入：轮次列表按 trigger_source 过滤，
            // 若改为事后 update，那次 update 一失败整轮就会从列表中彻底消失
            batch.setTriggerSource(trigger.getDbValue());
            batch.setStartLastId(startLastId);
            roundMapper.insert(batch);
            return batch.getId();
        } catch (Exception e) {
            log.error("[es-full-sync] 开启同步轮次失败", e);
            return null;
        }
    }

    /** 更新本轮进度（供运行中的前端轮询） */
    public void updateProgress(Long batchId, long successCount, long failedCount) {
        if (batchId == null) {
            return;
        }
        try {
            syncRecordService.updateBatchProgress(batchId,
                    (int) Math.min(successCount, Integer.MAX_VALUE),
                    (int) Math.min(failedCount, Integer.MAX_VALUE));
        } catch (Exception e) {
            log.error("[es-full-sync] 更新同步轮次进度失败, batchId={}", batchId, e);
        }
    }

    /**
     * 结束一轮：写批次结果 + 分类明细。
     *
     * @param outcome    completed / stopped / failed / skipped
     * @param counters   本轮按分类的累计计数，可为 null
     */
    public void close(Long batchId, String outcome, long synced, long failed,
                      Long endLastId, String errorMessage, Map<Long, CategoryCounter> counters) {
        if (batchId == null) {
            return;
        }
        try {
            String status = "failed".equals(outcome)
                    ? ProductSyncBatch.STATUS_FAILED : ProductSyncBatch.STATUS_COMPLETED;
            syncRecordService.completeBatch(batchId, status, errorMessage);

            LambdaUpdateWrapper<ProductSyncBatch> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(ProductSyncBatch::getId, batchId)
                    .set(ProductSyncBatch::getOutcome, outcome)
                    .set(ProductSyncBatch::getEndLastId, endLastId)
                    .set(ProductSyncBatch::getSuccessCount, (int) Math.min(synced, Integer.MAX_VALUE))
                    .set(ProductSyncBatch::getFailedCount, (int) Math.min(failed, Integer.MAX_VALUE));
            roundMapper.update(null, wrapper);

            saveCategories(batchId, counters);
        } catch (Exception e) {
            log.error("[es-full-sync] 结束同步轮次失败, batchId={}", batchId, e);
            appendErrorMessage(batchId, STAT_FAILED_TEXT);
        }
    }

    /**
     * 轮次保留上限。超出后自动淘汰最旧的轮次（连带其分类明细）。
     *
     * <p>明细表每轮产生「分类数」行，远比轮次表增长快，不设上限会持续膨胀。</p>
     */
    public static final int MAX_ROUNDS = 50;

    /** 每轮结束后调用：淘汰超出 {@link #MAX_ROUNDS} 的旧轮次 */
    public void evictOverflowRounds() {
        trimTo(MAX_ROUNDS);
    }

    /**
     * 手动清空历史轮次，只保留最近 {@code keep} 条。
     *
     * @param keep 保留条数（小于 1 时按 1 处理，即至少保留最近一轮）
     * @return {@code kept / removedRounds / removedCategories}
     */
    public Map<String, Object> clearRounds(int keep) {
        return trimTo(Math.max(keep, 1));
    }

    /**
     * 保留最近 {@code keep} 条轮次，删除其余轮次及其分类明细。
     *
     * <p>只处理 {@code trigger_source IS NOT NULL} 的轮次，不会影响其它来源写入的批次记录。
     * 明细按「批次不在保留名单」删除，顺带清掉历史遗留的孤儿明细。</p>
     */
    private Map<String, Object> trimTo(int keep) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("kept", 0);
        result.put("removedRounds", 0);
        result.put("removedCategories", 0);
        try {
            List<Long> keepIds = roundMapper.selectRecentRoundIds(keep);
            if (keepIds == null || keepIds.isEmpty()) {
                return result;
            }
            result.put("kept", keepIds.size());
            int removedRounds = roundMapper.deleteRoundsNotIn(keepIds);
            result.put("removedRounds", removedRounds);
            result.put("removedCategories", roundMapper.deleteCategoriesNotIn(keepIds));
            if (removedRounds > 0) {
                log.info("[es-full-sync] 轮次清理完成：保留最近 {} 条，删除轮次 {} 条",
                        keepIds.size(), removedRounds);
            }
        } catch (Exception e) {
            log.error("[es-full-sync] 清理同步轮次失败", e);
        }
        return result;
    }

    /**
     * 落库本轮分类明细：先写小分类行，再把小分类上卷到大分类行。
     */
    private void saveCategories(Long batchId, Map<Long, CategoryCounter> counters) {
        int counterSize = counters == null ? 0 : counters.size();
        if (counterSize == 0) {
            log.info("[es-full-sync] 本轮未处理任何商品，跳过分类明细, batchId={}", batchId);
            return;
        }
        try {
            doSaveCategories(batchId, counters, counterSize);
        } catch (Exception e) {
            // 独立 catch：避免被外层 close() 的兜底 catch 吞掉后无从排查。
            // 同时把原因回写到轮次记录，便于直接在页面/DB 看到，不依赖翻日志。
            log.error("[es-full-sync] 写入本轮分类明细失败, batchId={}, 覆盖分类数={}",
                    batchId, counterSize, e);
            // 异常细节留在日志；对外只给结论
            appendErrorMessage(batchId, STAT_FAILED_TEXT);
        }
    }

    /**
     * 统计落库失败时对外的提示文案。
     *
     * <p>只说明「发生了什么 + 有没有影响」，<b>不含异常类型、SQL 报错等技术细节</b>。</p>
     */
    private static final String STAT_FAILED_TEXT =
            "本轮统计未能完整记录，商品同步结果不受影响；详情请查看后端日志";

    /**
     * 把失败结论追加到轮次的 error_message。
     *
     * <p>该字段会直接展示在管理端「同步轮次」页面，因此<b>只写用户可读的结论</b>：
     * 异常类型与堆栈只进 {@code log.error}（面向开发），不进入对外字段。
     * 插入 {@code [异常]} 标记只是为了与正常轮次写入的「已中断，本次同步 N 条」区分，
     * 前端展示时会去掉该标记。</p>
     */
    private void appendErrorMessage(Long batchId, String text) {
        if (batchId == null || !StringUtils.hasText(text)) {
            return;
        }
        text = "[异常] " + text;
        try {
            ProductSyncBatch batch = roundMapper.selectById(batchId);
            String existing = (batch == null || batch.getErrorMessage() == null) ? "" : batch.getErrorMessage();
            String merged = existing.isEmpty() ? text : existing + " | " + text;
            if (merged.length() > 1000) {
                merged = merged.substring(0, 1000);
            }
            LambdaUpdateWrapper<ProductSyncBatch> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(ProductSyncBatch::getId, batchId)
                    .set(ProductSyncBatch::getErrorMessage, merged);
            roundMapper.update(null, wrapper);
        } catch (Exception e) {
            log.warn("[es-full-sync] 回写失败原因到轮次记录失败, batchId={}", batchId, e);
        }
    }

    /** {@link #saveCategories} 的实际写入逻辑 */
    private void doSaveCategories(Long batchId, Map<Long, CategoryCounter> counters, int counterSize) {
        Map<Long, CategoryBrief> brief = loadCategoryBrief();
        Map<Long, ProductSyncBatchCategory> bigRows = new LinkedHashMap<>();
        List<ProductSyncBatchCategory> rows = new ArrayList<>();

        for (Map.Entry<Long, CategoryCounter> entry : counters.entrySet()) {
            long categoryId = entry.getKey();
            CategoryCounter counter = entry.getValue();
            CategoryBrief self = brief.get(categoryId);
            long parentId = (self != null && self.parentId > 0) ? self.parentId : 0L;
            String name = resolveName(categoryId, self);

            if (parentId > 0) {
                // 二级分类：自身一行 + 上卷到父
                ProductSyncBatchCategory small = ProductSyncBatchCategory.small(categoryId, name, parentId);
                small.setUserId(self != null ? self.userId : null);
                apply(small, counter);
                rows.add(small);

                CategoryBrief parent = brief.get(parentId);
                String parentName = parent != null ? parent.categoryName : ("未知分类#" + parentId);
                ProductSyncBatchCategory big = bigRows.get(parentId);
                if (big == null) {
                    big = ProductSyncBatchCategory.big(parentId, parentName);
                    bigRows.put(parentId, big);
                }
                big.setUserId(parent != null ? parent.userId : null);
                apply(big, counter);
            } else {
                // 一级分类（或未知/未归类）：直接作为大分类行
                ProductSyncBatchCategory big = bigRows.get(categoryId);
                if (big == null) {
                    big = ProductSyncBatchCategory.big(categoryId, name);
                    bigRows.put(categoryId, big);
                }
                big.setUserId(self != null ? self.userId : null);
                apply(big, counter);
            }
        }

        rows.addAll(bigRows.values());
        // 行对象由静态工厂创建，只带分类相关字段，批次ID / 归属用户 必须在此统一回填 ——
        // 漏掉会直接触发 "Column 'batch_id' cannot be null"
        for (ProductSyncBatchCategory row : rows) {
            row.setBatchId(batchId);
        }
        for (int i = 0; i < rows.size(); i += INSERT_CHUNK) {
            List<ProductSyncBatchCategory> chunk =
                    new ArrayList<>(rows.subList(i, Math.min(i + INSERT_CHUNK, rows.size())));
            roundMapper.insertCategories(chunk);
        }
        log.info("[es-full-sync] 已写入本轮分类明细 {} 行（覆盖 {} 个分类）, batchId={}",
                rows.size(), counterSize, batchId);
    }

    private void apply(ProductSyncBatchCategory row, CategoryCounter counter) {
        row.setTotalCount(row.getTotalCount() + (int) counter.getTotal());
        row.setSuccessCount(row.getSuccessCount() + (int) counter.getSuccess());
        row.setFailedCount(row.getFailedCount() + (int) counter.getFailed());
        row.setDeleteCount(row.getDeleteCount() + (int) counter.getDeleted());
    }

    private String resolveName(long categoryId, CategoryBrief self) {
        if (categoryId == ProductSyncBatchCategory.UNCATEGORIZED_ID) {
            return "未归类";
        }
        if (self != null && StringUtils.hasText(self.categoryName)) {
            return self.categoryName;
        }
        return "未知分类#" + categoryId;
    }

    /** 分类层级字典（千级小表，一次取回） */
    private Map<Long, CategoryBrief> loadCategoryBrief() {
        Map<Long, CategoryBrief> map = new LinkedHashMap<>();
        try {
            for (Map<String, Object> row : statsMapper.selectAllCategoryBrief()) {
                Long id = toLong(row.get("id"));
                if (id == null) {
                    continue;
                }
                CategoryBrief brief = new CategoryBrief();
                brief.categoryName = row.get("categoryName") == null ? "" : String.valueOf(row.get("categoryName"));
                Long parentId = toLong(row.get("parentId"));
                brief.parentId = parentId == null ? 0L : parentId;
                brief.userId = toLong(row.get("userId"));
                map.put(id, brief);
            }
        } catch (Exception e) {
            log.warn("[es-full-sync] 读取分类层级字典失败，本轮分类名将回退为 ID 兜底", e);
        }
        return map;
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 分类层级字典条目 */
    private static class CategoryBrief {
        private String categoryName;
        private long parentId;
        private Long userId;
    }

    // ==================== 查询 ====================

    /**
     * 最近一轮（总览 + 大/小分类明细）。
     */
    public Map<String, Object> lastRound() {
        try {
            ProductSyncBatch batch = roundMapper.selectLastRound();
            return buildRound(batch, true);
        } catch (Exception e) {
            log.warn("[es-full-sync] 查询最近一轮同步结果失败", e);
            return Collections.emptyMap();
        }
    }

    /**
     * 轮次列表（分页，不含分类明细）。
     */
    public Map<String, Object> rounds(int page, int size) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            int safePage = Math.max(page, 1);
            int safeSize = Math.min(Math.max(size, 1), 100);
            long offset = (long) (safePage - 1) * safeSize;
            List<ProductSyncBatch> batches = roundMapper.selectRounds(offset, safeSize);
            List<Map<String, Object>> items = new ArrayList<>(batches.size());
            for (ProductSyncBatch batch : batches) {
                items.add(toSummary(batch));
            }
            result.put("list", items);
            result.put("total", roundMapper.countRounds());
            result.put("page", safePage);
            result.put("size", safeSize);
        } catch (Exception e) {
            log.warn("[es-full-sync] 查询同步轮次列表失败", e);
            result.put("list", Collections.emptyList());
            result.put("total", 0);
            result.put("page", page);
            result.put("size", size);
        }
        return result;
    }

    /**
     * 指定轮次的分类明细（后端分页 + 排序下推 + 用户字段补全）。
     *
     * @param level     1-大分类 / 2-小分类 / null 全部
     * @param page      页码（从 1 开始）
     * @param size      每页条数（上限 200）
     * @param sortField 排序字段（白名单，见 {@link #resolveCategorySort}）
     * @param sortOrder ASC / DESC
     */
    public Map<String, Object> categories(Long batchId, Integer level, int page, int size,
                                          String sortField, String sortOrder) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("batchId", batchId);
        result.put("list", Collections.emptyList());
        result.put("total", 0);
        result.put("bigTotal", 0);
        result.put("smallTotal", 0);
        if (batchId == null) {
            return result;
        }
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 200);
        long offset = (long) (safePage - 1) * safeSize;
        String orderBy = resolveCategorySort(sortField, sortOrder);
        try {
            List<ProductSyncBatchCategory> list =
                    roundMapper.selectCategoriesPage(batchId, level, offset, safeSize, orderBy);
            result.put("list", list);
            // 计数必须先于头像补全设置：头像解析（SysDocService）若异常，绝不能让 total 留 0，
            // 否则前端拿到「有列表但 total=0」的响应，翻页按钮全灰。
            result.put("total", roundMapper.countByBatchLevel(batchId, level));
            result.put("bigTotal", roundMapper.countByBatchLevel(batchId, ProductSyncBatchCategory.LEVEL_BIG));
            result.put("smallTotal", roundMapper.countByBatchLevel(batchId, ProductSyncBatchCategory.LEVEL_SMALL));
            // 昵称/头像是纯展示补全，失败绝不影响列表与分页总数
            try {
                enrichUserFields(list);
            } catch (Exception e) {
                log.warn("[es-full-sync] 分类明细用户字段补全失败（不影响列表与分页）, batchId={}", batchId, e);
            }
        } catch (Exception e) {
            log.warn("[es-full-sync] 查询轮次分类明细失败, batchId={}", batchId, e);
        }
        return result;
    }

    /**
     * 排序字段白名单 + 方向校验：只允许已知列，方向非 DESC 即视为 ASC，
     * 杜绝把前端传入拼进 ORDER BY 引发 SQL 注入。
     */
    private static String resolveCategorySort(String sortField, String sortOrder) {
        if (sortField == null || !CATEGORY_SORT_FIELDS.contains(sortField)) {
            return "total_count DESC, id ASC";
        }
        String order = "DESC".equalsIgnoreCase(sortOrder) ? "DESC" : "ASC";
        return sortField + " " + order;
    }

    /**
     * 批量补全分类行的用户展示字段（昵称 / 账号 / 头像）。
     *
     * <p>只查一次 {@code sys_user} 主键批量（PK-IN，非 JOIN），按当页去重 user_id，
     * 行数上限由分页 size 决定（默认 50），故批量查询极轻。头像走
     * {@link UserAvatarResolver}（avatar_doc_id 解析优先、兜底 avatar_url）。</p>
     */
    private void enrichUserFields(List<ProductSyncBatchCategory> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> userIds = rows.stream()
                .map(ProductSyncBatchCategory::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return;
        }
        List<User> users = userMapper.selectBatchIds(userIds);
        if (users == null || users.isEmpty()) {
            return;
        }
        Map<Long, User> userMap = users.stream().collect(Collectors.toMap(User::getId, u -> u));
        // 头像解析依赖 SysDocService（COS），需隔离：失败仅丢失头像 URL，昵称/账号不受影响
        Map<Long, String> docUrls = Collections.emptyMap();
        try {
            docUrls = userAvatarResolver.resolveDocUrls(users);
        } catch (Exception e) {
            log.warn("[es-full-sync] 头像 URL 解析失败，回退使用 avatar_url, batchUserIds={}", userIds, e);
        }
        for (ProductSyncBatchCategory row : rows) {
            User u = userMap.get(row.getUserId());
            if (u == null) {
                continue;
            }
            row.setNickname(u.getNickname());
            row.setUsername(u.getUsername());
            String url = u.getAvatarDocId() == null ? null : docUrls.get(u.getAvatarDocId());
            if (!StringUtils.hasText(url)) {
                url = u.getAvatarUrl();
            }
            row.setAvatarUrl(url);
        }
    }

    private Map<String, Object> buildRound(ProductSyncBatch batch, boolean withCategories) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (batch == null) {
            result.put("exists", false);
            return result;
        }
        result.put("exists", true);
        result.putAll(toSummary(batch));
        if (withCategories) {
            try {
                result.put("bigCategories", roundMapper.selectCategories(
                        batch.getId(), ProductSyncBatchCategory.LEVEL_BIG));
                result.put("smallCategories", roundMapper.selectCategories(
                        batch.getId(), ProductSyncBatchCategory.LEVEL_SMALL));
            } catch (Exception e) {
                log.warn("[es-full-sync] 查询轮次分类明细失败, batchId={}", batch.getId(), e);
                result.put("bigCategories", Collections.emptyList());
                result.put("smallCategories", Collections.emptyList());
            }
        }
        return result;
    }

    /** 轮次概要（列表与详情共用） */
    private Map<String, Object> toSummary(ProductSyncBatch batch) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", batch.getId());
        item.put("triggerSource", batch.getTriggerSource());
        item.put("outcome", batch.getOutcome());
        item.put("batchStatus", batch.getBatchStatus());
        item.put("startTime", batch.getStartTime());
        item.put("endTime", batch.getEndTime());
        item.put("durationMs", durationMillis(batch.getStartTime(), batch.getEndTime()));
        item.put("totalCount", nullSafe(batch.getTotalCount()));
        item.put("synced", nullSafe(batch.getSuccessCount()));
        item.put("failed", nullSafe(batch.getFailedCount()));
        item.put("startLastId", batch.getStartLastId());
        item.put("endLastId", batch.getEndLastId());
        // 起点非空 = 本轮是断点续跑，只处理了部分商品
        item.put("resumed", batch.getStartLastId() != null && batch.getStartLastId() > 0);
        item.put("errorMessage", batch.getErrorMessage());
        return item;
    }

    private long durationMillis(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            return 0L;
        }
        try {
            return Math.max(Duration.between(start, end).toMillis(), 0L);
        } catch (Exception e) {
            return 0L;
        }
    }

    private int nullSafe(Integer value) {
        return value == null ? 0 : value;
    }

    /**
     * 轮次是否处于运行中（供前端判断是否需要轮询）。
     */
    public boolean isRoundRunning(Long batchId) {
        if (batchId == null) {
            return false;
        }
        try {
            LambdaQueryWrapper<ProductSyncBatch> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ProductSyncBatch::getId, batchId)
                    .eq(ProductSyncBatch::getBatchStatus, ProductSyncBatch.STATUS_RUNNING);
            return roundMapper.selectCount(wrapper) > 0;
        } catch (Exception e) {
            return false;
        }
    }
}
