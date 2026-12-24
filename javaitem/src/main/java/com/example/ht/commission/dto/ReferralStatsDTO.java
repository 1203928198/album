package com.example.ht.commission.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 推荐统计DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Schema(description = "推荐统计信息")
public class ReferralStatsDTO {

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "推荐码")
    private String referralCode;

    @Schema(description = "直推人数")
    private Integer directReferralCount;

    @Schema(description = "间推人数")
    private Integer indirectReferralCount;

    @Schema(description = "总推荐人数")
    private Integer totalReferralCount;

    @Schema(description = "本月新增推荐")
    private Integer monthNewReferrals;

    @Schema(description = "活跃推荐人数（30天内有订单）")
    private Integer activeReferralCount;

    @Schema(description = "累计佣金")
    private BigDecimal totalCommission;

    @Schema(description = "本月佣金")
    private BigDecimal monthCommission;

    @Schema(description = "推荐人列表（最近10个）")
    private List<ReferralUserDTO> recentReferrals;

    /**
     * 推荐用户信息
     */
    @Data
    @Schema(description = "推荐用户信息")
    public static class ReferralUserDTO {
        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "用户昵称")
        private String nickname;

        @Schema(description = "用户头像")
        private String avatar;

        @Schema(description = "推荐层级")
        private Integer level;

        @Schema(description = "绑定时间")
        private String bindTime;

        @Schema(description = "贡献佣金")
        private BigDecimal contributedCommission;
    }
}

