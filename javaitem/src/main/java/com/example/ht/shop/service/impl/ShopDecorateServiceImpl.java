package com.example.ht.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.shop.entity.ShopDecorate;
import com.example.ht.shop.mapper.ShopDecorateMapper;
import com.example.ht.shop.service.ShopDecorateService;
import com.example.ht.service.ImageThumbnailService;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShopDecorateServiceImpl implements ShopDecorateService {

    private final ShopDecorateMapper shopDecorateMapper;
    private final ImageThumbnailService imageThumbnailService;

    @Override
    public ShopDecorate getByShopId(Long shopId) {
        LambdaQueryWrapper<ShopDecorate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ShopDecorate::getShopId, shopId);
        return shopDecorateMapper.selectOne(wrapper);
    }

    @Override
    public ShopDecorate saveOrUpdate(ShopDecorate shopDecorate) {
        ShopDecorate existing = getByShopId(shopDecorate.getShopId());
        LocalDateTime now = LocalDateTime.now();
        if (existing != null) {
            shopDecorate.setId(existing.getId());
            shopDecorate.setUpdateTime(now);
            shopDecorateMapper.updateById(shopDecorate);
        } else {
            shopDecorate.setCreateTime(now);
            shopDecorate.setUpdateTime(now);
            shopDecorateMapper.insert(shopDecorate);
        }
        preGenerateBackground(shopDecorate.getSignBoard());
        return shopDecorate;
    }

    private void preGenerateBackground(String signBoardJson) {
        if (signBoardJson == null || signBoardJson.trim().isEmpty()) {
            return;
        }
        try {
            String backgroundPath = JSONUtil.parseObj(signBoardJson).getStr("bgFilePath");
            imageThumbnailService.preGenerate(backgroundPath, 720);
        } catch (Exception e) {
            // 装修JSON兼容历史格式，预生成失败不阻断保存。
            log.warn("预生成店铺背景缩略图失败", e);
        }
    }

    @Override
    public void deleteById(Long id) {
        shopDecorateMapper.deleteById(id);
    }
}
