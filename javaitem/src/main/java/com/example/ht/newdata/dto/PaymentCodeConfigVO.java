package com.example.ht.newdata.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 商家收款码所需的公开配置（公众号 AppId + 支付回调域名）
 */
@Data
@Builder
public class PaymentCodeConfigVO {

    /** 微信公众号 AppId（OAuth 授权用） */
    private String appId;

    /** 支付/收款码回调域名 */
    private String domain;
}
