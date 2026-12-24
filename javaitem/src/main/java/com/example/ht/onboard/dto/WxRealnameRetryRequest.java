package com.example.ht.onboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "WxRealnameRetryRequest", description = "微信实名认证重试请求")
public class WxRealnameRetryRequest {

    @Schema(description = "商户类型")
    private String merchantType;

    @Schema(description = "门头照（文件URL）")
    private String storeHeaderPic;

    @Schema(description = "室内照（文件URL）")
    private String storeIndoorPic;

    @Schema(description = "身份证正面（文件URL）")
    private String legalCertFrontPic;

    @Schema(description = "身份证反面（文件URL）")
    private String legalCertBackPic;
}
