package com.example.ht.service;

import com.example.ht.dto.ProductSpecValidationResultDTO;
import com.example.ht.product.dto.ProductRequest;

import java.util.List;

/**
 * 大规格商品规格校验服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ProductSpecValidationService {

    /**
     * 校验商品规格配置
     * 
     * @param productRequest 商品请求
     * @return 校验结果
     */
    ProductSpecValidationResultDTO validateProductSpecs(ProductRequest productRequest);

    /**
     * 校验规格组合数量限制
     * 
     * @param specList 规格列表
     * @param specDetailList 规格详情列表
     * @return 校验结果
     */
    ProductSpecValidationResultDTO validateSpecCombinationLimit(
        List<ProductRequest.SpecInfo> specList, 
        List<ProductRequest.SpecDetailInfo> specDetailList);

    /**
     * 校验规格命名规范
     * 
     * @param specList 规格列表
     * @return 校验结果
     */
    ProductSpecValidationResultDTO validateSpecNaming(List<ProductRequest.SpecInfo> specList);

    /**
     * 校验规格价格合理性
     * 
     * @param specDetailList 规格详情列表
     * @param basePrice 基础价格
     * @return 校验结果
     */
    ProductSpecValidationResultDTO validateSpecPricing(
        List<ProductRequest.SpecDetailInfo> specDetailList, 
        java.math.BigDecimal basePrice);

    /**
     * 校验规格库存配置
     * 
     * @param specDetailList 规格详情列表
     * @param totalInventory 总库存
     * @return 校验结果
     */
    ProductSpecValidationResultDTO validateSpecInventory(
        List<ProductRequest.SpecDetailInfo> specDetailList, 
        Integer totalInventory);

    /**
     * 生成规格组合建议
     * 
     * @param specList 规格列表
     * @return 建议的规格组合配置
     */
    List<ProductRequest.SpecDetailInfo> generateSpecCombinationSuggestions(
        List<ProductRequest.SpecInfo> specList);

    /**
     * 校验规格完整性
     * 
     * @param specList 规格列表
     * @param specDetailList 规格详情列表
     * @return 校验结果
     */
    ProductSpecValidationResultDTO validateSpecCompleteness(
        List<ProductRequest.SpecInfo> specList, 
        List<ProductRequest.SpecDetailInfo> specDetailList);

    /**
     * 获取规格配置优化建议
     * 
     * @param productRequest 商品请求
     * @return 优化建议
     */
    List<String> getSpecOptimizationSuggestions(ProductRequest productRequest);
}