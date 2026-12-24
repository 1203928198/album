package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("shop_sync_rule")
public class ShopSyncRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("source_shop_id")
    private Long sourceShopId;

    @TableField("source_shop_name")
    private String sourceShopName;

    // 基础设置
    @TableField("enable_new_product_sync")
    private Boolean enableNewProductSync;

    @TableField("enable_delete_sync")
    private Boolean enableDeleteSync;

    @TableField("sync_confirm_required")
    private Boolean syncConfirmRequired;

    @TableField("delete_confirm_required")
    private Boolean deleteConfirmRequired;

    // 价格设置
    @TableField("price_markup_type")
    private String priceMarkupType; // fixed/ratio/uniform

    @TableField("price_markup_value")
    private BigDecimal priceMarkupValue;

    @TableField("uniform_price_value")
    private BigDecimal uniformPriceValue; // 新增：统一价金额

    @TableField("filter_contact_info")
    private Boolean filterContactInfo;

    @TableField("hide_desc_price")
    private Boolean hideDescPrice;

    @TableField("auto_fill_price")
    private Boolean autoFillPrice;

    @TableField("auto_update_price")
    private Boolean autoUpdatePrice;

    @TableField("auto_update_stock")
    private Boolean autoUpdateStock;

    @TableField("enable_auto_update")
    private Boolean enableAutoUpdate; // 新增：启用自动更新

    @TableField(value = "auto_update_config", jdbcType = org.apache.ibatis.type.JdbcType.VARCHAR)
    private String autoUpdateConfig; // 新增：自动更新配置（JSON格式）

    @TableField("auto_fill_price1")
    private Boolean autoFillPrice1;

    // 新增价格选项
    @TableField("remove_original_price")
    private Boolean removeOriginalPrice; // 新增：去掉好友已填价格

    @TableField("remove_official_price")
    private Boolean removeOfficialPrice; // 新增：去掉好友文案原价

    @TableField("round_to_two_decimal")
    private Boolean roundToTwoDecimal; // 新增：去掉小数点后两位

    @TableField("price_users")
    private String priceUsers;

    @TableField("price1_users")
    private String price1Users;

    @TableField("price2_users")
    private String price2Users;

    @TableField("price3_users")
    private String price3Users;

    @TableField("price4_users")
    private String price4Users;

    // 价格可见性
    @TableField("price1_visible_type")
    private Integer price1VisibleType;

    @TableField("price_visible_type")
    private Integer priceVisibleType;

    @TableField("price2_visible_type")
    private Integer price2VisibleType;

    @TableField("price3_visible_type")
    private Integer price3VisibleType;

    @TableField("price4_visible_type")
    private Integer price4VisibleType;

    // 批发设置
    @TableField("wholesale_unit")
    private String wholesaleUnit; // 件/手/打/箱

    @TableField("wholesale_unit_quantity")
    private Integer wholesaleUnitQuantity;

    @TableField("wholesale_min_quantity")
    private Integer wholesaleMinQuantity;

    @TableField("wholesale_purchase_type")
    private String wholesalePurchaseType;

    // 分类和规格策略
    @TableField("category_strategy")
    private String categoryStrategy;

    @TableField("spec_strategy")
    private String specStrategy;

    @TableField("viewer_strategy")
    private String viewerStrategy;

    @TableField("custom_category_list")
    private String customCategoryList;

    @TableField("custom_spec_list")
    private String customSpecList;

    // 文案规则（JSON字段）
    @TableField("text_replace_rules")
    private String textReplaceRules;

    @TableField("text_append_rules")
    private String textAppendRules;

    @TableField("multi_price_rules")
    private String multiPriceRules;

    // 状态和时间
    @TableField("sync_status")
    private Integer syncStatus; // 0-停用，1-启用

    @TableField("last_sync_time")
    private LocalDateTime lastSyncTime;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
