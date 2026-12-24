package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 批量订单操作DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "批量订单操作请求")
public class BatchOrderOperationDTO {

    @Schema(description = "订单ID列表")
    @NotEmpty(message = "订单ID列表不能为空")
    private List<Long> orderIds;

    @Schema(description = "操作类型：1-批量发货，2-批量取消，3-批量完成，4-批量退款，5-批量修改状态")
    @NotNull(message = "操作类型不能为空")
    private Integer operationType;

    @Schema(description = "操作人ID")
    @NotNull(message = "操作人ID不能为空")
    private Long operatorId;

    @Schema(description = "操作原因/备注")
    private String reason;

    @Schema(description = "幂等性键，用于防重复提交")
    private String idempotentKey;

    @Schema(description = "目标状态（当operationType=5时使用）")
    private Integer targetStatus;

    @Schema(description = "快递公司（当operationType=1时使用）")
    private String expressCompany;

    @Schema(description = "快递单号（当operationType=1时使用）")
    private String expressNo;

    @Schema(description = "退款金额（当operationType=4时使用，为空时全额退款）")
    private java.math.BigDecimal refundAmount;

    @Schema(description = "操作备注（供审计日志使用）")
    private String auditRemark;

    @Schema(description = "是否发送短信通知用户")
    private Boolean sendSmsNotify = false;

    @Schema(description = "是否发送站内信通知用户")
    private Boolean sendInboxNotify = true;
}
