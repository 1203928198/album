package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 卡密信息VO（管理端展示）
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CardSecretVO {
    
    /**
     * 卡密ID
     */
    private Long id;
    
    /**
     * 卡号（完整）
     */
    private String cardAccount;
    
    /**
     * 卡号（部分隐藏，用于列表展示）
     */
    private String maskedCardAccount;
    
    /**
     * 卡密密码
     */
    private String cardPassword;
    
    /**
     * 会员套餐ID
     */
    private Long packageId;
    
    /**
     * 会员套餐名称
     */
    private String packageName;
    
    /**
     * 代理商ID（用户ID）
     */
    private Long agentId;
    
    /**
     * 代理商名称
     */
    private String agentName;
    
    /**
     * 批次号
     */
    private String batchNo;
    
    /**
     * 激活状态：0-未激活，1-已激活
     */
    private Integer isActivated;
    
    /**
     * 激活状态文本
     */
    private String activatedText;
    
    /**
     * 使用者ID
     */
    private Long userId;
    
    /**
     * 使用者名称
     */
    private String userName;
    
    /**
     * 使用时间
     */
    private LocalDateTime usedTime;
    
    /**
     * 过期时间
     */
    private LocalDateTime expireTime;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 卡密类型：1-会员卡密，2-代理商卡密
     */
    private Integer cardType;

    /**
     * 卡密类型文本
     */
    private String cardTypeText;

    /**
     * 代理商套餐ID（card_type=2时有值）
     */
    private Long agentPackageId;

    /**
     * 代理商套餐名称（card_type=2时有值）
     */
    private String agentPackageName;
}
