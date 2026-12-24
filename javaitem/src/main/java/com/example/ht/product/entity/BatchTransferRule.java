package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("batch_transfer_rule")
public class BatchTransferRule {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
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

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}