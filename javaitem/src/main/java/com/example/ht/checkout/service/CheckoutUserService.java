package com.example.ht.checkout.service;

import com.example.ht.checkout.dto.ShopInfoDTO;

/**
 * 收银台用户服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface CheckoutUserService {
    
    /**
     * 查询商家信息
     * 
     * @param shopUserId 商家用户ID
     * @return 商家信息（包含用户名和头像链接）
     */
    ShopInfoDTO getShopInfo(Long shopUserId);
}
