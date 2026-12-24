package com.example.ht.product.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class ProductSpecGroupedDTO {
    private Long productId;
    private String productName;

    // 按规则分组（规则 -> 颜色列表）
    private Map<String, List<SpecColorGroup>> groupedByRule;

    // 按颜色分组（颜色 -> 规则列表）
    private Map<String, List<SpecRuleGroup>> groupedByColor;

    // 所有规格详情
    private List<ProductSpecDetail> allSpecs;

    // 规则列表（去重）
    private List<String> ruleList;

    // 颜色列表（去重）
    private List<String> colorList;

    @Data
    public static class SpecColorGroup {
        private String ruleValue;  // 规则值，如：36
        private String colorValue; // 颜色值，如：黑色
        private ProductSpecDetail specDetail;
    }

    @Data
    public static class SpecRuleGroup {
        private String colorValue; // 颜色值，如：黑色
        private String ruleValue;  // 规则值，如：36
        private ProductSpecDetail specDetail;
    }

    @Data
    public static class ProductSpecDetail {
        private Long id;
        private Long productId;
        private String specName;      // 规格名称，如：颜色
        private String specValue;     // 规格值，如：黑色
        private String subSpecName;   // 子规格名称，如：规则
        private String subSpecValue;  // 子规格值，如：36
        private String specKey;       // 规格键，如：颜色:黑色,规则:36
        private Double price;
        private Integer stock;
        private Double weight;
        private String image;         // 规格图片
    }
}