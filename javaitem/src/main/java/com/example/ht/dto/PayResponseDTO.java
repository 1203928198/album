package com.example.ht.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class PayResponseDTO {
    private String appId;
    private String timeStamp;
    private String nonceStr;
    @JsonProperty("package")
    private String packageValue; // prepay_id=...
    private String signType;
    private String paySign;
    private String merchantNo;
}

