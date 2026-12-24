package com.example.ht.commission.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 推荐码DTO
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@Schema(description = "推荐码信息")
public class ReferralCodeDTO {

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "推荐码")
    private String referralCode;

    @Schema(description = "推荐人ID")
    private Long referrerId;

    @Schema(description = "推荐人昵称")
    private String referrerNickname;

    @Schema(description = "已推荐人数")
    private Integer referralCount;

    @Schema(description = "直推人数")
    private Integer directReferralCount;

    @Schema(description = "间推人数")
    private Integer indirectReferralCount;

    @Schema(description = "推荐链接")
    private String referralLink;
}

