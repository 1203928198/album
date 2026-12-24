package com.example.ht.dto.moveProducts;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MoveRequest {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private String sessionId;
    private Long userId;
    private String albumId;
    private String storeName;
    private String storeAvatar;
    private List<Product> products;
    private String resourceUrl;

    private Long tagId;
    private String tagName;

    private String categoryMode;
    private List<Long> customCategoryIds;
    private List<String> customCategoryNames;
    private List<CategoryItem> categories;

    @Data
    public static class CategoryItem {
        private Integer level;
        private Long groupId;
        private Long tagId;
        private String categoryName;
        private String categoryIcon;
        private Long parentGroupId;
        private List<CategoryItem> children;
    }

    private String settingsTab;
    private PriceConfig priceConfig;

    @Data
    public static class PriceConfig {
        private String mode;
        private String changeType;
        private String direction;
        private Double value;
        private List<Double> values;
        private Boolean removeDecimal;
        private Boolean removeTextPrice;
        private Boolean removePrice;
        private List<MultiPrice> multiPrices;
        private String multiPriceMode;
        // 描述价格屏蔽
        private Boolean descPriceShield;
        // 描述价格提取
        private Boolean descPriceExtract;

        @Data
        public static class MultiPrice {
            private String key;
            private String label;
            private String direction;
            private BigDecimal value;
        }
    }

    private RemarkConfig remarkConfig;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AutoUpdateConfig {
        private Boolean price;
        private Boolean imageList;
        private Boolean detailList;
        private Boolean description;
        private Boolean categoryList;
        private Boolean specList;
        private Boolean name;
        private Boolean inventory;
        private Boolean weight;
        private Boolean barcode;
        private Boolean productCode;
    }

    // 自定义库存
    private String customInventory;
    // 是否屏蔽联系方式
    private Boolean hideContact;
    // 是否屏蔽联系方式图片
    private Boolean hideContactImage;
    private AutoUpdateConfig autoUpdateConfig;

    @JsonSetter("syncConfig")
    public void setSyncConfig(JsonNode syncConfig) {
        this.autoUpdateConfig = parseAutoUpdateConfig(syncConfig);
    }

    private AutoUpdateConfig parseAutoUpdateConfig(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        try {
            if (node.isTextual()) {
                String text = node.asText().trim();
                if (text.isEmpty()) {
                    return null;
                }
                return OBJECT_MAPPER.readValue(text, AutoUpdateConfig.class);
            }
            return OBJECT_MAPPER.treeToValue(node, AutoUpdateConfig.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("syncConfig 解析失败", e);
        }
    }

    @Data
    public static class RemarkConfig {
        private String mode;
        private List<KeyWordRule> keywordRules;
        private String fullText;
        private String appendPosition;
        private String appendText;

        @Data
        public static class KeyWordRule {
            private String from;
            private String to;
        }
    }
}
