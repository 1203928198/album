package com.example.ht.storage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 存储套餐 DTO（返回给前端）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoragePackageDTO {
    private Long id;
    private String name;
    private Integer storageGb;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private String description;
    private Integer sortOrder;
    private Integer status;
    private Integer durationType;
    private Integer durationValue;
    private String durationText;

    /**
     * 微信虚拟支付道具ID（storage_package.mp_product_id）。
     *
     * <p>只在管理端接口 {@code GET /admin/storage-package/list} 返回由甲方填写/核对；
     * 用户端 {@code GET /storage/packages} 不返回该值（购买时由服务端按套餐ID取，
     * 客户端不需要知道道具ID）。</p>
     */
    private String mpProductId;
}
