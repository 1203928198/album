package com.example.ht.checkout.service.impl;

import com.example.ht.checkout.dto.ShopInfoDTO;
import com.example.ht.checkout.service.CheckoutUserService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 收银台用户服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckoutUserServiceImpl implements CheckoutUserService {
    
    private final UserMapper userMapper;
    
    @Override
    public ShopInfoDTO getShopInfo(Long shopUserId) {
        if (shopUserId == null) {
            log.warn("查询商家信息失败：商家用户ID为空");
            return null;
        }
        
        log.info("查询商家信息：shopUserId={}", shopUserId);
        
        // 查询用户信息
        User user = userMapper.selectById(shopUserId);
        if (user == null) {
            log.warn("查询商家信息失败：用户不存在，userId={}", shopUserId);
            return null;
        }
        
        // 构建返回结果
        String nickname = user.getNickname();
        String avatarUrl = user.getAvatarUrl();
        
        ShopInfoDTO result = ShopInfoDTO.builder()
                .shopUserId(shopUserId)
                .nickname(nickname)
                .avatarUrl(avatarUrl)
                .build();
        
        log.info("查询商家信息成功：shopUserId={}, nickname={}", shopUserId, nickname);
        return result;
    }
}
