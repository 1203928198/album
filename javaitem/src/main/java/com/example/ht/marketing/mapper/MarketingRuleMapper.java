package com.example.ht.marketing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.marketing.entity.MarketingRule;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface MarketingRuleMapper extends BaseMapper<MarketingRule> {
    @Select("SELECT * FROM shop_marketing_rule WHERE activity_id=#{id} ORDER BY threshold,id")
    List<MarketingRule> findByActivity(@Param("id") Long id);
    @Delete("DELETE FROM shop_marketing_rule WHERE activity_id=#{id}")
    int deleteByActivity(@Param("id") Long id);
}
