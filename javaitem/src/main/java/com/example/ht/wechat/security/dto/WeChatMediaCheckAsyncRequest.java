package com.example.ht.wechat.security.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class WeChatMediaCheckAsyncRequest {

    @JsonProperty("media_url")
    private String mediaUrl;

    @JsonProperty("media_type")
    private Integer mediaType;

    @JsonProperty("version")
    private Integer version = 2;

    @JsonProperty("scene")
    private Integer scene;

    @JsonProperty("openid")
    private String openid;
}

