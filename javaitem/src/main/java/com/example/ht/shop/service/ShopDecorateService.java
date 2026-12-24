package com.example.ht.shop.service;

import com.example.ht.shop.entity.ShopDecorate;

public interface ShopDecorateService {

    /**
     * 根据店铺ID获取装修配置
     */
    ShopDecorate getByShopId(Long shopId);

    /**
     * 保存或更新装修配置（按 shopId upsert）
     */
    ShopDecorate saveOrUpdate(ShopDecorate shopDecorate);

    /**
     * 根据ID删除装修配置
     */
    void deleteById(Long id);
}
