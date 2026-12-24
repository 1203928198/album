package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 推荐客户DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class ReferralCustomerDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 客户用户ID
     */
    private Long userId;

    /**
     * 客户昵称
     */
    private String nickname;

    /**
     * 客户头像
     */
    private String avatar;

    /**
     * 客户手机号（脱敏）
     */
    private String phone;

    /**
     * 推荐来源：1=邀请链接，2=店铺分享链接，3=二维码
     */
    private Integer referralSource;

    /**
     * 推荐来源文本
     */
    private String referralSourceText;

    /**
     * 注册时间
     */
    private LocalDateTime referralTime;

    /**
     * 首次购买时间
     */
    private LocalDateTime firstPurchaseTime;

    /**
     * 累计返佣金额
     */
    private BigDecimal totalCommission;

    /**
     * 是否已购买会员
     */
    private Boolean hasPurchased;

    /**
     * 会员等级
     */
    private String memberLevel;

    /**
     * 累计贡献金额
     */
    private BigDecimal totalContribution;
}
