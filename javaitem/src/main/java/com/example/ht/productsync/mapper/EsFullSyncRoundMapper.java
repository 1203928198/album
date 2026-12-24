package com.example.ht.productsync.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.productsync.entity.ProductSyncBatch;
import com.example.ht.productsync.entity.ProductSyncBatchCategory;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * ES 全量同步「轮次」统计读写（{@code product_sync_batch} + {@code product_sync_batch_category}）。
 *
 * <p>只查 {@code trigger_source IS NOT NULL} 的批次 —— 那是由 {@code EsFullSyncRunner}
 * 创建、带完整轮次信息的记录；历史遗留的批次没有分类明细，混入列表只会干扰运维判断。</p>
 */
@Mapper
public interface EsFullSyncRoundMapper extends BaseMapper<ProductSyncBatch> {

    /**
     * 轮次列表（按 ID 倒序，最新的在前）。
     */
    @Select("SELECT * FROM product_sync_batch WHERE trigger_source IS NOT NULL "
            + "ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<ProductSyncBatch> selectRounds(@Param("offset") long offset, @Param("limit") int limit);

    /**
     * 轮次总数（与 {@link #selectRounds(long, int)} 同口径）。
     */
    @Select("SELECT COUNT(*) FROM product_sync_batch WHERE trigger_source IS NOT NULL")
    long countRounds();

    /**
     * 单个轮次。
     */
    @Select("SELECT * FROM product_sync_batch WHERE id = #{batchId} AND trigger_source IS NOT NULL")
    ProductSyncBatch selectRound(@Param("batchId") Long batchId);

    /**
     * 最新一轮（按 ID 取最大，与列表倒序第一行为同一条）。
     */
    @Select("SELECT * FROM product_sync_batch WHERE trigger_source IS NOT NULL ORDER BY id DESC LIMIT 1")
    ProductSyncBatch selectLastRound();

    /**
     * 本轮分类明细。
     *
     * @param level 1-大分类 / 2-小分类 / NULL 全部
     */
    @Select("<script>"
            + "SELECT * FROM product_sync_batch_category WHERE batch_id = #{batchId} "
            + "<if test='level != null'> AND `level` = #{level} </if> "
            + "ORDER BY total_count DESC, id ASC"
            + "</script>")
    List<ProductSyncBatchCategory> selectCategories(@Param("batchId") Long batchId,
                                                    @Param("level") Integer level);

    /**
     * 本轮分类明细（后端分页 + 排序下推）。
     *
     * <p>{@code orderBy} 由 Service 白名单校验后传入（字段 + ASC/DESC），此处直接拼接，
     * 不参与任何用户输入的字段名拼接，避免 SQL 注入。</p>
     *
     * @param orderBy 形如 "total_count DESC, id ASC"
     */
    @Select("<script>"
            + "SELECT t.*, p.category_name AS parent_name FROM product_sync_batch_category t "
            + "LEFT JOIN product_sync_batch_category p ON p.batch_id = t.batch_id AND p.category_id = t.parent_id "
            + "WHERE t.batch_id = #{batchId} "
            + "<if test='level != null'> AND t.`level` = #{level} </if> "
            + "ORDER BY ${orderBy} "
            + "LIMIT #{size} OFFSET #{offset}"
            + "</script>")
    List<ProductSyncBatchCategory> selectCategoriesPage(@Param("batchId") Long batchId,
                                                       @Param("level") Integer level,
                                                       @Param("offset") long offset,
                                                       @Param("size") int size,
                                                       @Param("orderBy") String orderBy);

    /**
     * 本轮分类明细总数（与 {@link #selectCategoriesPage} 同筛选口径，用于分页 total）。
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM product_sync_batch_category WHERE batch_id = #{batchId} "
            + "<if test='level != null'> AND `level` = #{level} </if> "
            + "</script>")
    long countByBatchLevel(@Param("batchId") Long batchId, @Param("level") Integer level);

    /**
     * 最近的若干轮次ID（按 ID 倒序），用于淘汰策略中确定「要保留谁」。
     */
    @Select("SELECT id FROM product_sync_batch WHERE trigger_source IS NOT NULL "
            + "ORDER BY id DESC LIMIT #{limit}")
    List<Long> selectRecentRoundIds(@Param("limit") int limit);

    /**
     * 删除不在保留名单内的轮次（只动全量同步轮次，不影响其它来源的批次记录）。
     */
    @Delete("<script>"
            + "DELETE FROM product_sync_batch WHERE trigger_source IS NOT NULL AND id NOT IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    int deleteRoundsNotIn(@Param("ids") List<Long> ids);

    /**
     * 删除不在保留名单内的分类明细（避免随轮次删除留下孤儿数据）。
     */
    @Delete("<script>"
            + "DELETE FROM product_sync_batch_category WHERE batch_id NOT IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    int deleteCategoriesNotIn(@Param("ids") List<Long> ids);

    /**
     * 批量写入本轮分类明细（每轮一次，行数 = 分类数）。
     */
    @Insert("<script>"
            + "INSERT INTO product_sync_batch_category "
            + "(batch_id, category_id, category_name, parent_id, `level`, user_id, "
            + "total_count, success_count, failed_count, delete_count, create_time) VALUES "
            + "<foreach collection='list' item='item' separator=','>"
            + "(#{item.batchId}, #{item.categoryId}, #{item.categoryName}, #{item.parentId}, #{item.level}, "
            + "#{item.userId}, "
            + "#{item.totalCount}, #{item.successCount}, #{item.failedCount}, #{item.deleteCount}, NOW())"
            + "</foreach>"
            + "</script>")
    int insertCategories(@Param("list") List<ProductSyncBatchCategory> list);
}
