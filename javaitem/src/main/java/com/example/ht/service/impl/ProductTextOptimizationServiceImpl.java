package com.example.ht.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.example.ht.dto.ProductTextOptimizationResultDTO;
import com.example.ht.product.dto.ProductRequest;
import com.example.ht.service.ProductTextOptimizationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 多属性商品文案提示优化服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
public class ProductTextOptimizationServiceImpl implements ProductTextOptimizationService {

    // 敏感词列表（示例）
    private static final Set<String> SENSITIVE_WORDS = new HashSet<>(Arrays.asList(
        "最好", "第一", "唯一", "绝对", "100%", "保证", "承诺", "永久", "终身"
    ));

    // 推荐关键词模板
    private static final Map<String, List<String>> CATEGORY_KEYWORDS;
    static {
        Map<String, List<String>> tempMap = new HashMap<>();
        tempMap.put("服装", Arrays.asList("时尚", "舒适", "优质", "百搭", "潮流"));
        tempMap.put("数码", Arrays.asList("高性能", "智能", "便携", "耐用", "创新"));
        tempMap.put("家居", Arrays.asList("实用", "美观", "环保", "舒适", "品质"));
        CATEGORY_KEYWORDS = Collections.unmodifiableMap(tempMap);
    }

    @Override
    public ProductTextOptimizationResultDTO optimizeProductTitle(
            String productName, 
            List<ProductRequest.SpecInfo> specList,
            List<ProductRequest.CategoryInfo> categoryInfo) {
        
        log.info("开始优化商品标题：{}", productName);
        
        ProductTextOptimizationResultDTO result = new ProductTextOptimizationResultDTO();
        result.setSuccess(true);
        result.setOriginalText(productName);
        result.setOptimizationType(1);
        result.setSuggestions(new ArrayList<>());
        result.setOptimizedTexts(new ArrayList<>());
        
        try {
            // 分析原始标题
            int originalLength = StrUtil.length(productName);
            result.setOptimizationScore(calculateTitleScore(productName, specList));
            
            // 生成优化建议
            List<String> optimizedTitles = generateOptimizedTitles(productName, specList, categoryInfo);
            result.setOptimizedTexts(optimizedTitles);
            
            // 添加优化建议
            if (originalLength < 10) {
                ProductTextOptimizationResultDTO.OptimizationSuggestionDTO suggestion = 
                    new ProductTextOptimizationResultDTO.OptimizationSuggestionDTO();
                suggestion.setSuggestionType(1);
                suggestion.setTitle("标题长度优化");
                suggestion.setContent("建议标题长度在10-30字符之间，当前长度较短，可添加关键属性信息");
                suggestion.setPriority(2);
                suggestion.setExpectedEffect("提高搜索匹配度和用户点击率");
                suggestion.setExample(productName + " 多规格可选 高品质");
                result.getSuggestions().add(suggestion);
            }
            
            if (originalLength > 50) {
                ProductTextOptimizationResultDTO.OptimizationSuggestionDTO suggestion = 
                    new ProductTextOptimizationResultDTO.OptimizationSuggestionDTO();
                suggestion.setSuggestionType(1);
                suggestion.setTitle("标题长度优化");
                suggestion.setContent("标题过长可能影响显示效果，建议控制在50字符以内");
                suggestion.setPriority(1);
                suggestion.setExpectedEffect("提高标题显示完整性");
                result.getSuggestions().add(suggestion);
            }
            
            // 规格相关建议
            if (CollUtil.isNotEmpty(specList) && specList.size() > 2) {
                ProductTextOptimizationResultDTO.OptimizationSuggestionDTO suggestion = 
                    new ProductTextOptimizationResultDTO.OptimizationSuggestionDTO();
                suggestion.setSuggestionType(2);
                suggestion.setTitle("多规格标识");
                suggestion.setContent("商品有多个规格，建议在标题中体现多样性");
                suggestion.setPriority(2);
                suggestion.setExpectedEffect("突出商品的选择丰富性");
                suggestion.setExample(productName + " 多种规格可选");
                result.getSuggestions().add(suggestion);
            }
            
            // 生成统计信息
            result.setStatistics(generateTextStatistics(productName));
            
            log.info("商品标题优化完成，生成{}个建议", result.getSuggestions().size());
            
        } catch (Exception e) {
            log.error("优化商品标题失败", e);
            result.setSuccess(false);
        }
        
        return result;
    }

