package com.example.ht.product.service;

/**
 * 商品点赞服务接口
 *
 * @author ht
 * @since 2024-01-01
 */
public interface ProductLikeService {

    /**
     * 点赞商品
     *
     * @param userId 用户ID
     * @param productId 商品ID
     * @return 是否成功
     */
    boolean likeProduct(Long userId, Long productId);

    /**
     * 取消点赞商品
     *
     * @param userId 用户ID
     * @param productId 商品ID
     * @return 是否成功
     */
    boolean unlikeProduct(Long userId, Long productId);

    /**
     * 检查用户是否已点赞商品
     *
     * @param userId 用户ID
     * @param productId 商品ID
     * @return 是否已点赞
     */
    boolean isUserLikedProduct(Long userId, Long productId);
}




