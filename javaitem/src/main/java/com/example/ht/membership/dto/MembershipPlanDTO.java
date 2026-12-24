package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class MembershipPlanDTO {
    private Long id;
    private String packageName;
    private String packageDesc;
    private BigDecimal price;
    private Integer durationDays;
    private List<String> benefits; // 反序列化后的权益
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
