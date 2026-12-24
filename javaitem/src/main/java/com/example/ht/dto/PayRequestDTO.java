package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
public class PayRequestDTO {
    @NotBlank
    private String orderNo;
    @NotBlank
    private String payMethod; // WECHAT_MP 等
    private String scene; // MINI_PROGRAM 等
}

