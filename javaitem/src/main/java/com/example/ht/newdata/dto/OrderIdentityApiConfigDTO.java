package com.example.ht.newdata.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 更新订单实名 API 配置
 */
@Data
public class OrderIdentityApiConfigDTO {

    /** LOCAL */
    @NotBlank(message = "服务商不能为空")
    private String provider;

    /** 是否启用 */
    private Boolean enabled = true;
}
