package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 管理端-修改代理商套餐请求
 * <p>语义：更新 user_agent.agent_package_id / agent_level（取自 admin_package_card.agent_level），
 * 并同步 sys_user.is_agent / agent_level；expireTime 不传时——原到期时间有效则保留，否则按
 * 「当前时间 + 套餐时长（duration_type: 1天/2月/3年 × duration_value）」重算。
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Data
public class AdminUpdateAgentPackageDTO {

    /** 目标代理商套餐ID（admin_package_card.id） */
    @NotNull(message = "代理商套餐ID不能为空")
    private Long agentPackageId;

    /** 到期时间（可选；不传按上述语义自动处理） */
    private LocalDateTime expireTime;
}
