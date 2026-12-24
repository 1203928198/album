package com.example.ht.product.dto.transfer;

import lombok.Data;

@Data
public class SpecRuleDTO {
    private String strategy; // copy, custom
    private Object customSpecs;
}