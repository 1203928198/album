package com.example.ht.shop.dto;

import lombok.Data;

@Data
public class ShopProductsQueryDTO {
    private Long shopId; // 必填
    private Integer page = 1; // >=1
    private Integer size = 10; // <=50
    private String sort = "new"; // new|sales|price
    private String kw; // 关键词
}

