package com.example.ht.membership.dto;

import lombok.Data;

@Data
public class MembershipPurchaseDTO {
    private Long packageId;
    private Integer quantity;
    private String paymentMethod; // WECHAT_MP/ALIPAY_MP 等
}
