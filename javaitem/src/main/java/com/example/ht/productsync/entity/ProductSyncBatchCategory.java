package com.example.ht.productsync.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * ES 全量同步轮次 × 分类的聚合明细（表 {@code product_sync_batch_category}）。
 *
 * <p><b>为什么单独一张表</b>：{@code product_sync_record} 是 Canal <b>增量</b>同步明细，
 * 一轮全量就是百万级，写进去会把它撑爆并污染增量统计口径，且它没有 {@code batch_id} 无法关联轮次。
 * 这里按分类聚合，每轮行数 = 分类数（百~千级）。</p>
 *
 * <p><b>冗余快照</b>：{@code category_name} 存的是本轮结束时的分类名，
 * 之后分类改名/删除不会让历史轮次显示错乱。</p>
 *
 * <p><b>层级口径</b>：{@code level} 由 {@code parent_id} 推导后落库（{@code 0} = 一级大分类，
 * {@code > 0} = 二级小分类）。不使用 {@code product_category.level} 字段 ——
 * 历史数据存在 {@code parent_id > 0} 但 {@code level} 仍为 1 的情况（见
 * {@code EsSyncStatsMapper#countLevel1Categories} 注释）。</p>
 */
@Data
@TableName("product_sync_batch_category")
public class ProductSyncBatchCategory {

    /** 层级：一级分类（大分类，parent_id 为空或 0） */
    public static final int LEVEL_BIG = 1;
    /** 层级：二级分类（小分类，parent_id > 0） */
    public static final int LEVEL_SMALL = 2;
    /** 未归类商品的分类ID占位 */
    public static final long UNCATEGORIZED_ID = 0L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属轮次（product_sync_batch.id） */
    private Long batchId;

    /** 分类ID；{@link #UNCATEGORIZED_ID} 表示未归类 */
    private Long categoryId;

    /** 分类名（冗余快照） */
    private String categoryName;

    /** 父分类ID，0 表示一级 */
    private Long parentId;

    /** 层级：1-大分类，2-小分类 */
    private Integer level;

    /** 本轮该分类处理的商品数 */
    private Integer totalCount;

    /** 本轮成功数 */
    private Integer successCount;

    /** 本轮失败数 */
    private Integer failedCount;

    /** 其中已删除商品数 */
    private Integer deleteCount;

    /** 分类归属用户ID（写时从 product_category.user_id 快照）；未归类/未知分类为 NULL */
    private Long userId;

    /** 以下为展示用字段，不入表 */
    @TableField(exist = false)
    private String nickname;
    @TableField(exist = false)
    private String username;
    @TableField(exist = false)
    private String avatarUrl;
    /** 小分类行回显所属大分类名（同一轮次内按 category_id 关联父行） */
    @TableField(exist = false)
    private String parentName;

    private LocalDateTime createTime;

    /** 一级分类（大分类）行：父ID 为 0 */
    public static ProductSyncBatchCategory big(long categoryId, String categoryName) {
        return of(categoryId, categoryName, 0L, LEVEL_BIG);
    }

    /** 二级分类（小分类）行 */
    public static ProductSyncBatchCategory small(long categoryId, String categoryName, long parentId) {
        return of(categoryId, categoryName, parentId, LEVEL_SMALL);
    }

    private static ProductSyncBatchCategory of(long categoryId, String categoryName,
                                               long parentId, int level) {
        ProductSyncBatchCategory row = new ProductSyncBatchCategory();
        row.setCategoryId(categoryId);
        row.setCategoryName(categoryName == null ? "" : categoryName);
        row.setParentId(parentId);
        row.setLevel(level);
        row.setTotalCount(0);
        row.setSuccessCount(0);
        row.setFailedCount(0);
        row.setDeleteCount(0);
        return row;
    }
}
