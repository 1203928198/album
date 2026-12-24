package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 汇付-个人身份基本信息认证-响应DTO
 * 注意：真实字段请以汇付文档为准，这里仅给出典型字段位。
 */
public class HuifuKycResponseDTO {
    @Schema(description = "汇付返回码")
    private String respCode;
    @Schema(description = "返回信息")
    private String respMsg;
    @Schema(description = "是否通过 true/false")
    private Boolean passed;
    @Schema(description = "渠道流水号/交易单号")
    private String transNo;
    @Schema(description = "风险等级/原因等扩展信息(JSON)")
    private String extra;

    public String getRespCode() { return respCode; }
    public void setRespCode(String respCode) { this.respCode = respCode; }
    public String getRespMsg() { return respMsg; }
    public void setRespMsg(String respMsg) { this.respMsg = respMsg; }
    public Boolean getPassed() { return passed; }
    public void setPassed(Boolean passed) { this.passed = passed; }
    public String getTransNo() { return transNo; }
    public void setTransNo(String transNo) { this.transNo = transNo; }
    public String getExtra() { return extra; }
    public void setExtra(String extra) { this.extra = extra; }
}

