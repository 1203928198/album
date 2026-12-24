package com.example.ht.product.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class BatchTransferRuleDTO {
    private Long id;
    private String ruleName;
    private String priceMarkupType;
    private BigDecimal priceMarkupValue;
    private Boolean filterContactInfo;
    private Boolean autoFillPrice1;
    private Integer price1VisibleType;
    private Integer priceVisibleType;
    private Integer price2VisibleType;
    private Integer price3VisibleType;
    private Integer price4VisibleType;
    private String wholesaleUnit;
    private Integer wholesaleUnitQuantity;
    private Integer wholesaleMinQuantity;
    private String wholesalePurchaseType;
    private String categoryStrategy;
    private String specStrategy;
    private String viewerStrategy;
    private String textReplaceRules;
    private String textAppendRules;
    private String multiPriceRules;
    private String customCategoryList;
    private String customSpecList;
    private BigDecimal uniformPriceValue;
    private Boolean removeOriginalPrice;
    private Boolean removeOfficialPrice;
    private Boolean roundToTwoDecimal;
    private Integer inventoryAdjustment;
    private Integer defaultInventory;
    private Boolean isDefault;
}