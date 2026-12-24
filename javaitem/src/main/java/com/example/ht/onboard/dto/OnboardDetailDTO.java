package com.example.ht.onboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "OnboardDetailDTO", description = "进件详情出参")
public class OnboardDetailDTO {
    private String applyNo;
    private String payloadJson; // 完整明细（含附件清单）
    private Integer version;    // 最新版本号
    private String status;
    private String updateTime;
}

