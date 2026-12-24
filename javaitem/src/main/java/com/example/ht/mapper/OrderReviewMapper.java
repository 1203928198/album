package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.entity.OrderReview;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 订单评价Mapper
 *
 * @author ysg
 * @date 2026-02-08
 */
@Mapper
public interface OrderReviewMapper extends BaseMapper<OrderReview> {

    /**
     * 根据订单号查询评价
     */
    @Select("SELECT * FROM order_review WHERE order_no = #{orderNo} AND status = 1 ORDER BY create_time DESC")
    List<OrderReview> selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 根据商品ID分页查询评价
     */
    @Select("SELECT * FROM order_review WHERE product_id = #{productId} AND status = 1 ORDER BY is_top DESC, create_time DESC")
    IPage<OrderReview> selectByProductIdPage(Page<OrderReview> page, @Param("productId") Long productId);

    /**
     * 根据店铺ID分页查询评价
     */
    @Select("SELECT * FROM order_review WHERE shop_id = #{shopId} AND status = 1 ORDER BY is_top DESC, create_time DESC")
    IPage<OrderReview> selectByShopIdPage(Page<OrderReview> page, @Param("shopId") Long shopId);

    /**
     * 根据用户ID查询我的评价
     */
    @Select("SELECT * FROM order_review WHERE user_id = #{userId} ORDER BY create_time DESC")
    IPage<OrderReview> selectByUserIdPage(Page<OrderReview> page, @Param("userId") Long userId);

    /**
     * 根据卖家ID查询收到的评价
     */
    @Select("SELECT * FROM order_review WHERE seller_id = #{sellerId} AND status = 1 ORDER BY create_time DESC")
    IPage<OrderReview> selectBySellerIdPage(Page<OrderReview> page, @Param("sellerId") Long sellerId);

    /**
     * 检查订单商品是否已评价
     */
    @Select("SELECT COUNT(*) FROM order_review WHERE order_no = #{orderNo} AND product_id = #{productId}")
    int checkReviewExists(@Param("orderNo") String orderNo, @Param("productId") Long productId);

    /**
     * 统计商品评价数量
     */
    @Select("SELECT COUNT(*) FROM order_review WHERE product_id = #{productId} AND status = 1")
    int countByProductId(@Param("productId") Long productId);

    /**
     * 统计店铺评价数量
     */
    @Select("SELECT COUNT(*) FROM order_review WHERE shop_id = #{shopId} AND status = 1")
    int countByShopId(@Param("shopId") Long shopId);

    /**
     * 计算商品平均评分
     */
    @Select("SELECT AVG(rating) FROM order_review WHERE product_id = #{productId} AND status = 1")
    Double avgRatingByProductId(@Param("productId") Long productId);

    /**
     * 计算店铺平均评分
     */
    @Select("SELECT AVG(rating) FROM order_review WHERE shop_id = #{shopId} AND status = 1")
    Double avgRatingByShopId(@Param("shopId") Long shopId);

    /**
     * 点赞 +1
     */
    @Update("UPDATE order_review SET like_count = like_count + 1 WHERE id = #{id}")
    int incrementLikeCount(@Param("id") Long id);
}
