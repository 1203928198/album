package com.example.ht.marketing.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.marketing.entity.MarketingSeckillUsage;
import org.apache.ibatis.annotations.*;
@Mapper
public interface MarketingSeckillUsageMapper extends BaseMapper<MarketingSeckillUsage> {
    @Select("SELECT COALESCE(MAX(quantity),0) FROM shop_marketing_seckill_usage WHERE activity_id=#{activityId} AND user_id=#{userId}")
    long usedQuantity(@Param("activityId") Long activityId,@Param("userId") Long userId);
    @Select("SELECT quantity FROM shop_marketing_seckill_usage WHERE activity_id=#{activityId} AND user_id=#{userId} FOR UPDATE")
    Long lockUsedQuantity(@Param("activityId") Long activityId,@Param("userId") Long userId);
    @Insert("INSERT INTO shop_marketing_seckill_usage(activity_id,user_id,quantity) VALUES(#{activityId},#{userId},#{quantity}) ON DUPLICATE KEY UPDATE quantity=quantity+VALUES(quantity)")
    int addQuantity(@Param("activityId") Long activityId,@Param("userId") Long userId,@Param("quantity") Long quantity);
    @Select("SELECT COALESCE(MAX(quantity),0) FROM shop_marketing_seckill_product_usage WHERE activity_id=#{activityId} AND product_id=#{productId} AND user_id=#{userId}")
    long usedProductQuantity(@Param("activityId") Long activityId,@Param("productId") Long productId,@Param("userId") Long userId);
    @Select("SELECT quantity FROM shop_marketing_seckill_product_usage WHERE activity_id=#{activityId} AND product_id=#{productId} AND user_id=#{userId} FOR UPDATE")
    Long lockUsedProductQuantity(@Param("activityId") Long activityId,@Param("productId") Long productId,@Param("userId") Long userId);
    @Insert("INSERT INTO shop_marketing_seckill_product_usage(activity_id,product_id,user_id,quantity) VALUES(#{activityId},#{productId},#{userId},#{quantity}) ON DUPLICATE KEY UPDATE quantity=quantity+VALUES(quantity)")
    int addProductQuantity(@Param("activityId") Long activityId,@Param("productId") Long productId,@Param("userId") Long userId,@Param("quantity") Long quantity);
}
