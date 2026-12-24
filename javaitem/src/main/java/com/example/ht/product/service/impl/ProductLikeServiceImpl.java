package com.example.ht.product.service.impl;

import com.example.ht.product.entity.ProductLike;
import com.example.ht.product.mapper.ProductLikeMapper;
import com.example.ht.product.service.ProductLikeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 商品点赞服务实现
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductLikeServiceImpl implements ProductLikeService {

    private final ProductLikeMapper productLikeMapper;

    @Override
    @Transactional
    public boolean likeProduct(Long userId, Long productId) {
        try {
            // 检查是否已经点赞
            if (isUserLikedProduct(userId, productId)) {
                log.warn("用户{}已点赞商品{}", userId, productId);
                return false;
            }

            // 创建点赞记录
            ProductLike productLike = new ProductLike();
            productLike.setUserId(userId);
            productLike.setProductId(productId);
            productLike.setCreateTime(LocalDateTime.now());
            productLike.setUpdateTime(LocalDateTime.now());

            int result = productLikeMapper.insert(productLike);
            log.info("用户{}点赞商品{}，结果：{}", userId, productId, result > 0);
            return result > 0;

        } catch (Exception e) {
            log.error("点赞商品失败，用户ID：{}，商品ID：{}", userId, productId, e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean unlikeProduct(Long userId, Long productId) {
        try {
            int result = productLikeMapper.deleteByUserIdAndProductId(userId, productId);
            log.info("用户{}取消点赞商品{}，结果：{}", userId, productId, result > 0);
            return result > 0;

        } catch (Exception e) {
            log.error("取消点赞商品失败，用户ID：{}，商品ID：{}", userId, productId, e);
            return false;
        }
    }

    @Override
    public boolean isUserLikedProduct(Long userId, Long productId) {
        try {
            int count = productLikeMapper.checkUserLikedProduct(userId, productId);
            return count > 0;
        } catch (Exception e) {
            log.error("检查用户点赞状态失败，用户ID：{}，商品ID：{}", userId, productId, e);
            return false;
        }
    }
}




