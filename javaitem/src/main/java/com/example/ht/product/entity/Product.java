package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 商品实体类
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_product")
public class Product implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField(exist = false)
    private String searchCode;

    @TableField(exist = false)
    private String userNickname;

    @TableField(exist = false)
    private String phone;

    @TableField(exist = false)
    private Integer isVip;

    @TableField(exist = false)
    private String vipIconUrl;

    @TableField(exist = false)
    private Integer isAgent;

    @TableField(exist = false)
    private String agentIconUrl;

    @TableField(exist = false)
    private String avatarName;

    /**
     * 商品名称
     */
    @TableField("name")
    private String name;

    /**
     * 商品描述
     */
    @TableField("description")
    private String description;

    /**
     * 商品图片列表（JSON格式）
     */
    @TableField("image_list")
    private String imageList;

    @TableField("image_doc_ids")
    private String imageDocIds;

    /**
     * 商品详情图列表（JSON格式）
     */
    @TableField("detail_list")
    private String detailList;

    @TableField("detail_doc_ids")
    private String detailDocIds;

    /**
     * 谁可以看
     */
    @TableField("viewer")
    private String viewer;

    /**
     * 标签分类列表（JSON格式）
     */
    @TableField("category_list")
    private String categoryList;

    /**
     * 来源列表（JSON格式）
     */
    @TableField("source_list")
    private String sourceList;

    /**
     * 条形码
     */
    @TableField("barcode")
    private String barcode;

    /**
     * 货号
     */
    @TableField("product_code")
    private String productCode;

    /**
     * 发货方式：a-固定值，b-包邮，c-根据买家距离估算
     */
    @TableField("delivery_method")
    private String deliveryMethod;

    /**
     * 固定运费
     */
    @TableField("fixed_price")
    private BigDecimal fixedPrice;

    /**
     * 商品单独使用的运费模板；为空时使用店铺默认运费模板
     */
    // 商品表是亿级增长的核心大表，单商品运费模板改由独立绑定表管理。
    // 这里仅作为业务字段，禁止 MyBatis-Plus 在所有商品查询中自动选取它。
    @TableField(exist = false)
    private Long deliveryTemplateId;

    /**
     * 售价（可存储范围）
     */
    @TableField("price")
    private String price;

    /**
     * 售价数值（用于排序）
     */
    @TableField("price_num")
    private BigDecimal priceNum;

    /**
     * 售价可见性类型：1-公开，2-私密，3-部分可见，4-不给谁看
     */
    @TableField("price_type")
    private Integer priceType;

    /**
     * 售价可见用户列表（JSON格式）
     */
    @TableField("price_users")
    private String priceUsers;

    /**
     * 拿货价（可存储范围）
     */
    @TableField("price1")
    private String price1;

    /**
     * 拿货价数值（用于排序）
     */
    @TableField("price1_num")
    private BigDecimal price1Num;

    /**
     * 拿货价可见性类型
     */
    @TableField("price1_type")
    private Integer price1Type;

    /**
     * 拿货价可见用户列表
     */
    @TableField("price1_users")
    private String price1Users;

    /**
     * 批发价（可存储范围）
     */
    @TableField("price2")
    private String price2;

    /**
     * 批发价数值（用于排序）
     */
    @TableField("price2_num")
    private BigDecimal price2Num;

    /**
     * 批发价可见性类型
     */
    @TableField("price2_type")
    private Integer price2Type;

    /**
     * 批发价可见用户列表
     */
    @TableField("price2_users")
    private String price2Users;

    /**
     * 打包价（可存储范围）
     */
    @TableField("price3")
    private String price3;

    /**
     * 打包价数值（用于排序）
     */
    @TableField("price3_num")
    private BigDecimal price3Num;

    /**
     * 打包价可见性类型
     */
    @TableField("price3_type")
    private Integer price3Type;

    /**
     * 打包价可见用户列表
     */
    @TableField("price3_users")
    private String price3Users;

    /**
     * 代发价（可存储范围）
     */
    @TableField("price4")
    private String price4;

    /**
     * 代发价数值（用于排序）
     */
    @TableField("price4_num")
    private BigDecimal price4Num;

    /**
     * 代发价可见性类型
     */
    @TableField("price4_type")
    private Integer price4Type;

    /**
     * 代发价可见用户列表
     */
    @TableField("price4_users")
    private String price4Users;

    /**
     * 价格类型：single-单值，range-范围
     */
    @TableField("price_range_type")
    private String priceRangeType;

    /**
     * 价格显示规则
     */
    @TableField("price_rule")
    private String priceRule;

    /**
     * 加价类型：fixed-固定值，ratio-按比例
     */
    @TableField("price_markup_type")
    private String priceMarkupType;

    /**
     * 固定加价值
     */
    @TableField("price_markup_fixed")
    private BigDecimal priceMarkupFixed;

    /**
     * 按比例加价百分比
     */
    @TableField("price_markup_ratio")
    private BigDecimal priceMarkupRatio;

    /**
     * 屏蔽商品描述价格
     */
    @TableField("hide_desc_price")
    private Boolean hideDescPrice;

    /**
     * 提取商品描述价格填写
     */
    @TableField("auto_fill_price")
    private Boolean autoFillPrice;

    /**
     * 屏蔽联系方式/微信号
     */
    @TableField("hide_contact")
    private Boolean hideContact;

    /**
     * 库存
     */
    @TableField("inventory")
    private Integer inventory;

    /**
     * 分类ID（外键关联）
     */
    @TableField("category_id")
    private Long categoryId;

    /**
     * 多分类ID列表（逗号分隔）- 数据库生成列，不允许手动更新
     */
    @TableField(value = "category_ids", updateStrategy = FieldStrategy.NEVER, insertStrategy = FieldStrategy.NEVER)
    private String categoryIds;

    /**
     * 库存数量（别名，指向inventory）
     */
    @TableField(exist = false)
    private Integer stock;

    /**
     * 主图URL
     */
    @TableField("main_image")
    private String mainImage;

    /**
     * 商品列表专用的主图缩略图 URL，不落库。
     */
    @TableField(exist = false)
    private String mainImageThumbnail;

    /**
     * 商品列表专用的图片缩略图 URL 列表（JSON），不落库。
     * imageList 继续保留原图，供下载、分享和转存使用。
     */
    @TableField(exist = false)
    private String imageListThumbnail;

    @TableField("main_image_doc_id")
    private Long mainImageDocId;

    /**
     * 图片列表（JSON格式，别名，指向imageList）
     */
    @TableField(exist = false)
    private String images;

    /**
     * 重量（kg）
     */
    @TableField("weight")
    private BigDecimal weight;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 备注可见性类型
     */
    @TableField("remark_type")
    private Integer remarkType;

    /**
     * 备注可见用户列表
     */
    @TableField("remark_users")
    private String remarkUsers;

    // 当前访客的详情权限结果，仅接口返回，不持久化。
    @TableField(exist = false)
    private Boolean priceVisible;
    @TableField(exist = false)
    private Boolean price1Visible;
    @TableField(exist = false)
    private Boolean price2Visible;
    @TableField(exist = false)
    private Boolean price3Visible;
    @TableField(exist = false)
    private Boolean price4Visible;
    @TableField(exist = false)
    private Boolean remarkVisible;


    /**
     * 规格列表（JSON格式）
     */
    @TableField("spec_list")
    private String specList;

    /**
     * 规格详情列表（JSON格式）
     */
    @TableField("spec_detail_list")
    private String specDetailList;

    /**
     * 商品状态：0-草稿，1-已发布，2-已下架
     */
    @TableField("status")
    private Integer status;

    /**
     * 创建者ID
     */
    @TableField("create_user_id")
    private Long createUserId;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 是否置顶
     */
    @TableField("is_pinned")
    private Integer isPinned;

    /**
     * 推送可见 1.自己可见 2.所有人可见
     */
    @TableField("push_view")
    private Integer pushView;

    /**
     * 推送可见性：1-仅自己可见，2-所有人可见，3-指定客户可见
     */
    @TableField("push_visibility")
    private Integer pushVisibility;

    /**
     * 推送时间
     */
    @TableField("push_time")
    private LocalDateTime pushTime;

    /**
     * 推送过期时间
     */
    @TableField("push_expire_time")
    private LocalDateTime pushExpireTime;

    /**
     * 推送指定的客户ID列表（JSON数组）
     */
    @TableField("push_customers")
    private String pushCustomers;

    /**
     * 推送状态：0-未推送，1-推送中，2-已过期
     */
    @TableField("push_status")
    private Integer pushStatus;

    /**
     * 最后浏览时间
     */
    @TableField("last_view_time")
    private LocalDateTime lastViewTime;

    /**
     * 自动更新配置（JSON格式）
     */
    @TableField("auto_update_config")
    private String autoUpdateConfig;

    /**
     * 逻辑删除标识：0-未删除，1-已删除
     */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;

    @TableField(value = "is_collection", exist = false)
    private Boolean isCollection;

    /**
     * 商品发布者的详情页风格（style1|style2），不落库，详情接口按 createUserId 填充
     */
    @TableField(exist = false)
    private String goodDetailStyle;

    
    /**
     * 实际创建时间
     */
    @TableField("rela_create_time")
    private LocalDateTime relaCreateTime;

    // 是否收藏
    @TableField(exist = false)
    private Boolean isCollected;

    /**
     * 前端展示的价格（处理后的）
     */
    @TableField(exist = false)
    private String displayPrice;

    /**
     * 价格标签：如"批发价"、"打包价"等
     */
    @TableField(exist = false)
    private String displayPriceLabel;

    /**
     * 价格数值（用于排序）
     */
    @TableField(exist = false)
    private BigDecimal displayPriceNum;

    /**
     * 是否显示价格范围
     */
    @TableField(exist = false)
    private Boolean showPriceRange = false;

    /**
     * 购买/购物车是否展示。按店主视角计算，访客详情风格1、风格2直接复用。
     */
    @TableField(exist = false)
    private Boolean purchaseActionsVisible;

    /** 详情页运费摘要文案（不入库） */
    @TableField(exist = false)
    private String shippingFeeText;

    /** 不配送地区提示（不入库） */
    @TableField(exist = false)
    private String notDeliveryTip;

    // 在Product.java中添加
    @TableField(exist = false)
    private List<Map<String, Object>> categories; // 完整的分类信息

    @TableField(exist = false)
    private String categoryNames; // 分类名称字符串（用于显示）

    @TableField(value = "product_old_id")
    private String productOldId;

    @TableField(value = "source_type")
    private Integer sourceType;

    @TableField(value = "source_product_id")
    private String sourceProductId;

    /**
     * 分享时间
     */
    @TableField(value = "share_time", exist = false)
    private LocalDateTime shareTime;

    /**
     * 自动更新配置内部类
     */
    @Data
    public static class AutoUpdateConfig {
        /**
         * 商品名称是否自动更新
         */
        private Boolean name;

        /**
         * 价格是否自动更新
         */
        private Boolean price;

        /**
         * 重量是否自动更新
         */
        private Boolean weight;

        /**
         * 条形码是否自动更新
         */
        private Boolean barcode;

        /**
         * 规格列表是否自动更新
         */
        private Boolean specList;

        /**
         * 图片列表是否自动更新
         */
        private Boolean imageList;

        /**
         * 库存是否自动更新
         */
        private Boolean inventory;

        /**
         * 详情列表是否自动更新
         */
        private Boolean detailList;

        /**
         * 商品描述是否自动更新
         */
        private Boolean description;

        /**
         * 货号是否自动更新
         */
        private Boolean productCode;

        /**
         * 分类列表是否自动更新
         */
        private Boolean categoryList;
    }
}
