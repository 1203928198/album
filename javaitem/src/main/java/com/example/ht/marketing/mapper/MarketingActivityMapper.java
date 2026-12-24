package com.example.ht.marketing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.marketing.entity.MarketingActivity;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface MarketingActivityMapper extends BaseMapper<MarketingActivity> {
    @Select("SELECT * FROM shop_marketing_activity WHERE share_token=#{token}")
    MarketingActivity findByShareToken(@Param("token") String token);
    @Select("SELECT * FROM shop_marketing_activity WHERE id=#{id} FOR UPDATE")
    MarketingActivity lockById(@Param("id") Long id);
    @Update("UPDATE shop_marketing_activity SET starts_at=#{startsAt},ends_at=#{endsAt},per_user_limit=#{perUserLimit},ended=#{ended},updated_at=NOW(),version=version+1 WHERE id=#{id}")
    int syncProductSeckill(MarketingActivity activity);
    @Update("UPDATE shop_marketing_activity SET issued_count=issued_count+1 WHERE id=#{id} AND issued_count<issue_total AND ended=0")
    int incrementIssued(@Param("id") Long id);
}
