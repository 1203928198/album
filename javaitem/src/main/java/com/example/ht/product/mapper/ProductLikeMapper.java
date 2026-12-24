package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ProductLike;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 商品点赞Mapper
 *
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface ProductLikeMapper extends BaseMapper<ProductLike> {

    /**
     * 检查用户是否已点赞商品
     */
    int checkUserLikedProduct(@Param("userId") Long userId, @Param("productId") Long productId);

    /**
     * 删除用户对商品的点赞
     */
    int deleteByUserIdAndProductId(@Param("userId") Long userId, @Param("productId") Long productId);
}




