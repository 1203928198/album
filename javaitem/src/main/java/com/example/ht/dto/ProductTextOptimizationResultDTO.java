package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 商品文案优化结果DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "商品文案优化结果")
public class ProductTextOptimizationResultDTO {

    @Schema(description = "优化是否成功")
    private Boolean success;

    @Schema(description = "原始文案")
    private String originalText;

    @Schema(description = "优化后的文案建议列表")
    private List<String> optimizedTexts;

    @Schema(description = "优化类型：1-标题优化，2-描述优化，3-规格说明，4-合规检查")
    private Integer optimizationType;

    @Schema(description = "优化分数（1-100）")
    private Integer optimizationScore;

    @Schema(description = "优化建议")
    private List<OptimizationSuggestionDTO> suggestions;

    @Schema(description = "合规性检查结果")
    private ComplianceCheckDTO complianceResult;

    @Schema(description = "SEO评分")
    private SEOScoreDTO seoScore;

    @Schema(description = "文案统计信息")
    private TextStatisticsDTO statistics;

    /**
     * 优化建议DTO
     */
    @Data
    @Schema(description = "优化建议")
    public static class OptimizationSuggestionDTO {
        @Schema(description = "建议类型：1-长度优化，2-关键词优化，3-结构优化，4-情感优化")
        private Integer suggestionType;

        @Schema(description = "建议标题")
        private String title;

        @Schema(description = "建议内容")
        private String content;

        @Schema(description = "优先级：1-高，2-中，3-低")
        private Integer priority;

        @Schema(description = "预期效果")
        private String expectedEffect;

        @Schema(description = "示例文案")
        private String example;
    }

    /**
     * 合规性检查DTO
     */
    @Data
    @Schema(description = "合规性检查结果")
    public static class ComplianceCheckDTO {
        @Schema(description = "是否合规")
        private Boolean compliant;

        @Schema(description = "违规项列表")
        private List<String> violations;

        @Schema(description = "敏感词列表")
        private List<String> sensitiveWords;

        @Schema(description = "风险等级：1-低，2-中，3-高")
        private Integer riskLevel;

        @Schema(description = "整改建议")
        private List<String> improvementSuggestions;
    }

    /**
     * SEO评分DTO
     */
    @Data
    @Schema(description = "SEO评分")
    public static class SEOScoreDTO {
        @Schema(description = "总体SEO得分（1-100）")
        private Integer totalScore;

        @Schema(description = "关键词密度得分")
        private Integer keywordDensityScore;

        @Schema(description = "标题优化得分")
        private Integer titleOptimizationScore;

        @Schema(description = "描述优化得分")
        private Integer descriptionOptimizationScore;

        @Schema(description = "建议的关键词")
        private List<String> suggestedKeywords;

        @Schema(description = "SEO优化建议")
        private List<String> seoSuggestions;
    }

    /**
     * 文案统计信息DTO
     */
    @Data
    @Schema(description = "文案统计信息")
    public static class TextStatisticsDTO {
        @Schema(description = "字符总数")
        private Integer totalCharacters;

        @Schema(description = "单词总数")
        private Integer totalWords;

        @Schema(description = "句子总数")
        private Integer totalSentences;

        @Schema(description = "段落总数")
        private Integer totalParagraphs;

        @Schema(description = "关键词出现次数")
        private Map<String, Integer> keywordFrequency;

        @Schema(description = "可读性得分")
        private Integer readabilityScore;

        @Schema(description = "情感倾向：1-正面，2-中性，3-负面")
        private Integer sentimentTendency;
    }
}