package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 管理员批量银行转账确认DTO
 */
@Data
@Schema(description = "管理员批量银行转账确认请求")
public class AdminWithdrawBatchTransferDTO {

    @NotEmpty(message = "提现记录ID列表不能为空")
    @Schema(description = "提现记录ID列表", required = true)
    private List<Long> withdrawIds;

    @NotNull(message = "操作员ID不能为空")
    @Schema(description = "操作员ID", required = true)
    private Long operatorId;

    @Schema(description = "批量转账备注")
    private String batchTransferRemark;

    @Schema(description = "是否自动处理", defaultValue = "false")
    private Boolean autoProcess = false;
}
