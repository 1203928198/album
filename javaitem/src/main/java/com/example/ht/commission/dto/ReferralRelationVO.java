package com.example.ht.commission.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端-推荐关系列表行 VO（关系列表独立页，多行展示）
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Data
public class ReferralRelationVO {

    /** 关系记录ID（user_referral.id） */
    private Long id;

    /** 下级用户ID */
    private Long userId;

    /** 下级昵称 */
    private String nickname;

    /** 下级账号（sys_user.username，昵称为空时可辅助识别） */
    private String username;

    /** 下级手机号 */
    private String phone;

    /** 下级账号状态：1-正常 0-禁用 */
    private Integer userStatus;

    /** 推荐人用户ID */
    private Long referrerId;

    /** 推荐人昵称 */
    private String referrerNickname;

    /** 推荐人账号（sys_user.username） */
    private String referrerUsername;

    /** 推荐人手机号 */
    private String referrerPhone;

    /** 该下级的直推下级数量 */
    private Integer directCount;

    /** 绑定时间 */
    private LocalDateTime bindTime;

    /** 关系创建时间 */
    private LocalDateTime createTime;
}
