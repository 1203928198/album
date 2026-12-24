package com.example.ht.marketing.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.marketing.entity.MarketingOrderSnapshot;
import org.apache.ibatis.annotations.*;
@Mapper
public interface MarketingOrderSnapshotMapper extends BaseMapper<MarketingOrderSnapshot> {
    @Select("SELECT * FROM shop_marketing_order_snapshot WHERE order_no=#{orderNo}")
    MarketingOrderSnapshot findByOrder(@Param("orderNo") String orderNo);
    @Select("SELECT * FROM shop_marketing_order_snapshot WHERE order_no=#{orderNo} FOR UPDATE")
    MarketingOrderSnapshot lockByOrder(@Param("orderNo") String orderNo);
    @Update("UPDATE shop_marketing_order_snapshot SET paid_at=NOW() WHERE order_no=#{orderNo} AND paid_at IS NULL")
    int markPaid(@Param("orderNo") String orderNo);
}
