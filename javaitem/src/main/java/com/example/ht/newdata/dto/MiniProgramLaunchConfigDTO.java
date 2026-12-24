package com.example.ht.newdata.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

@Data
public class MiniProgramLaunchConfigDTO {

    private String appId;

    private String originalId;

    private String paymentMerchantName;

    @Min(value = 0, message = "launchType 只能是 0、1、2")
    @Max(value = 2, message = "launchType 只能是 0、1、2")
    private Integer launchType;
}
