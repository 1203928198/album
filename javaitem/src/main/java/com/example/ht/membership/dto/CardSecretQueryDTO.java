package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 卡密查询条件DTO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CardSecretQueryDTO {
    
    /**
     * 页码
     */
    private Integer page = 1;
    
    /**
     * 每页数量
     */
    private Integer pageSize = 10;
    
    /**
     * 会员套餐ID
     */
    private Long packageId;
    
    /**
     * 代理商ID（用户ID）
     */
    private Long agentId;
    
    /**
     * 激活状态：0-未激活，1-已激活
     */
    private Integer isActivated;
    
    /**
     * 创建时间开始
     */
    private LocalDateTime startTime;
    
    /**
     * 创建时间结束
     */
    private LocalDateTime endTime;
    
    /**
     * 卡号（模糊搜索）
     */
    private String cardAccount;

    /**
     * 卡密类型：1-会员卡密，2-代理商卡密
     */
    private Integer cardType;
}
