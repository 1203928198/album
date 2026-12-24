package com.example.ht.imagesearch.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 同步加速套餐 DTO（用户端购买列表展示用）
 * <p>套餐价格在库中以“分”存储（sync_boost_package.price_cent），返回给前端时转换为“元”，便于直接展示。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SyncBoostPackageDTO {

    /** 套餐ID */
    private Long id;

    /** 套餐名称 */
    private String name;

    /** 价格（元，由 price_cent/100 转换而来，保留两位小数） */
    private BigDecimal price;

    /** 原始价格（分，便于核对） */
    private Long priceCent;

    /** 时长（天） */
    private Integer days;

    /** 加速级别 1普通 2优先 3极速 */
    private Integer level;

    /** 加速级别展示文本 */
    private String levelText;

    /** 备注 */
    private String remark;
}
