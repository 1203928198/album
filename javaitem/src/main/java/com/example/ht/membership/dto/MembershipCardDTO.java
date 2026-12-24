package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MembershipCardDTO {
    private Long id;
    private Long packageId;
    private String packageName;
    private String cardNo;
    private String password;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
}
