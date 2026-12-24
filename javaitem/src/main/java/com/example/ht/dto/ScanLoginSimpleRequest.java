package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
public class ScanLoginSimpleRequest {

    @NotBlank(message = "openid不能为空")
    private String openid;

    @NotNull(message = "userId不能为空")
    private Long userId;
}
