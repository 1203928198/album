package com.example.ht.product.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.DateFormat;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品 Elasticsearch 文档实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "products", createIndex = false)
public class ProductDocument {

    /** Versioned search projection. Old documents must be backfilled before filtered search is enabled. */
    @Field(type = FieldType.Integer)
    private Integer catalogVersion;
    @Field(type = FieldType.Wildcard)
    private String catalogName;
    @Field(type = FieldType.Keyword)
    private String catalogSortName;
    @Field(type = FieldType.Wildcard)
    private String catalogDescription;
    @Field(type = FieldType.Wildcard)
    private String catalogProductCode;
    @Field(type = FieldType.Wildcard)
    private String catalogBarcode;
    @Field(type = FieldType.Integer)
    private Integer galleryImageCount;
    @Field(type = FieldType.Integer)
    private Integer galleryVideoCount;
    @Field(type = FieldType.Integer)
    private Integer detailImageCount;
    @Field(type = FieldType.Integer)
    private Integer detailVideoCount;
    @Field(type = FieldType.Boolean)
    private Boolean hasPriceText;
    @Field(type = FieldType.Boolean)
    private Boolean hasDescription;
    @Field(type = FieldType.Keyword)
    private String searchCode;
    @Field(type = FieldType.Keyword)
    private String viewer;
    @Field(type = FieldType.Long)
    private java.util.List<Long> viewerUserIds;
    @Field(type = FieldType.Keyword)
    private java.util.List<String> catalogCategoryIds;
    @Field(type = FieldType.Keyword)
    private java.util.List<String> catalogSourceIds;
    @Field(type = FieldType.Keyword)
    private java.util.List<String> catalogSourceUserIds;

    @Id
    private Long id;

    @Field(type = FieldType.Long)
    private Long createUserId;

    @Field(type = FieldType.Keyword)
    private String sourceUserId;

    @Field(type = FieldType.Text, analyzer = "standard")
    private String name;

    @Field(type = FieldType.Text, analyzer = "standard")
    private String description;

    @Field(type = FieldType.Keyword)
    private String mainImage;

    @Field(type = FieldType.Text)
    private String imageList;

    /**
     * 主图 docId（sys_doc 主键）。冗余用于 ES 查询路径解析图片 URL：
     * 本地上传商品 sys_product.main_image 为空、图片通过 docId 关联 sys_doc，
     * ES 文档仅冗余 mainImage 字符串会导致 ES 列表接口（如 /product/user/{userId}）无图。
     */
    @Field(type = FieldType.Long)
    private Long mainImageDocId;

    /**
     * 图片 docId 列表（JSON 数组字符串，如 "[1,2,3]"），供 ES 查询路径解析图片 URL。
     */
    @Field(type = FieldType.Keyword)
    private String imageDocIds;

    /**
     * 详情图 docId 列表（JSON 数组字符串），供 ES 查询路径解析详情图 URL。
     */
    @Field(type = FieldType.Keyword)
    private String detailDocIds;

    /**
     * 商品图片占用字节数：imageDocIds + detailDocIds 去重后按 mime_type=image/* 求和
     * （口径同 sys_doc.size_bytes）。
     *
     * <p>冗余此字段用于云空间概览做 {@code sum} 聚合，避免回表 sys_doc 全表扫描。</p>
     */
    @Field(type = FieldType.Long)
    private Long imageBytes;

    /**
     * 商品视频占用字节数：imageDocIds + detailDocIds 去重后按 mime_type=video/* 求和。
     */
    @Field(type = FieldType.Long)
    private Long videoBytes;

    /**
     * 商品文案字节数：name + description 的 UTF-8 字节数（口径同 MySQL LENGTH()）。
     */
    @Field(type = FieldType.Long)
    private Long textBytes;

    /**
     * 商品图片张数（mime_type=image/* 的 doc 数）。
     */
    @Field(type = FieldType.Integer)
    private Integer imageCount;

    /**
     * 商品视频个数（mime_type=video/* 的 doc 数）。
     */
    @Field(type = FieldType.Integer)
    private Integer videoCount;

    @Field(type = FieldType.Keyword)
    private String categoryList;

    @Field(type = FieldType.Long)
    private Long categoryId;

    @Field(type = FieldType.Keyword)
    private String categoryIds;

    @Field(type = FieldType.Text, fielddata = true)
    private String sourceList;

    @Field(type = FieldType.Keyword)
    private String price;

    @Field(type = FieldType.Double)
    private BigDecimal priceNum;

    @Field(type = FieldType.Keyword)
    private String barcode;

    @Field(type = FieldType.Keyword)
    private String productCode;

    @Field(type = FieldType.Keyword)
    private String productOldId;

    /**
     * 商品来源类型（对应 sys_product.source_type）：
     * 0-URL采集，1-搬家，2-一键转存，3-批量转存，4-自动转存，5-手动发布。
     *
     * <p>新增字段：仅对新增/变更商品生效，历史文档无此字段，聚合时表现为「未标记」。</p>
     */
    @Field(type = FieldType.Integer)
    private Integer sourceType;

    @Field(type = FieldType.Integer)
    private Integer inventory;

    @Field(type = FieldType.Double)
    private BigDecimal weight;

    /**
     * 规格详情列表（JSON 数组格式，与接口返回的 SpecDetailInfo 结构一致，含规格价/库存/重量/图片）。
     * 由 product_spec 组装后冗余到文档，列表查询直接带出，避免回表 sys_product_spec；
     * 有规格时 inventory 取各规格库存合计。无规格时为 null。
     */
    @Field(type = FieldType.Text)
    private String specDetailList;

    @Field(type = FieldType.Integer)
    private Integer status;

    @Field(type = FieldType.Integer)
    private Integer isPinned;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second_millis)
    private LocalDateTime relaCreateTime;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second_millis)
    private LocalDateTime createTime;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second_millis)
    private LocalDateTime updateTime;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second_millis)
    private LocalDateTime lastViewTime;

    @Field(type = FieldType.Integer)
    private Integer deleted;

    // 推送相关字段
    @Field(type = FieldType.Integer)
    private Integer pushStatus;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second_millis)
    private LocalDateTime pushTime;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second_millis)
    private LocalDateTime pushExpireTime;
}
