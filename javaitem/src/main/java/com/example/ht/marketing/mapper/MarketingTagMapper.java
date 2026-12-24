package com.example.ht.marketing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.marketing.entity.MarketingTag;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface MarketingTagMapper extends BaseMapper<MarketingTag> {
    @Select("SELECT tag_id FROM shop_marketing_tag WHERE activity_id=#{id} ORDER BY id")
    List<Long> findTagIds(@Param("id") Long id);
    @Delete("DELETE FROM shop_marketing_tag WHERE activity_id=#{id}")
    int deleteByActivity(@Param("id") Long id);
}
