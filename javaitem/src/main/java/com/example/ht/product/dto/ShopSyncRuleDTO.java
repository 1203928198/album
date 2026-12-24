package com.example.ht.product.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class ShopSyncRuleDTO {
    private Long id;
    private Long sourceShopId;
    private String sourceShopName;

    // 基础设置
    private Boolean enableNewProductSync;
    private Boolean enableDeleteSync;
    private Boolean syncConfirmRequired;
    private Boolean deleteConfirmRequired;

    // 价格设置
    private String priceMarkupType; // fixed/ratio/uniform
    private BigDecimal priceMarkupValue;
    private BigDecimal uniformPriceValue;
    private Boolean filterContactInfo;
    private Boolean hideDescPrice;
    private Boolean autoFillPrice;
    private Boolean autoUpdatePrice;
    private Boolean autoUpdateStock;
    private Boolean enableAutoUpdate; // 新增：启用自动更新
    private String autoUpdateConfig; // 新增：自动更新配置（JSON格式）
    private Boolean autoFillPrice1;

    // 新增价格选项
    private Boolean removeOriginalPrice;
    private Boolean removeOfficialPrice;
    private Boolean roundToTwoDecimal;

    // 价格可见性设置
    private PriceVisibilityDTO priceVisibility;

    // 批发设置
    private WholesaleSettingsDTO wholesaleSettings;

    // 分类和规格策略
    private String categoryStrategy;
    private String specStrategy;
    private String viewerStrategy;

    private String customCategoryList;
    private String customSpecList;

    // 关键修改：将对象类型改为String类型
    private String textReplaceRules;      // 改为String类型
    private String textAppendRules;       // 改为String类型
    private String multiPriceRules;       // 改为String类型

    // 状态
    private Integer syncStatus;
}
