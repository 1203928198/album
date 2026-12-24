package com.example.ht.storage.dto;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecycleBinItemDTO {
    private Long id;
    private Long docId;
    private String fileName;
    private Long sizeBytes;
    private String sizeDisplay;
    private String thumbnailUrl;
    private String expireTime;
    private String createTime;
    /** 关联商品ID */
    private Long productId;
    /** 关联商品名称 */
    private String productName;
    /** 关联商品价格 */
    private BigDecimal productPrice;
    /** 关联商品状态(1=上架, 2=下架) */
    private Integer productStatus;
    /** 关联商品是否已删除(0=未删除, 1=已删除) */
    private Integer productDeleted;
    /** MIME类型 */
    private String mimeType;
}
