package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminLevel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdminLevelMapper extends BaseMapper<AdminLevel> {
    @Select("select * from admin_level where level_name = #{levelName} and deleted = 0")
    AdminLevel findByLevelName(String levelName);
    
    @Select("select * from admin_level where min_sales <= #{salesAmount} and deleted = 0 order by min_sales desc limit 1")
    AdminLevel findBySalesAmount(java.math.BigDecimal salesAmount);
}