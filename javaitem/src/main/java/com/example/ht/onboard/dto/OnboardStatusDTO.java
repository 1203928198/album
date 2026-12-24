package com.example.ht.onboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "OnboardStatusDTO", description = "进件状态出参")
public class OnboardStatusDTO {
    private String applyNo;
    private String status;       // PENDING/APPROVED/REJECTED 等
    private String statusDesc;   // 文案
    private String merchantNo;   // 审核通过后回填
    private String channel;      // 渠道编码（如 WECHATPAY_SERVICE/ALIPAY_F2F）
    private String rejectReason; // 驳回原因
    private String updateTime;   // 字符串时间
}