    @Override
    public ProductTextOptimizationResultDTO optimizeProductDescription(
            String productDescription, 
            ProductRequest productRequest) {
        
        log.info("开始优化商品描述，原描述长度：{}", StrUtil.length(productDescription));
        
        ProductTextOptimizationResultDTO result = new ProductTextOptimizationResultDTO();
        result.setSuccess(true);
        result.setOriginalText(productDescription);
        result.setOptimizationType(2);
        result.setSuggestions(new ArrayList<>());
        result.setOptimizedTexts(new ArrayList<>());
        
        try {
            // 计算优化分数
            result.setOptimizationScore(calculateDescriptionScore(productDescription, productRequest));
            
            // 生成优化版本
            List<String> optimizedDescriptions = generateOptimizedDescriptions(productDescription, productRequest);
            result.setOptimizedTexts(optimizedDescriptions);
            
            // 生成优化建议
            generateDescriptionSuggestions(productDescription, productRequest, result);
            
            // 合规性检查
            result.setComplianceResult(checkCompliance(productDescription));
            
            // SEO评分
            result.setSeoScore(calculateSEOScore(productDescription, productRequest));
            
            // 统计信息
            result.setStatistics(generateTextStatistics(productDescription));
            
            log.info("商品描述优化完成，优化分数：{}", result.getOptimizationScore());
            
        } catch (Exception e) {
            log.error("优化商品描述失败", e);
            result.setSuccess(false);
        }
        
        return result;
    }

    @Override
    public List<String> generateSpecDescriptions(
            List<ProductRequest.SpecInfo> specList,
            List<ProductRequest.SpecDetailInfo> specDetailList) {
        
        log.info("生成规格说明文案，规格数量：{}", CollUtil.size(specList));
        
        List<String> descriptions = new ArrayList<>();
        
        if (CollUtil.isEmpty(specList)) {
            return descriptions;
        }
        
        try {
            // 为每个规格生成说明
            for (ProductRequest.SpecInfo spec : specList) {
                StringBuilder desc = new StringBuilder();
                desc.append("【").append(spec.getTitle()).append("】");
//                desc.append("【").append(spec.getKey()).append(":").append(spec.getTitle()).append("】");
                
                if (CollUtil.isNotEmpty(spec.getChildren())) {
                    List<String> options = spec.getChildren().stream()
                        .map(ProductRequest.SpecOption::getName)
                        .collect(Collectors.toList());
                    
                    if (options.size() <= 3) {
                        desc.append("：").append(String.join("、", options));
                    } else {
                        desc.append("：").append(String.join("、", options.subList(0, 3)))
                            .append("等").append(options.size()).append("种选择");
                    }
                }
                
                descriptions.add(desc.toString());
            }
            
            // 添加总体说明
            if (specList.size() > 1) {
                descriptions.add(String.format("本商品提供%d种规格选择，满足不同需求", specList.size()));
            }
            
            // 添加选购建议
            descriptions.add("请根据个人需求选择合适的规格，如有疑问可咨询客服");
            
        } catch (Exception e) {
            log.error("生成规格说明文案失败", e);
        }
        
        return descriptions;
    }

