package com.example.ht.product.dto;

import lombok.Data;

@Data
public class PriceVisibilityDTO {
    private java.util.List<Long> priceUsers;
    private java.util.List<Long> price1Users;
    private java.util.List<Long> price2Users;
    private java.util.List<Long> price3Users;
    private java.util.List<Long> price4Users;

    private Integer price1VisibleType; // 拿货价可见类型：1-私密，2-隐藏
    private Integer priceVisibleType;  // 售价可见类型：1-公开，2-私密，3-部分可见，4-不给谁看，5-隐藏
    private Integer price2VisibleType; // 批发价可见类型
    private Integer price3VisibleType; // 打包价可见类型
    private Integer price4VisibleType; // 代发价可见类型
}
