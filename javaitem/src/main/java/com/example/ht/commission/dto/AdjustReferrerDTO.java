package com.example.ht.commission.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 调整推荐人请求DTO
 *
 * @author Claude
 * @since 2026-02-12
 */
@Data
public class AdjustReferrerDTO {

    /** 用户ID */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /** 新推荐人ID（null表示取消推荐关系） */
    private Long newReferrerId;
}
