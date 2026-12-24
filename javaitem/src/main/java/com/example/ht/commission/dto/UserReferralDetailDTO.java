package com.example.ht.commission.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户推荐关系详情DTO
 *
 * @author Claude
 * @since 2026-02-12
 */
@Data
public class UserReferralDetailDTO {

    /** 用户ID */
    private Long userId;

    /** 用户昵称 */
    private String nickname;

    /** 用户手机号 */
    private String phone;

    /** 当前推荐人ID */
    private Long referrerId;

    /** 当前推荐人昵称 */
    private String referrerNickname;

    /** 当前推荐人手机号 */
    private String referrerPhone;

    /** 直推下级数量 */
    private Integer directCount;

    /** 累计佣金 */
    private BigDecimal totalCommission;

    /** 可提现佣金 */
    private BigDecimal availableCommission;

    /** 绑定时间 */
    private LocalDateTime bindTime;

    /** 推荐路径 */
    private String referralPath;
}
