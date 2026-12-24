package com.example.ht.shop.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ShopProductDTO {
    private Long id;
    private String name;
    private String image; // 主图，取 imageList 第一张
    private BigDecimal price;
    private Integer inventory;
}

