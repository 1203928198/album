package com.example.ht.newdata.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MiniProgramLaunchConfigVO {

    private String appId;

    private String originalId;

    private String paymentMerchantName;

    private Integer launchType;
}