    @Override
    public Map<String, List<String>> optimizeSpecNames(List<ProductRequest.SpecInfo> specList) {
        Map<String, List<String>> optimizations = new HashMap<>();
        
        if (CollUtil.isEmpty(specList)) {
            return optimizations;
        }
        
        for (ProductRequest.SpecInfo spec : specList) {
            List<String> suggestions = new ArrayList<>();
            String specName = spec.getTitle();
            
            // 检查规格名称是否过于简单
            if (StrUtil.length(specName) < 2) {
                suggestions.add("规格名称过短，建议使用更具描述性的名称");
                suggestions.add("示例：将 '色' 改为 '颜色'，将 '码' 改为 '尺码'");
            }
            
            // 检查是否包含常见优化建议
            if (specName.equals("颜色") && CollUtil.isNotEmpty(spec.getChildren())) {
                suggestions.add("建议在颜色描述中加入情感词汇，如：经典黑、优雅白、活力红");
            }
            
            if (specName.equals("尺寸") || specName.equals("大小")) {
                suggestions.add("建议提供详细的尺寸说明，帮助用户选择");
                suggestions.add("可以添加适用人群说明，如：S码适合身高160-165cm");
            }
            
            if (CollUtil.isNotEmpty(suggestions)) {
                optimizations.put(specName, suggestions);
            }
        }
        
        return optimizations;
    }

    @Override
    public List<String> generatePurchaseSuggestions(ProductRequest productRequest) {
        List<String> suggestions = new ArrayList<>();
        
        try {
            // 基于规格数量的建议
            if (CollUtil.isNotEmpty(productRequest.getSpecList())) {
                int specCount = productRequest.getSpecList().size();
                if (specCount > 2) {
                    suggestions.add("本商品规格丰富，建议仔细查看规格说明后选择");
                    suggestions.add("不同规格可能在价格和库存上有差异，请留意选择");
                }
            }
            
            // 基于价格的建议
            if (productRequest.getPrice() != null && productRequest.getPrice().getPrice() != null) {
                BigDecimal price = productRequest.getPrice().getMinPrice();
                if (price.compareTo(new BigDecimal("100")) > 0) {
                    suggestions.add("建议添加到购物车后一起结算，可能享受满减优惠");
                }
            }
            
            // 基于库存的建议
            if (productRequest.getInventory() != null) {
                if (productRequest.getInventory() < 10) {
                    suggestions.add("库存有限，建议尽快下单");
                } else if (productRequest.getInventory() > 100) {
                    suggestions.add("库存充足，可放心选购");
                }
            }
            
            // 通用建议
            suggestions.add("如对商品有任何疑问，欢迎咨询客服");
            suggestions.add("支持7天无理由退换货，购买无忧");
            
        } catch (Exception e) {
            log.error("生成购买建议失败", e);
        }
        
        return suggestions;
    }

    @Override
    public ProductTextOptimizationResultDTO checkTextCompliance(String text) {
        ProductTextOptimizationResultDTO result = new ProductTextOptimizationResultDTO();
        result.setOriginalText(text);
        result.setOptimizationType(4);
        
        ProductTextOptimizationResultDTO.ComplianceCheckDTO compliance = 
            new ProductTextOptimizationResultDTO.ComplianceCheckDTO();
        compliance.setViolations(new ArrayList<>());
        compliance.setSensitiveWords(new ArrayList<>());
        compliance.setImprovementSuggestions(new ArrayList<>());
        
        // 检查敏感词
        for (String sensitiveWord : SENSITIVE_WORDS) {
            if (text.contains(sensitiveWord)) {
                compliance.getSensitiveWords().add(sensitiveWord);
                compliance.getViolations().add("包含敏感词：" + sensitiveWord);
            }
        }
        
        // 检查极端表述
        Pattern extremePattern = Pattern.compile("(绝对|一定|保证|承诺|永远|永久|100%)");
        if (extremePattern.matcher(text).find()) {
            compliance.getViolations().add("包含极端表述，可能违反广告法");
        }
        
        // 设置合规状态
        compliance.setCompliant(compliance.getViolations().isEmpty());
        compliance.setRiskLevel(compliance.getViolations().isEmpty() ? 1 : 
            (compliance.getViolations().size() > 2 ? 3 : 2));
        
        // 生成改进建议
        if (!compliance.getCompliant()) {
            compliance.getImprovementSuggestions().add("删除或替换敏感词汇");
            compliance.getImprovementSuggestions().add("使用更客观的描述方式");
            compliance.getImprovementSuggestions().add("避免绝对化表述");
        }
        
        result.setComplianceResult(compliance);
        result.setSuccess(true);
        
        return result;
    }

