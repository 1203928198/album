package com.example.ht.product.dto.transfer;

import lombok.Data;

@Data
public class VisibilityRuleDTO {
    private String viewerStrategy; // 0:所有人可见, 1:仅自己可见
    private Integer priceVisibleType = 1;
    private Integer price1VisibleType = 1;
    private Integer price2VisibleType = 1;
    private Integer price3VisibleType = 1;
    private Integer price4VisibleType = 1;
}
