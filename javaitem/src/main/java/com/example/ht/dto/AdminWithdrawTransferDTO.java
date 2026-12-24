package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 管理员银行转账确认DTO
 */
@Data
@Schema(description = "管理员银行转账确认请求")
public class AdminWithdrawTransferDTO {

    @NotNull(message = "操作员ID不能为空")
    @Schema(description = "操作员ID", required = true)
    private Long operatorId;

    @NotBlank(message = "转账备注不能为空")
    @Schema(description = "转账备注", required = true)
    private String transferRemark;

    @Schema(description = "银行流水号")
    private String bankTransactionNo;

    @Schema(description = "实际转账金额")
    private BigDecimal actualTransferAmount;

    @Schema(description = "转账手续费")
    private BigDecimal transferFee;

    @Schema(description = "转账时间")
    private String transferTime;
}
