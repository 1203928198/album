package com.example.ht.membership.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 下级代理商VO
 *
 * @author BlackJack
 * @date 2026-02-19
 */
@Data
public class SubordinateVO {

    /** 用户ID */
    private Long userId;

    /** 昵称 */
    private String nickname;

    /** 头像 */
    private String avatar;

    /** 代理商等级：1=1级代理商，2=2级代理商 */
    private Integer agentLevel;

    /** 代理商套餐名称 */
    private String packageName;

    /** 成为代理商时间 */
    private LocalDateTime becomeTime;

    /** 绑定（推荐）时间 */
    private LocalDateTime bindTime;
}
