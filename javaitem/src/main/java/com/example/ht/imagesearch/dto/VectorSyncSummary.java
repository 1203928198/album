package com.example.ht.imagesearch.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 小程序端「我的商品 · 搜图 wor 向量同步状态」汇总统计（列表头展示）。
 *
 * <p>统计对象为当前登录用户（卖家）名下商品；支持与列表相同的 keyword /
 * 时间过滤，但不做同步状态过滤（口径见服务实现注释）。</p>
 */
@Data
public class VectorSyncSummary implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 本人商品总数（含无图商品） */
    private Long totalProducts;

    /** 未同步（无图片可同步）商品数 */
    private Long notSyncedCount;

    /** 待同步商品数 */
    private Long pendingCount;

    /** 同步中商品数 */
    private Long syncingCount;

    /** 同步成功商品数 */
    private Long successCount;

    /** 同步失败商品数 */
    private Long failedCount;

    // ------------------------------------------------------------------
    // 图片维度（甲方需求6：显示「自己的图片数量 / 已同步图片数量」）
    //
    // 口径（与 /stats/users 的 ES cardinality/filter 聚合完全一致，不新造口径）：
    //   - totalImages   = search_stat 中 owner_user_id = 当前登录用户 的图片行数，
    //                     即「已经进入搜图索引的我的图片数量」；<b>不含</b>未进索引的图片，
    //                     也<b>不</b>按店铺（shopId）统计——search_stat 只有 owner_user_id，
    //                     没有店铺维度，全项目一致按「创建人 = 登录用户」口径。
    //   - successImages = 其中 sync_status=1（已成功同步/已建向量）的图片数。
    //   - pendingImages = sync_status=0（待同步）图片数。
    //   - failedImages  = sync_status=2（同步失败）图片数。
    // 注意：这 4 个数字是「图片」而不是「商品」，与上面的 6 个商品数字不是同一层级，
    // 不能相加；商品维度的总和仍是 totalProducts。
    // ------------------------------------------------------------------

    /** 自己的图片数量（已进 search_stat 的本人图片数，按 owner_user_id = 登录用户） */
    private Long totalImages;

    /** 已同步图片数量（search_stat 中 sync_status=1 的本人图片数） */
    private Long successImages;

    /** 待同步图片数量（sync_status=0） */
    private Long pendingImages;

    /** 同步失败图片数量（sync_status=2） */
    private Long failedImages;
}
