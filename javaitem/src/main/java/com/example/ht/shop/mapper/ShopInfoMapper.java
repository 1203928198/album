package com.example.ht.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.shop.entity.ShopInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ShopInfoMapper extends BaseMapper<ShopInfo> {
    @Select("SELECT * FROM shop_info WHERE shop_link = #{link} LIMIT 1")
    ShopInfo selectByLink(String link);
}

