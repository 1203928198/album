package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 卡密详情VO（用于复制分发）
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CardDetailVO {

    /**
     * 卡密ID
     */
    private Integer id;

    /**
     * 卡号（完整）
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
     * 过期时间
     */
    private LocalDateTime expireTime;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
