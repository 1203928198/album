package com.example.ht.storage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 用户存储购买记录DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserStoragePurchaseDTO {

    /** 记录ID */
    private Long id;

    /** 套餐ID */
    private Long packageId;

    /** 套餐名称 */
    private String packageName;

    /** 容量显示，如 "10GB" */
    private String storageDisplay;

    /** 容量字节数 */
    private Long storageBytes;

    /** 购买价格(元)，从order_info.total_amount获取 */
    private BigDecimal price;

    /** 订单号 */
    private String orderNo;

    /** 购买时间，格式 yyyy-MM-dd HH:mm */
    private String purchaseTime;

    /** 到期时间，格式 yyyy-MM-dd HH:mm */
    private String expireTime;

    /** 状态：1=生效中, 0=已过期 */
    private Integer status;

    /** 状态文本："生效中" / "已过期" */
    private String statusText;

    /** 剩余天数（已过期则为0） */
    private Integer remainingDays;

    /** 有效时长显示，如 "月"、"年" */
    private String durationText;
}
