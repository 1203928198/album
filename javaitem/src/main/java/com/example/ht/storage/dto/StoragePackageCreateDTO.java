package com.example.ht.storage.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 存储套餐创建/编辑 DTO（管理后台用）
 */
@Data
public class StoragePackageCreateDTO {
    /** 编辑时传入 */
    private Long id;
    private String name;
    private Integer storageGb;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private String description;
    private Integer sortOrder;
    private Integer status;
    private Integer durationType;

    /**
     * 微信虚拟支付道具ID（对应 storage_package.mp_product_id，varchar(32) + 唯一索引）。
     *
     * <p>甲方在管理端「存储套餐」自己填写：先在微信虚拟支付后台「道具管理」建好道具，
     * 再把道具ID（字符串，如 storage200）填到这里。</p>
     *
     * <p>语义：<b>字段缺省（JSON 里不传）= 不修改</b>（用于只改状态的局部更新）；
     * <b>传空串或空白 = 清空</b>（落库 NULL）。留空/清空都不预设、不自动生成。</p>
     */
    private String mpProductId;
}
