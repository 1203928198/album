package com.example.ht.product.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
public class ProductDetailDTO {
    private Long id;
    private String name;
    private String description;
    private List<String> imageList;
    private List<String> detailList;
    private String viewer;
    private List<Long> viewerUserIds;
    private List<Map<String, Object>> viewerUsers;
    private List<Map<String, Object>> categoryList;
    private List<Map<String, Object>> sourceList;
    private String barcode;
    private String productCode;
    private String searchCode;
    private String deliveryMethod;
    private BigDecimal fixedPrice;
    private Long deliveryTemplateId;
    /** 详情页运费文案，如「运费¥8.00」「包邮」 */
    private String shippingFeeText;
    /** 不配送地区 JSON 或展示文案 */
    private String notDeliveryAreas;
    private String notDeliveryTip;

    /** 购买/购物车按钮：按店主视角计算，访客直接复用 */
    private Boolean purchaseActionsVisible;

    private ProductRequest.PriceInfo price;
    private ProductRequest.PriceInfo price1;
    private ProductRequest.PriceInfo price2;
    private ProductRequest.PriceInfo price3;
    private ProductRequest.PriceInfo price4;

    private String priceRangeType;
    private String priceRule;
    private String priceMarkupType;
    private BigDecimal priceMarkupFixed;
    private BigDecimal priceMarkupRatio;

    private Boolean hideDescPrice;
    private Boolean autoFillPrice;
    private Boolean hideContact;
    private Integer inventory;
    private BigDecimal weight;
    private ProductRequest.RemarkInfo remark;

    private List<ProductRequest.SpecInfo> specList;
    private List<ProductRequest.SpecDetailInfo> specDetailList;

    private Integer status;
    private Long createUserId;
    private String sourceUserId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;


    private Long mainImageDocId;
    private List<Long> imageDocIds;
    private List<Long> detailDocIds;

}
