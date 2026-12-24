package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端-用户会员信息 VO（会员云空间：用户套餐管理）
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Data
public class AdminUserMembershipVO {

    /** 用户ID */
    private Long userId;

    /** 用户名 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 手机号 */
    private String phone;

    /** 头像 */
    private String avatarUrl;

    /** 账号状态：1-正常 0-禁用 */
    private Integer status;

    /** 是否VIP：1-是 0-否 */
    private Integer isVip;

    /** VIP到期时间 */
    private LocalDateTime vipExpireTime;

    /** 当前套餐ID（sys_user.package_id → admin_package.id） */
    private Long packageId;

    /** 套餐名称 */
    private String packageName;

    /** 套餐等级 */
    private Integer packageLevel;

    /** 注册时间 */
    private LocalDateTime createTime;
}
