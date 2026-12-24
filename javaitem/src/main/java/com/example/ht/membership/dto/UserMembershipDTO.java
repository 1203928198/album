package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserMembershipDTO {
    private Long userId;
    private Boolean isVip;
    private LocalDateTime vipExpireTime;
    private String memberLevel;
    private Integer totalPurchases;
}
