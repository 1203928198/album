package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 推荐信息DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class ReferralInfoDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 邀请码
     */
    private String inviteCode;

    /**
     * 邀请链接
     */
    private String inviteLink;

    /**
     * 二维码URL
     */
    private String qrCodeUrl;

    /**
     * 累计客户数
     */
    private Integer totalCustomers;

    /**
     * 累计收益
     */
    private BigDecimal totalEarnings;

    /**
     * 可提现金额
     */
    private BigDecimal withdrawableAmount;

    /**
     * 待结算金额
     */
    private BigDecimal pendingAmount;

    /**
     * 返佣是否启用
     */
    private Boolean referralEnabled;
}
