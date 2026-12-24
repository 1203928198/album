package com.example.ht.product.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * 「店铺统计」页 ES 降级到 MySQL 主库的专用统计 SQL。
 *
 * <p><b>性能红线（与 {@code EsSyncStatsMapper} 同一套标准）</b>：
 * {@code sys_product} 是 769 万行 / 17.8GB 的核心大表，本 Mapper 内<b>所有</b>查询都必须满足：
 * <ol>
 *   <li>第一列必定是 {@code create_user_id} 等值（走以 create_user_id 打头的索引）；</li>
 *   <li>一律 {@code FORCE INDEX} 固定索引，避免优化器选错导致回表扫大范围；</li>
 *   <li><b>禁止</b>出现无用户条件的 {@code COUNT(*)}、{@code GROUP BY} 聚合、或 {@code LIKE '%x%'}。</li>
 * </ol>
 * 且只统计上架有效商品（{@code deleted = 0 AND status = 1}），与 ES 侧
 * {@code ProductEsServiceImpl} 的口径保持一致。</p>
 *
 * <p><b>索引依赖</b>（见 {@code doc/sql/ht_db.sql} 的 sys_product 建表语句）：
 * <ul>
 *   <li>{@code idx_user_del_status (create_user_id, deleted, status)} —— 覆盖索引，商品总数；</li>
 *   <li>{@code idx_product_user_del_status_ctime (create_user_id, deleted, status, create_time DESC)} —— 按创建时间范围；</li>
 *   <li>{@code idx_product_stats_update_time (create_user_id, status, deleted, update_time)} —— 按更新时间范围
 *       （注意该索引不含 create_time，{@code create_time < ?} 需回表过滤）。</li>
 * </ul>
 * 若上述索引被删除，本 Mapper 的 SQL 会直接报错（{@code FORCE INDEX} 的行为），
 * 因此调整这些索引前必须先检查本文件。</p>
 *
 * <p><b>仅为降级兜底</b>：正常链路读 ES，只有 ES 不可用 / 该用户数据查不到时才会走这里。</p>
 *
 * @author ht
 * @since 2026-09-19
 */
@Mapper
public interface ShopDataStatsMapper {

    /**
     * 上架有效商品总数（走覆盖索引，不回表）。
     * 对应 ES 侧 {@code countMyProductsExact} 的口径：{@code createUserId + status=1 + deleted=0}。
     */
    @Select("SELECT COUNT(*) FROM sys_product FORCE INDEX (idx_user_del_status) "
            + "WHERE create_user_id = #{userId} AND deleted = 0 AND status = 1")
    long countProducts(@Param("userId") Long userId);

    /**
     * 指定时间点之后创建（上架有效）的商品数 —— 用于「今日 / 近7天 / 近30天新品」。
     * 走 {@code idx_product_user_del_status_ctime}，是索引范围扫描 + 覆盖，不回表。
     */
    @Select("SELECT COUNT(*) FROM sys_product FORCE INDEX (idx_product_user_del_status_ctime) "
            + "WHERE create_user_id = #{userId} AND deleted = 0 AND status = 1 AND create_time >= #{from}")
    long countCreatedSince(@Param("userId") Long userId, @Param("from") LocalDateTime from);

    /**
     * 指定时间点之后更新、且创建时间早于该时间点的商品数 —— 用于「今日 / 近7天 / 近30天更新」。
     *
     * <p>口径与 ES 侧完全一致：{@code updateTime >= 窗口起点 AND createTime < 窗口起点}，
     * 用于排除「窗口内新建、之后未再修改」的商品（这类商品的 update_time == create_time，
     * 若不排除会让「更新数」≈「商品总数」）。</p>
     *
     * <p>走 {@code idx_product_stats_update_time}：等值列 {@code create_user_id + status + deleted} 齐全、
     * 范围列 {@code update_time} 在最后，可命中；但 {@code create_time} 不在该索引内，
     * <b>需要回表判断</b> —— 回表量 = 窗口内更新过的商品数，是本 Mapper 中最重的一条查询。</p>
     */
    @Select("SELECT COUNT(*) FROM sys_product FORCE INDEX (idx_product_stats_update_time) "
            + "WHERE create_user_id = #{userId} AND deleted = 0 AND status = 1 "
            + "AND update_time >= #{from} AND create_time < #{from}")
    long countUpdatedSince(@Param("userId") Long userId, @Param("from") LocalDateTime from);
}
