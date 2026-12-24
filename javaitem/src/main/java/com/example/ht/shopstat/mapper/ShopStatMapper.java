package com.example.ht.shopstat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.shopstat.entity.ShopStat;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ShopStatMapper extends BaseMapper<ShopStat> {

    @Insert("INSERT IGNORE INTO shop_stat " +
            "(shop_id, product_total, new_product_num, popularity, popularity_base, dynamic_num, stat_date, version, sync_time) " +
            "SELECT id, 0, 0, 0, COALESCE(base_visit_count, #{defaultBase}), 0, CURRENT_DATE, 1, NOW() " +
            "FROM shop_info WHERE id = #{shopId}")
    int ensureRow(@Param("shopId") Long shopId, @Param("defaultBase") long defaultBase);

    @Update("UPDATE shop_stat SET " +
            "product_total = GREATEST(product_total + #{productDelta}, 0), " +
            "new_product_num = GREATEST(new_product_num + #{onSaleDelta}, 0), " +
            "version = version + 1, sync_time = NOW() WHERE shop_id = #{shopId}")
    int applyProductDelta(@Param("shopId") Long shopId,
                          @Param("productDelta") long productDelta,
                          @Param("onSaleDelta") long onSaleDelta);

    @Update("UPDATE shop_stat SET popularity = popularity + 1, " +
            "version = version + 1, sync_time = NOW() WHERE shop_id = #{shopId}")
    int incrementPopularity(@Param("shopId") Long shopId);

    @Update("UPDATE shop_stat SET popularity = GREATEST(popularity + #{delta}, 0), " +
            "version = version + 1, sync_time = NOW() WHERE shop_id = #{shopId}")
    int applyPopularityDelta(@Param("shopId") Long shopId, @Param("delta") long delta);

    @Update("UPDATE shop_stat SET popularity_base = #{base}, " +
            "version = version + 1, sync_time = NOW() WHERE shop_id = #{shopId}")
    int updatePopularityBase(@Param("shopId") Long shopId, @Param("base") long base);

    /**
     * 重建时用权威计数精确覆盖商品类列（product_total / new_product_num / dynamic_num）。
     *
     * <p>只覆盖商品统计，不动 popularity / popularity_base，避免重建把人气回灌冲掉。
     * dynamic_num 以新值为准，stat_date 置为今日，保证今日动态口径一致。</p>
     */
    @Update("UPDATE shop_stat SET product_total = #{productTotal}, " +
            "new_product_num = #{onSaleTotal}, dynamic_num = #{dynamicTotal}, " +
            "stat_date = CURRENT_DATE, version = version + 1, sync_time = NOW() " +
            "WHERE shop_id = #{shopId}")
    int applyExactCounts(@Param("shopId") Long shopId,
                         @Param("productTotal") long productTotal,
                         @Param("onSaleTotal") long onSaleTotal,
                         @Param("dynamicTotal") long dynamicTotal);

    @Insert("INSERT IGNORE INTO shop_stat_dynamic_item(shop_id, stat_date, product_id) " +
            "VALUES(#{shopId}, CURRENT_DATE, #{productId})")
    int insertTodayDynamic(@Param("shopId") Long shopId, @Param("productId") Long productId);

    @Delete("DELETE FROM shop_stat_dynamic_item " +
            "WHERE shop_id = #{shopId} AND stat_date = CURRENT_DATE AND product_id = #{productId}")
    int deleteTodayDynamic(@Param("shopId") Long shopId, @Param("productId") Long productId);

    @Update("UPDATE shop_stat SET dynamic_num = GREATEST(dynamic_num + #{delta}, 0), " +
            "stat_date = CURRENT_DATE, version = version + 1, sync_time = NOW() " +
            "WHERE shop_id = #{shopId}")
    int applyDynamicDelta(@Param("shopId") Long shopId, @Param("delta") long delta);

    @Update("UPDATE shop_stat SET dynamic_num = 0, stat_date = CURRENT_DATE, " +
            "version = version + 1, sync_time = NOW()")
    int resetDailyDynamic();

    @Delete("DELETE FROM shop_stat_dynamic_item WHERE stat_date < CURRENT_DATE")
    int deleteExpiredDynamicItems();
}
