package com.example.ht.service;

import com.example.ht.dto.ProductTextOptimizationResultDTO;
import com.example.ht.product.dto.ProductRequest;

import java.util.List;
import java.util.Map;

/**
 * 多属性商品文案提示优化服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ProductTextOptimizationService {

    /**
     * 优化商品标题
     * 
     * @param productName 原始商品名称
     * @param specList 规格列表
     * @param categoryInfo 分类信息
     * @return 优化后的标题建议
     */
    ProductTextOptimizationResultDTO optimizeProductTitle(
        String productName, 
        List<ProductRequest.SpecInfo> specList,
        List<ProductRequest.CategoryInfo> categoryInfo);

    /**
     * 优化商品描述
     * 
     * @param productDescription 原始商品描述
     * @param productRequest 商品请求信息
     * @return 优化后的描述建议
     */
    ProductTextOptimizationResultDTO optimizeProductDescription(
        String productDescription, 
        ProductRequest productRequest);

    /**
     * 生成规格说明文案
     * 
     * @param specList 规格列表
     * @param specDetailList 规格详情列表
     * @return 规格说明文案
     */
    List<String> generateSpecDescriptions(
        List<ProductRequest.SpecInfo> specList,
        List<ProductRequest.SpecDetailInfo> specDetailList);

    /**
     * 优化规格名称
     * 
     * @param specList 规格列表
     * @return 优化建议
     */
    Map<String, List<String>> optimizeSpecNames(List<ProductRequest.SpecInfo> specList);

    /**
     * 生成购买建议文案
     * 
     * @param productRequest 商品请求
     * @return 购买建议文案列表
     */
    List<String> generatePurchaseSuggestions(ProductRequest productRequest);

    /**
     * 检查文案合规性
     * 
     * @param text 文案内容
     * @return 合规性检查结果
     */
    ProductTextOptimizationResultDTO checkTextCompliance(String text);

    /**
     * 生成SEO友好的关键词
     * 
     * @param productRequest 商品请求
     * @return SEO关键词列表
     */
    List<String> generateSEOKeywords(ProductRequest productRequest);

    /**
     * 优化价格展示文案
     * 
     * @param priceInfo 价格信息
     * @param specDetailList 规格详情列表
     * @return 价格展示优化建议
     */
    List<String> optimizePriceDisplay(
        ProductRequest.PriceInfo priceInfo,
        List<ProductRequest.SpecDetailInfo> specDetailList);

    /**
     * 生成库存提示文案
     * 
     * @param inventory 总库存
     * @param specDetailList 规格详情列表
     * @return 库存提示文案
     */
    List<String> generateInventoryTips(
        Integer inventory,
        List<ProductRequest.SpecDetailInfo> specDetailList);

    /**
     * 获取文案模板建议
     * 
     * @param categoryIds 分类ID列表
     * @param specCount 规格数量
     * @return 文案模板建议
     */
    Map<String, String> getTextTemplates(List<Long> categoryIds, Integer specCount);
}