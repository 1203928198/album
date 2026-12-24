package com.example.ht.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 图像识别结果DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Schema(description = "图像识别结果")
public class ImageRecognitionResult {

    @Schema(description = "识别类别")
    private String category;

    @Schema(description = "类别名称（中文）")
    private String categoryName;

    @Schema(description = "置信度（0-1）")
    private Double confidence;

    @Schema(description = "关键词列表")
    private java.util.List<String> keywords;

    @Schema(description = "颜色信息")
    private String color;

    @Schema(description = "品牌信息")
    private String brand;

    @Schema(description = "扩展属性")
    private Map<String, Object> attributes;
}