    @Override
    public List<String> generateSEOKeywords(ProductRequest productRequest) {
        Set<String> keywords = new HashSet<>();
        
        try {
            // 从商品名称提取关键词
            if (StrUtil.isNotBlank(productRequest.getName())) {
                keywords.addAll(extractKeywordsFromText(productRequest.getName()));
            }
            
            // 从分类信息提取关键词
            if (CollUtil.isNotEmpty(productRequest.getCategoryList())) {
                for (ProductRequest.CategoryInfo category : productRequest.getCategoryList()) {
                    if (StrUtil.isNotBlank(category.getName())) {
                        keywords.add(category.getName());
                        // 添加相关推荐关键词
                        List<String> relatedKeywords = CATEGORY_KEYWORDS.get(category.getName());
                        if (relatedKeywords != null) {
                            keywords.addAll(relatedKeywords);
                        }
                    }
                }
            }
            
            // 从规格信息提取关键词
            if (CollUtil.isNotEmpty(productRequest.getSpecList())) {
                for (ProductRequest.SpecInfo spec : productRequest.getSpecList()) {
                    keywords.add(spec.getTitle());
                    keywords.add(spec.getKey());
                    if (CollUtil.isNotEmpty(spec.getChildren())) {
                        spec.getChildren().stream()
                            .map(ProductRequest.SpecOption::getName)
                            .forEach(keywords::add);
                    }
                }
            }
            
            // 添加通用关键词
            keywords.addAll(Arrays.asList("正品", "包邮", "优质", "热销", "推荐"));
            
        } catch (Exception e) {
            log.error("生成SEO关键词失败", e);
        }
        
        return new ArrayList<>(keywords);
    }

    @Override
    public List<String> optimizePriceDisplay(
            ProductRequest.PriceInfo priceInfo,
            List<ProductRequest.SpecDetailInfo> specDetailList) {
        
        List<String> optimizations = new ArrayList<>();
        
        if (priceInfo == null || priceInfo.getPrice() == null) {
            return optimizations;
        }
        
        try {
            BigDecimal basePrice = priceInfo.getMinPrice();
            
            // 如果有规格详情，分析价格范围
            if (CollUtil.isNotEmpty(specDetailList)) {
                List<BigDecimal> prices = specDetailList.stream()
                    .filter(detail -> detail.getPrice() != null)
                    .map(ProductRequest.SpecDetailInfo::getPrice)
                    .collect(Collectors.toList());
                
                if (!prices.isEmpty()) {
                    BigDecimal minPrice = prices.stream().min(BigDecimal::compareTo).orElse(basePrice);
                    BigDecimal maxPrice = prices.stream().max(BigDecimal::compareTo).orElse(basePrice);
                    
                    if (minPrice.compareTo(maxPrice) != 0) {
                        optimizations.add(String.format("价格区间：¥%.2f - ¥%.2f", minPrice, maxPrice));
                        optimizations.add("不同规格价格不同，请选择规格查看具体价格");
                    }
                }
            }
            
            // 价格展示建议
            optimizations.add("建议突出显示优惠价格");
            optimizations.add("可以添加'限时特价'等促销标识");
            
            if (basePrice.compareTo(new BigDecimal("99")) > 0) {
                optimizations.add("价格较高，建议突出商品的价值点");
            }
            
        } catch (Exception e) {
            log.error("优化价格展示失败", e);
        }
        
        return optimizations;
    }

