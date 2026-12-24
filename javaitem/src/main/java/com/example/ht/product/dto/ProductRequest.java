package com.example.ht.product.dto;

import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * 商品请求DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class ProductRequest {
    
    /**
     * 商品名称
     */
//    @NotBlank(message = "商品名称不能为空")
    private String name;
    
    /**
     * 商品描述
     */
    private String description;
    
    /**
     * 商品图片列表
     */
    private List<String> imageList;

    /**
     * 商品图片docId列表
     */
    private List<Long> imageDocIds;

    /** 单商品转存本次请求的媒体类型，按imageList对齐，仅用于校验和选择图片主图。 */
    private List<String> imageMediaTypes;
    
    /**
     * 商品详情图列表
     */
    private List<String> detailList;

    /**
     * 商品详情图docId列表
     */
    private List<Long> detailDocIds;

    /**
     * 商品主图docId（可选）
     */
    private Long mainImageDocId;
    
    /**
     * 谁可以看
     */
    private String viewer;
    /** Explicit account IDs for viewer=2; omitted on edit means preserve existing grants. */
    private List<Long> viewerUserIds;
    private Boolean updatePublicSchedule;
    private String publicAt;
    /** Request-only scheduling options, persisted in the existing schedule table. */
    private Boolean updateUnpublishSchedule;
    private String unpublishAt;
    
    /**
     * 标签分类列表
     */
    private List<CategoryInfo> categoryList;
    
    /**
     * 来源列表
     */
    private List<SourceInfo> sourceList;

    /**
     * 商品创建入口来源：0-URL采集，1-搬家商品，2-一键转存，3-批量转存，4-自动转存，
     * 5-手动发布（端上直接发布，未传该字段时的兜底值），9-旧商品。
     */
    private Integer sourceType;

    /**
     * 来源商品ID
     */
    private String sourceProductId;

    /**
     * 来源用户ID（来源产品的创建用户ID,和昵称，用于追溯转存/搬家的来源店铺）
     */
    private String sourceUserId;
    
    /**
     * 条形码
     */
    private String barcode;
    
    /**
     * 货号
     */
    private String productCode;
    private String searchCode;
    
    /**
     * 发货方式：a-固定值，b-包邮，c-根据买家距离估算
     */
    private String deliveryMethod;
    
    /**
     * 固定运费
     */
    private BigDecimal fixedPrice;

    /**
     * 商品单独使用的运费模板ID；为空时使用店铺默认模板
     */
    private Long deliveryTemplateId;
    
    /**
     * 售价信息
     */
    private PriceInfo price;
    
    /**
     * 拿货价信息
     */
    private PriceInfo price1;
    
    /**
     * 批发价信息
     */
    private PriceInfo price2;
    
    /**
     * 打包价信息
     */
    private PriceInfo price3;
    
    /**
     * 代发价信息
     */
    private PriceInfo price4;

    /**
     * 价格类型：single-单值，range-范围
     */
    private String priceRangeType;

    /**
     * 价格显示规则
     */
    private String priceRule;


    /**
     * 加价类型：fixed-固定值，ratio-按比例
     */
    private String priceMarkupType;
    
    /**
     * 固定加价值
     */
    private BigDecimal priceMarkupFixed;
    
    /**
     * 按比例加价百分比
     */
    private BigDecimal priceMarkupRatio;
    
    /**
     * 屏蔽商品描述价格
     */
    private Boolean hideDescPrice;
    
    /**
     * 提取商品描述价格填写
     */
    private Boolean autoFillPrice;
    
    /**
     * 屏蔽联系方式/微信号
     */
    private Boolean hideContact;
    
    /**
     * 库存
     */
    private Integer inventory;
    
    /**
     * 重量（kg）
     */
    private BigDecimal weight;
    
    /**
     * 备注信息
     */
    private RemarkInfo remark;
    
    /**
     * 规格列表
     */
    private List<SpecInfo> specList;
    
    /**
     * 规格详情列表
     */
    private List<SpecDetailInfo> specDetailList;
    
    @Data
    public static class CategoryInfo {
        private Long id;
        private String name;
        private String image;
    }
    
    @Data
    public static class SourceInfo {
        private Long id;
        private String name;
    }

    /**
     * 价格对象
     */
    @Data
    public static class PriceInfo {
        /**
         * 价格字符串（支持范围：如 "0~99.9"）
         */
        private String price;

        /**
         * 价格类型
         */
        private Integer type;

        /**
         * 可见用户分组（customer_tag）ID列表
         */
        private List<Long> users;

        /**
         * 是否范围价格
         */
        private Boolean isRange = false;

        /**
         * 最低价（从范围中解析）
         */
        private BigDecimal minPrice;

        /**
         * 最高价（从范围中解析）
         */
        private BigDecimal maxPrice;
    }
    
    @Data
    public static class RemarkInfo {
        private String remark;
        private BigDecimal weight;
        private Integer inventory;
        private Integer type;
        private List<Long> users;
    }
    
    @Data
    public static class SpecInfo {
        private String title;
        private String key;
        private List<SpecOption> children;
    }
    
    @Data
    public static class SpecOption {
        private String name;
        private String value;
        private boolean isChecked = true;
    }
    
    @Data
    public static class SpecDetailInfo {
        private String specName;        // 规格名称（如：颜色）
        private String specValue;       // 规格值（如：黑色）
        private String subSpecName;     // 子规格名称（如：尺码）
        private String subSpecValue;    // 子规格值（如：36）
        // 规格价格也支持范围
        private BigDecimal price;
        private BigDecimal price1;
        private BigDecimal price2;
        private BigDecimal price3;
        private BigDecimal price4;
        private Integer stock;          // 库存
        private BigDecimal weight;      // 重量（kg）
        private List<String> image;           // 规格图片
    }
}

