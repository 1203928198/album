package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 卡密导出DTO（Excel导出用）
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CardSecretExportDTO {
    
    /**
     * 卡号
     */
    private String cardAccount;
    
    /**
     * 卡密密码
     */
    private String cardPassword;
    
    /**
     * 会员套餐名称
     */
    private String packageName;
    
    /**
     * 代理商名称
     */
    private String agentName;
    
    /**
     * 激活状态
     */
    private String activatedText;
    
    /**
     * 使用者名称
     */
    private String userName;
    
    /**
     * 使用时间
     */
    private LocalDateTime usedTime;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