    @Override
    public List<String> generateInventoryTips(
            Integer inventory,
            List<ProductRequest.SpecDetailInfo> specDetailList) {
        
        List<String> tips = new ArrayList<>();
        
        if (inventory == null) {
            return tips;
        }
        
        try {
            // 总库存提示
            if (inventory <= 5) {
                tips.add("库存紧张，仅剩" + inventory + "件，请尽快下单");
            } else if (inventory <= 20) {
                tips.add("库存有限，建议尽快购买");
            } else {
                tips.add("库存充足，可放心选购");
            }
            
            // 规格库存提示
            if (CollUtil.isNotEmpty(specDetailList)) {
//                boolean hasLowStock = specDetailList.stream()
//                    .anyMatch(detail -> detail.getInventory() != null && detail.getInventory() <= 5);
                
//                if (hasLowStock) {
//                    tips.add("部分规格库存较少，建议优先选择或考虑其他规格");
//                }
            }
            
            // 购买建议
            tips.add("库存信息实时更新，以下单时显示为准");
            
        } catch (Exception e) {
            log.error("生成库存提示失败", e);
        }
        
        return tips;
    }

    @Override
    public Map<String, String> getTextTemplates(List<Long> categoryIds, Integer specCount) {
        Map<String, String> templates = new HashMap<>();
        
        // 根据规格数量提供不同模板
        if (specCount != null && specCount > 3) {
            templates.put("标题模板", "{商品名称} 【多规格可选】 {关键特点}");
            templates.put("描述模板", "{商品介绍}\n\n【规格选择】\n{规格说明}\n\n【购买须知】\n{注意事项}");
        } else {
            templates.put("标题模板", "{商品名称} {关键特点} {品质描述}");
            templates.put("描述模板", "{商品介绍}\n\n{特点说明}\n\n{购买保障}");
        }
        
        templates.put("规格说明模板", "本商品提供多种规格选择，请根据需要选择合适规格");
        templates.put("购买提示模板", "如有疑问请咨询客服，支持7天无理由退换");
        
        return templates;
    }

    // 私有辅助方法
    
    private Integer calculateTitleScore(String title, List<ProductRequest.SpecInfo> specList) {
        int score = 50; // 基础分
        
        int length = StrUtil.length(title);
        if (length >= 10 && length <= 30) {
            score += 20; // 长度合适
        } else if (length > 30) {
            score -= 10; // 过长扣分
        }
        
        if (CollUtil.isNotEmpty(specList) && title.contains("规格")) {
            score += 10; // 包含规格信息
        }
        
        return Math.min(100, Math.max(0, score));
    }
    
    private Integer calculateDescriptionScore(String description, ProductRequest productRequest) {
        int score = 50; // 基础分
        
        int length = StrUtil.length(description);
        if (length >= 100 && length <= 1000) {
            score += 30; // 长度合适
        }
        
        if (description.contains("规格") || description.contains("选择")) {
            score += 10; // 包含规格说明
        }
        
        return Math.min(100, Math.max(0, score));
    }
    
    private List<String> generateOptimizedTitles(
            String originalTitle, 
            List<ProductRequest.SpecInfo> specList,
            List<ProductRequest.CategoryInfo> categoryInfo) {
        
        List<String> optimized = new ArrayList<>();
        
        // 添加规格标识
        if (CollUtil.isNotEmpty(specList) && specList.size() > 1) {
            optimized.add(originalTitle + " 多规格可选");
            optimized.add(originalTitle + " " + specList.size() + "种选择");
        }
        
        // 添加品质标识
        optimized.add(originalTitle + " 精选优质");
        optimized.add(originalTitle + " 热销推荐");
        
        return optimized;
    }
    
    private List<String> generateOptimizedDescriptions(String originalDescription, ProductRequest productRequest) {
        List<String> optimized = new ArrayList<>();
        
        StringBuilder enhanced = new StringBuilder(originalDescription);
        
        // 添加规格说明
        if (CollUtil.isNotEmpty(productRequest.getSpecList())) {
            enhanced.append("\n\n【规格选择】\n");
            enhanced.append("本商品提供多种规格，请根据需要选择合适的规格。");
        }
        
        // 添加购买保障
        enhanced.append("\n\n【购买保障】\n");
        enhanced.append("• 正品保证，假一赔十\n");
        enhanced.append("• 7天无理由退换货\n");
        enhanced.append("• 全国包邮，快速发货");
        
        optimized.add(enhanced.toString());
        
        return optimized;
    }
    
