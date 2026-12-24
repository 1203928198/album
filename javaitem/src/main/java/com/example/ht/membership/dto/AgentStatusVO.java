package com.example.ht.membership.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 代理商功能状态VO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AgentStatusVO {

    /**
     * 代理商功能是否启用
     */
    private Boolean enabled;

    /**
     * 提示消息
     */
    private String message;
}
