package com.example.ht.product.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.util.List;

// 请求DTO
@Data
public  class PushNewRequest {
    @NotNull(message = "商品ID列表不能为空")
    private List<Long> productIds;

    @NotNull(message = "可见性不能为空")
    @Min(value = 1, message = "可见性值错误")
    @Max(value = 3, message = "可见性值错误")
    private Integer visibility; // 1-仅自己可见，2-所有人可见，3-指定客户可见

    private List<Long> customerIds; // 当visibility=3时有效
}