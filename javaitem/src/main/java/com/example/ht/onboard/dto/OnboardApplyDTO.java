package com.example.ht.onboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@Schema(name = "OnboardApplyDTO", description = "进件申请入参")
public class OnboardApplyDTO {
    @NotBlank private String merchantType; // ENTERPRISE|INDIVIDUAL
    @NotBlank private String merchantName;
    @NotBlank private String mcc;
    private String shortName;

    // 省市区与地址
    private String province; private String city; private String district; private String address;

    @NotNull private Long userId; // 由网关填充（示例）

    private String payloadJson; // 其余大字段以JSON承载
}

