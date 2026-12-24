package com.example.ht.membership.dto;

import lombok.Data;

import java.util.List;

/**
 * 返佣配置VO（包含功能开关和配置列表）
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class CommissionConfigVO {

    /**
     * 返佣功能是否启用
     */
    private Boolean enabled;

    /**
     * 返佣配置列表
     */
    private List<PackageCommissionVO> configs;
}
