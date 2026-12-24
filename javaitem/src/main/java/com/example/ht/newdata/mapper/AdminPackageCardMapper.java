package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminPackageCard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AdminPackageCardMapper extends BaseMapper<AdminPackageCard> {
    @Select("select * from admin_package_card where status = #{status}")
    List<AdminPackageCard> findByStatus(Integer status);
    
    @Select("select * from admin_package_card where card_count >= #{minCount} order by card_count desc")
    List<AdminPackageCard> findByCardCountGreaterThan(Integer minCount);
    
    @Select("select * from admin_package_card where package_name = #{packageName}")
    AdminPackageCard findByPackageName(String packageName);
}