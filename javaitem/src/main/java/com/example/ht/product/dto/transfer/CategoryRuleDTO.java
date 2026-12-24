package com.example.ht.product.dto.transfer;

import lombok.Data;

import java.util.List;
import java.util.Map;
 @Data
 public class CategoryRuleDTO {
    private String strategy; // copy, custom, merge
    private List<Map<String, Object>> customCategories;
}
