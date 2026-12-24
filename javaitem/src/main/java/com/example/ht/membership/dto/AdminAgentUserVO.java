package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端-代理商用户 VO
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Data
public class AdminAgentUserVO {

    /** user_agent 主键 */
    private Long id;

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

    /** 代理商等级：1-一级 2-二级 */
    private Integer agentLevel;

    /** 代理商套餐ID（user_agent.agent_package_id → admin_package_card.id） */
    private Long agentPackageId;

    /** 代理商套餐名称 */
    private String agentPackageName;

    /** 代理商状态：1-有效 0-失效 */
    private Integer agentStatus;

    /** 成为代理商时间 */
    private LocalDateTime becomeTime;

    /** 代理到期时间（NULL=永久） */
    private LocalDateTime expireTime;

    /** 名下卡密总数（current_owner_id = userId） */
    private Integer totalCardCount;

    /** 已激活卡密数 */
    private Integer activatedCardCount;

    /** 可用（未激活）卡密数 */
    private Integer availableCardCount;

    /** 注册时间 */
    private LocalDateTime createTime;
}
