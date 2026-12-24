package com.example.ht.marketing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.marketing.entity.MarketingUserCoupon;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface MarketingUserCouponMapper extends BaseMapper<MarketingUserCoupon> {
    @Select("SELECT COUNT(*) FROM shop_marketing_user_coupon WHERE activity_id=#{activityId} AND user_id=#{userId}")
    int countClaims(@Param("activityId") Long activityId,@Param("userId") Long userId);
    @Update("UPDATE shop_marketing_user_coupon SET status='OCCUPIED',order_no=#{orderNo},occupied_at=NOW() WHERE id=#{id} AND user_id=#{userId} AND status='AVAILABLE'")
    int occupy(@Param("id") Long id,@Param("userId") Long userId,@Param("orderNo") String orderNo);
    @Update("UPDATE shop_marketing_user_coupon SET status='REDEEMED',redeemed_at=NOW() WHERE id=#{id} AND order_no=#{orderNo} AND status='OCCUPIED'")
    int redeem(@Param("id") Long id,@Param("orderNo") String orderNo);
}
