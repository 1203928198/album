package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ProductSpec;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import java.util.List;

public interface ProductSpecMapper extends BaseMapper<ProductSpec> {

    @Delete("DELETE FROM product_spec WHERE product_id = #{productId}")
    void deleteByProductId(@Param("productId") Long productId);

    @Select("SELECT * FROM product_spec WHERE product_id = #{productId}")
    List<ProductSpec> selectByProductId(@Param("productId") Long productId);

    @Select("<script>" +
            "SELECT id, product_id, spec_key, spec_name, spec_value, sub_spec_name, sub_spec_value, " +
            "price, price1, price2, price3, price4, stock, weight, image " +
            "FROM product_spec WHERE product_id IN " +
            "<foreach collection='productIds' item='id' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    List<ProductSpec> selectByProductIds(@Param("productIds") List<Long> productIds);

    @Select("SELECT * FROM product_spec WHERE product_id = #{productId} AND spec_name = '颜色'")
    List<ProductSpec> selectColorSpecs(@Param("productId") Long productId);

    @Select("SELECT * FROM product_spec WHERE product_id = #{productId} AND sub_spec_name = '尺码'")
    List<ProductSpec> selectSizeSpecs(@Param("productId") Long productId);

    @Select("SELECT COUNT(*) FROM product_spec WHERE product_id = #{productId}")
    Integer countByProductId(@Param("productId") Long productId);

    /**
     * 根据商品ID和规格查询
     */
    ProductSpec selectByProductIdAndSpec(
            @Param("productId") Long productId,
            @Param("specValue") String specValue);

    @Select("SELECT * FROM product_spec WHERE product_id = #{productId} AND spec_key = #{specKey}")
    ProductSpec selectByProductIdAndSpecKey(
            @Param("productId") Long productId,
            @Param("specKey") String specKey);

    /**
     * 原子扣减规格库存
     * 使用WHERE条件确保库存充足时才扣减，防止超卖
     *
     * @param specId 规格ID
     * @param quantity 扣减数量
     * @return 影响行数，0表示库存不足或规格不存在
     * @author ysg - 资深架构师
     * @since 2025-11-27
     */
    @Update("UPDATE product_spec SET stock = stock - #{quantity}, update_time = NOW() " +
            "WHERE id = #{specId} AND stock >= #{quantity}")
    int deductStock(@Param("specId") Long specId, @Param("quantity") Integer quantity);

    /**
     * 原子回滚规格库存
     * 用于订单取消、退款等场景
     *
     * @param specId 规格ID
     * @param quantity 回滚数量
     * @return 影响行数
     * @author ysg - 资深架构师
     * @since 2025-11-27
     */
    @Update("UPDATE product_spec SET stock = stock + #{quantity}, update_time = NOW() " +
            "WHERE id = #{specId}")
    int rollbackStock(@Param("specId") Long specId, @Param("quantity") Integer quantity);

    /**
     * 根据商品ID和规格值查询规格
     *
     * @param productId 商品ID
     * @param specValue 规格值（如"黑色"）
     * @param subSpecValue 子规格值（如"36"）
     * @return 匹配的规格实体
     * @author ysg - 资深架构师
     * @since 2025-11-27
     */
    @Select("SELECT * FROM product_spec " +
            "WHERE product_id = #{productId} " +
            "AND spec_value = #{specValue} " +
            "AND sub_spec_value = #{subSpecValue} " +
            "LIMIT 1")
    ProductSpec selectByProductIdAndSpecValues(
            @Param("productId") Long productId,
            @Param("specValue") String specValue,
            @Param("subSpecValue") String subSpecValue);
}
