package com.example.ht.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.shop.entity.ShopRecommendProduct;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ShopRecommendProductMapper extends BaseMapper<ShopRecommendProduct> {
    
    /**
     * 根据用户ID查询推荐商品（按排序字段升序）
     * 
     * @param userId 用户ID
     * @param limit 限制数量
     * @return 推荐商品列表
     */
    @Select("SELECT * FROM shop_recommend_product WHERE user_id = #{userId} ORDER BY sort ASC LIMIT #{limit}")
    List<ShopRecommendProduct> selectByUserIdWithLimit(@Param("userId") Long userId, @Param("limit") int limit);
    
    /**
     * 批量插入推荐商品
     * 
     * @param recommendProducts 推荐商品列表
     * @return 插入数量
     */
    int insertBatch(@Param("list") List<ShopRecommendProduct> recommendProducts);
    
    /**
     * 根据用户ID删除所有推荐商品
     * 
     * @param userId 用户ID
     * @return 删除数量
     */
    @Delete("DELETE FROM shop_recommend_product WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);
}

