package com.example.ht.marketing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.marketing.entity.MarketingProduct;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface MarketingProductMapper extends BaseMapper<MarketingProduct> {
    @Select("SELECT product_id FROM shop_marketing_product WHERE activity_id=#{id} ORDER BY id")
    List<Long> findProductIds(@Param("id") Long id);
    @Select("SELECT * FROM shop_marketing_product WHERE activity_id=#{id} ORDER BY id")
    List<MarketingProduct> findByActivity(@Param("id") Long id);
    @Select("SELECT * FROM shop_marketing_product WHERE activity_id=#{id} ORDER BY id FOR UPDATE")
    List<MarketingProduct> lockByActivity(@Param("id") Long id);
    @Update("UPDATE shop_marketing_product SET seckill_price=#{seckillPrice},seckill_starts_at=#{seckillStartsAt},seckill_ends_at=#{seckillEndsAt},seckill_per_user_limit=#{seckillPerUserLimit},seckill_ended=#{seckillEnded} WHERE id=#{id}")
    int updateSeckill(MarketingProduct row);
    @Delete("DELETE FROM shop_marketing_product WHERE activity_id=#{id}")
    int deleteByActivity(@Param("id") Long id);
}