    private void generateDescriptionSuggestions(
            String description, 
            ProductRequest productRequest, 
            ProductTextOptimizationResultDTO result) {
        
        int length = StrUtil.length(description);
        
        if (length < 50) {
            ProductTextOptimizationResultDTO.OptimizationSuggestionDTO suggestion = 
                new ProductTextOptimizationResultDTO.OptimizationSuggestionDTO();
            suggestion.setSuggestionType(1);
            suggestion.setTitle("描述长度优化");
            suggestion.setContent("商品描述过短，建议补充更多产品特点和使用场景");
            suggestion.setPriority(1);
            result.getSuggestions().add(suggestion);
        }
        
        if (CollUtil.isNotEmpty(productRequest.getSpecList()) && !description.contains("规格")) {
            ProductTextOptimizationResultDTO.OptimizationSuggestionDTO suggestion = 
                new ProductTextOptimizationResultDTO.OptimizationSuggestionDTO();
            suggestion.setSuggestionType(3);
            suggestion.setTitle("规格说明优化");
            suggestion.setContent("建议在描述中添加规格选择说明");
            suggestion.setPriority(2);
            result.getSuggestions().add(suggestion);
        }
    }
    
    private ProductTextOptimizationResultDTO.ComplianceCheckDTO checkCompliance(String text) {
        ProductTextOptimizationResultDTO.ComplianceCheckDTO compliance = 
            new ProductTextOptimizationResultDTO.ComplianceCheckDTO();
        
        compliance.setViolations(new ArrayList<>());
        compliance.setSensitiveWords(new ArrayList<>());
        compliance.setImprovementSuggestions(new ArrayList<>());
        
        // 检查敏感词
        for (String word : SENSITIVE_WORDS) {
            if (text.contains(word)) {
                compliance.getSensitiveWords().add(word);
                compliance.getViolations().add("包含敏感词：" + word);
            }
        }
        
        compliance.setCompliant(compliance.getViolations().isEmpty());
        compliance.setRiskLevel(compliance.getViolations().isEmpty() ? 1 : 2);
        
        return compliance;
    }
    
    private ProductTextOptimizationResultDTO.SEOScoreDTO calculateSEOScore(String text, ProductRequest productRequest) {
        ProductTextOptimizationResultDTO.SEOScoreDTO seo = 
            new ProductTextOptimizationResultDTO.SEOScoreDTO();
        
        seo.setTotalScore(75); // 模拟分数
        seo.setKeywordDensityScore(80);
        seo.setTitleOptimizationScore(70);
        seo.setDescriptionOptimizationScore(75);
        seo.setSuggestedKeywords(generateSEOKeywords(productRequest));
        seo.setSeoSuggestions(Arrays.asList("增加关键词密度", "优化标题结构", "添加长尾关键词"));
        
        return seo;
    }
    
    private ProductTextOptimizationResultDTO.TextStatisticsDTO generateTextStatistics(String text) {
        ProductTextOptimizationResultDTO.TextStatisticsDTO stats = 
            new ProductTextOptimizationResultDTO.TextStatisticsDTO();
        
        stats.setTotalCharacters(StrUtil.length(text));
        stats.setTotalWords(text.split("\\s+").length);
        stats.setTotalSentences(text.split("[。！？]").length);
        stats.setTotalParagraphs(text.split("\n").length);
        stats.setReadabilityScore(85);
        stats.setSentimentTendency(1); // 正面
        stats.setKeywordFrequency(new HashMap<>());
        
        return stats;
    }
    
    private List<String> extractKeywordsFromText(String text) {
        // 简单的关键词提取，实际项目中可以使用更复杂的NLP算法
        return Arrays.stream(text.split("[\\s\\p{Punct}]+"))
            .filter(word -> word.length() > 1)
            .distinct()
            .collect(Collectors.toList());
    }
}