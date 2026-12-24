package com.example.ht.newdata.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class PackageData {
    private String id;
    private String name;
    private BigDecimal price;
    private Integer cardCount;
    private String description;
    private Integer status;
    private List<Integer> membershipIds;
    private Map<String, Object> membershipCards;
}
