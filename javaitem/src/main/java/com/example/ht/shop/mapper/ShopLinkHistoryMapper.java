package com.example.ht.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.entity.ShopLinkHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ShopLinkHistoryMapper extends BaseMapper<ShopLinkHistory> {

    @Select("SELECT si.* FROM shop_link_history h " +
            "JOIN shop_info si ON si.id = h.shop_id " +
            "WHERE h.shop_link = #{link} LIMIT 1")
    ShopInfo selectShopByHistoryLink(String link);

    @Select("SELECT * FROM shop_link_history WHERE shop_link = #{link} LIMIT 1")
    ShopLinkHistory selectByShopLink(String link);
}
