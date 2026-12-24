package com.example.ht.storage.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 回收站商品关联信息DTO（用于SQL查询结果映射）
 */
@Data
public class RecycleBinProductInfoDTO {
    private Long docId;
    private String mimeType;
    private Long productId;
    private String productName;
    private BigDecimal productPrice;
    private Integer productStatus;
    private Integer productDeleted;
}
