package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ShoppingCart;
import org.apache.ibatis.annotations.*;

import java.util.List;

/**
 * 购物车Mapper接口
 */
@Mapper
public interface ShoppingCartMapper extends BaseMapper<ShoppingCart> {

    /**
     * 根据用户ID查询购物车列表
     */
    @Select("SELECT * FROM shopping_cart WHERE user_id = #{userId} ORDER BY create_time DESC")
    List<ShoppingCart> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID和商品信息查询购物车项
     */
    @Select("<script>" +
            "SELECT * FROM shopping_cart " +
            "WHERE user_id = #{userId} " +
            "AND product_id = #{productId} " +
            "<if test='productSpec != null and productSpec != \"\"'>" +
            "  AND product_spec = #{productSpec}" +
            "</if>" +
            "<if test='productSpec == null or productSpec == \"\"'>" +
            "  AND (product_spec IS NULL OR product_spec = '')" +
            "</if>" +
            "LIMIT 1" +
            "</script>")
    ShoppingCart selectByUserAndProduct(@Param("userId") Long userId,
                                        @Param("productId") Long productId,
                                        @Param("productSpec") String productSpec);

    /**
     * 根据用户ID查询选中的购物车项
     */
    @Select("SELECT * FROM shopping_cart WHERE user_id = #{userId} AND selected = 1 ORDER BY create_time DESC")
    List<ShoppingCart> selectSelectedByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID统计购物车数量
     */
    @Select("SELECT COUNT(*) FROM shopping_cart WHERE user_id = #{userId}")
    Integer countByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID删除购物车项（物理删除）
     */
    @Delete("DELETE FROM shopping_cart WHERE user_id = #{userId}")
    Integer deleteByUserId(@Param("userId") Long userId);

    /**
     * 批量更新购物车项选中状态
     */
    @Update("<script>" +
            "UPDATE shopping_cart SET selected = #{selected} " +
            "WHERE user_id = #{userId} " +
            "AND id IN " +
            "<foreach item='id' collection='cartItemIds' open='(' separator=',' close=')'>" +
            "   #{id}" +
            "</foreach>" +
            "</script>")
    Integer batchUpdateSelected(@Param("userId") Long userId,
                                @Param("cartItemIds") List<Long> cartItemIds,
                                @Param("selected") Boolean selected);

    /**
     * 根据用户ID更新所有购物车项的选中状态
     */
    @Update("UPDATE shopping_cart SET selected = #{selected} WHERE user_id = #{userId}")
    Integer updateSelectedByUserId(@Param("userId") Long userId,
                                   @Param("selected") Boolean selected);
}