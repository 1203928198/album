package com.example.ht.dto;

import lombok.Data;

@Data
public class ShopVisitLogRequest {
    private Long shopUserId;
    private String pageUrl;
    private String referrerUrl;
    private String deviceType;
}

