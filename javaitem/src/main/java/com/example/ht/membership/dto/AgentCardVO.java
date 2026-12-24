package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 代理商卡密VO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class AgentCardVO {

    /**
     * 卡密ID
     */
    private Integer id;

    /**
     * 卡号
     */
    private String cardAccount;

    /**
     * 会员套餐ID
     */
    private Long packageId;

    /**
     * 会员套餐名称
     */
    private String packageName;

    /**
     * 激活状态：0-未激活，1-已激活
     */
    private Integer isActivated;

    /**
     * 激活状态文本
     */
    private String activatedText;

    /**
     * 使用者用户ID
     */
    private Long userId;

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
     * 卡密类型：1=会员卡密，2=代理商卡密
     */
    private Integer cardType;

    /**
     * 卡密类型文本："会员卡密" / "代理商卡密"
     */
    private String cardTypeText;

    /**
     * 激活人用户ID
     */
    private Long activatedUserId;

    /**
     * 激活人昵称
     */
    private String activatedNickname;

    /**
     * 激活人头像URL
     */
    private String activatedAvatar;
}
