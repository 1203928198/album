package com.example.ht.membership.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 提现申请结果VO
 * 用于返回提现申请的处理结果
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@Schema(description = "提现申请结果")
public class WithdrawalResultVO {

    /**
     * 提现单号
     */
    @Schema(description = "提现单号")
    private String withdrawNo;

    /**
     * 提现金额（元）
     */
    @Schema(description = "提现金额（元）")
    private BigDecimal amount;

    /**
     * 状态：0-待审核，1-处理中/已完成，2-已拒绝
     */
    @Schema(description = "状态：0-待审核，1-处理中/已完成，2-已拒绝")
    private Integer status;

    /**
     * 提示消息
     */
    @Schema(description = "提示消息")
    private String message;
}
