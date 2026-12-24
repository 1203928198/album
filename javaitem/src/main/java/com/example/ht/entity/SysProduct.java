package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sys_product")
public class SysProduct {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 商品名称（对应来源商品 title） */
    private String name;

    /** 商品描述（与 name 保持一致） */
    private String description;

    /** 商品轮播图列表 JSON，格式: ["url1","url2"] */
    private String imageList;

    /** 商品详情图列表 JSON，与 image_list 保持一致 */
    private String detailList;

    private String imageDocIds;
    private String detailDocIds;
    /**
     * 商品分类列表 JSON，格式: [{"id":dbCategoryId,"tagName":"分类名"}]
     * 对应 virtual 列 category_ids 的 $[*].id 提取
     */
    private String categoryList;

    /** 售价 */
    private String price;


    /** 拿货价 */
    private String price1;

    /** 批发价 */
    private String price2;

    /** 打包价 */
    private String price3;

    /** 代发价 */
    private String price4;

    /** 库存 */
    private Integer inventory;

    /** 售价数值（用于排序） */
    private BigDecimal priceNum;

    /** 拿货价数值 */
    private BigDecimal price1Num;

    /** 批发价数值 */
    private BigDecimal price2Num;

    /** 打包价数值 */
    private BigDecimal price3Num;

    /** 代发价数值 */
    private BigDecimal price4Num;

    /** 商品主图（取 image_list 第一张） */
    private String mainImage;

    /** 分类ID（取 category_list 第一个分类的 DB id） */
    private Long categoryId;

    /** 创建者ID */
    private Long createUserId;

    /** 状态：0-草稿，1-已发布，2-已下架 */
    private Integer status;

    /** 逻辑删除：0-未删除，1-已删除 */
    @TableLogic
    private Integer deleted;
    private String productOldId;
    private Integer sourceType;
    private String sourceProductId;

    /** 自动更新配置（JSON格式） */
    private String autoUpdateConfig;

    /** 规格列表 JSON */
    private String specList;

    /** 重量（Kg） */
    private BigDecimal weight;

    /** 条形码 */
    private String barcode;

    /** 货号 */
    private String productCode;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
