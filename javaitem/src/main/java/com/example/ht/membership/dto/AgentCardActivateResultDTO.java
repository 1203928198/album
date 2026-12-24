package com.example.ht.membership.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 代理商卡密激活结果DTO
 *
 * @author BlackJack
 * @date 2026-02-15
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AgentCardActivateResultDTO {
    /** 套餐名称 */
    private String packageName;
    /** 赠送卡密数量 */
    private Integer cardCount;
    /** 批发折扣率 */
    private BigDecimal discountRate;
}
