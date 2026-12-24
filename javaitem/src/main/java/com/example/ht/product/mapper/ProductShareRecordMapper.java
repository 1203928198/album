package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ProductShareRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import org.apache.ibatis.annotations.Insert;

import java.util.List;

/**
 * 商品分享记录 Mapper
 *
 * @author yezhouyuan
 * @since 2026-07-26
 */
@Mapper
public interface ProductShareRecordMapper extends BaseMapper<ProductShareRecord> {

    /**
     * 插入或更新分享记录（同一用户同一商品只保留最新分享时间）
     */
    @Insert("INSERT INTO product_share_record (user_id, product_id, create_time) " +
            "VALUES (#{userId}, #{productId}, NOW()) " +
            "ON DUPLICATE KEY UPDATE create_time = NOW()")
    int insertOrUpdate(@Param("userId") Long userId, @Param("productId") Long productId);

    /**
     * 根据商品ID列表和用户ID查询分享时间（取最新的）
     */
    @Select("<script>" +
            "SELECT product_id, MAX(create_time) AS create_time " +
            "FROM product_share_record " +
            "WHERE user_id = #{userId} AND product_id IN " +
            "<foreach collection='productIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            " GROUP BY product_id" +
            "</script>")
    List<ProductShareRecord> selectShareTimeByProductIds(@Param("productIds") List<Long> productIds,
                                                          @Param("userId") Long userId);
}
