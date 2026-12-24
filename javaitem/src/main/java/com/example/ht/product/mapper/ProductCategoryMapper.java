package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ProductCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface ProductCategoryMapper extends BaseMapper<ProductCategory> {
    // 可以添加自定义的查询方法

    /**
     * 清除二级分类与一级分类的关联
     * @param parentId 父分类ID
     * @param excludeCategoryId 排除的分类ID（用于更新时）
     */
    @Update("UPDATE product_category SET parent_id = 0 WHERE parent_id = #{parentId} AND id != #{excludeCategoryId}")
    void clearSecondaryCategories(@Param("parentId") Long parentId, @Param("excludeCategoryId") Long excludeCategoryId);

    /**
     * 统计子分类数量
     */
    @Select("SELECT COUNT(*) FROM product_category WHERE parent_id = #{parentId} AND user_id = #{userId}")
    Integer countChildrenCategories(@Param("parentId") Long parentId, @Param("userId") Long userId);

    /**
     * 批量统计一级分类下的二级分类数量（替代N+1）
     */
    @Select("SELECT parent_id, COUNT(*) AS cnt FROM product_category WHERE user_id = #{userId} AND level = 2 AND parent_id > 0 GROUP BY parent_id")
    List<Map<String, Object>> batchCountChildrenCategories(@Param("userId") Long userId);


    @Select("<script>" +
            "SELECT id, category_name, category_icon " +
            "FROM product_category " +
            "WHERE id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>" +
            "   #{id}" +
            "</foreach>" +
            "AND status = 1 " +
            "ORDER BY sort_order" +
            "</script>")
    List<Map<String, Object>> selectByIds(@Param("ids") List<Long> ids);

    // ==================== ES 采集兜底巡检：水位 + 主键区间补齐 ====================

    /**
     * 分类表主键水位（兜底巡检用）。走主键索引，代价与表体量无关。
     *
     * @return 全表最大 id；空表返回 {@code null}
     */
    @Select("SELECT MAX(id) FROM product_category")
    Long selectMaxId();

    /**
     * 分类表更新时间水位（兜底巡检用）。
     *
     * <p>分类表没有 {@code update_time} 索引，{@code MAX(update_time)} 为全表扫描，
     * 耗时随表增长线性增加；如巡检开销敏感可加单列索引优化。</p>
     *
     * @return 全表最大 update_time；空表返回 {@code null}
     */
    @Select("SELECT MAX(update_time) FROM product_category")
    java.time.LocalDateTime selectMaxUpdateTime();

    /**
     * 按主键升序取一批分类（兜底补齐用）。
     *
     * <p>分类表无逻辑删除列，因此直接全字段查出即可，与 Canal 侧的
     * {@code ProductCategoryDocument} 字段一一对应。</p>
     *
     * @param lastId 上次补齐到的最大 id（含），为 null 时从 0 开始
     * @param limit  本批条数
     * @return 按 id 升序的分类列表
     */
    @Select("SELECT * FROM product_category WHERE id > COALESCE(#{lastId}, 0) ORDER BY id ASC LIMIT #{limit}")
    List<ProductCategory> selectAllAfterId(@Param("lastId") Long lastId, @Param("limit") int limit);

    /**
     * 分类总数（巡检数量比对用）。COUNT 为索引扫描，耗时随表增长线性增加，每轮巡检一次。
     */
    @Select("SELECT COUNT(*) FROM product_category")
    Long selectTotalCount();

    /**
     * 批量判定分类 id 是否存在于 MySQL（主键 IN 点查，对账清洗 ES 残留用，避免全表扫描）。
     */
    @Select("<script>" +
            "SELECT id FROM product_category WHERE id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>" +
            "   #{id}" +
            "</foreach>" +
            "</script>")
    List<Long> selectExistingIds(@Param("ids") List<Long> ids);
}