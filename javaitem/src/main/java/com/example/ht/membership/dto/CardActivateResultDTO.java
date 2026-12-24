package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 卡密激活结果DTO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CardActivateResultDTO {
    
    /**
     * 套餐名称
     */
    private String packageName;
    
    /**
     * 会员开始时间
     */
    private LocalDateTime startTime;
    
    /**
     * 会员到期时间
     */
    private LocalDateTime endTime;
    
    /**
     * 套餐有效期（天）
     */
    private Integer validDays;
}
