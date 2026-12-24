package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 汇付-个人身份基本信息认证-请求DTO
 * 字段命名尽量贴近汇付文档（若有确切字段名，以文档为准）。
 */
public class HuifuKycRequestDTO {
    @Schema(description = "外部请求单号")
    private String outOrderId;
    @Schema(description = "姓名")
    private String name;
    @Schema(description = "证件类型，如 01=身份证")
    private String certType;
    @Schema(description = "证件号码")
    private String certNo;
    @Schema(description = "手机号")
    private String mobile;

    public String getOutOrderId() { return outOrderId; }
    public void setOutOrderId(String outOrderId) { this.outOrderId = outOrderId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCertType() { return certType; }
    public void setCertType(String certType) { this.certType = certType; }
    public String getCertNo() { return certNo; }
    public void setCertNo(String certNo) { this.certNo = certNo; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
}

