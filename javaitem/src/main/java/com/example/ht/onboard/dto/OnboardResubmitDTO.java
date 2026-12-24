package com.example.ht.onboard.dto;

import lombok.Data;
import javax.validation.constraints.NotBlank;

@Data
public class OnboardResubmitDTO {
    @NotBlank
    private String applyNo;
    private String payloadJson; // 仅补件差异部分
}

