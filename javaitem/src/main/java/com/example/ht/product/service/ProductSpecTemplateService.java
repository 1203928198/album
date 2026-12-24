package com.example.ht.product.service;

import com.example.ht.product.dto.ProductSpecRequest;
import com.example.ht.product.dto.SpecTemplateDTO;
import com.example.ht.product.dto.SpecTemplateDetailDTO;


public interface ProductSpecTemplateService {

    // 保存模板（创建或更新，每个用户只有一个）
    void saveTemplate(Long userId, SpecTemplateDTO templateDTO);

    // 从商品规格保存到模板（覆盖现有）
    void saveTemplateFromProduct(Long userId, Long productId, String templateName);

    // 获取我的模板
    SpecTemplateDetailDTO getMyTemplate(Long userId);

    // 应用我的模板到商品
    ProductSpecRequest applyMyTemplateToProduct(Long productId, Long userId);

    // 删除我的模板
    boolean deleteMyTemplate(Long userId);

    // 检查是否有模板
    boolean hasTemplate(Long userId);
}