package com.example.ht.onboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 商家进件状态转换DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(name = "OnboardStatusTransitionDTO", description = "商家进件状态转换参数")
public class OnboardStatusTransitionDTO {

    @Schema(description = "操作人ID")
    private Long operatorId;

    @Schema(description = "操作人姓名")
    private String operatorName;

    @Schema(description = "审核备注")
    private String comment;

    @Schema(description = "拒绝原因码（审核拒绝时必填）")
    private String rejectReasonCode;

    @Schema(description = "拒绝原因描述（审核拒绝时必填）")
    private String rejectReasonDesc;

    @Schema(description = "商户号（审核通过时可填）")
    private String merchantNo;

    @Schema(description = "支付渠道掩码（审核通过时可填）")
    private Integer channelMask;

    @Schema(description = "操作时间戳")
    private Long operationTimestamp;

    /**
     * 创建审核通过的转换参数
     */
    public static OnboardStatusTransitionDTO createForApproval(Long operatorId, String operatorName,
                                                               String comment, String merchantNo, Integer channelMask) {
        OnboardStatusTransitionDTO dto = new OnboardStatusTransitionDTO();
        dto.setOperatorId(operatorId);
        dto.setOperatorName(operatorName);
        dto.setComment(comment);
        dto.setMerchantNo(merchantNo);
        dto.setChannelMask(channelMask);
        dto.setOperationTimestamp(System.currentTimeMillis());
        return dto;
    }

    /**
     * 创建审核拒绝的转换参数
     */
    public static OnboardStatusTransitionDTO createForRejection(Long operatorId, String operatorName,
                                                                String comment, String rejectReasonCode, String rejectReasonDesc) {
        OnboardStatusTransitionDTO dto = new OnboardStatusTransitionDTO();
        dto.setOperatorId(operatorId);
        dto.setOperatorName(operatorName);
        dto.setComment(comment);
        dto.setRejectReasonCode(rejectReasonCode);
        dto.setRejectReasonDesc(rejectReasonDesc);
        dto.setOperationTimestamp(System.currentTimeMillis());
        return dto;
    }

    /**
     * 创建状态转换的转换参数
     */
    public static OnboardStatusTransitionDTO createForStatusChange(Long operatorId, String operatorName, String comment) {
        OnboardStatusTransitionDTO dto = new OnboardStatusTransitionDTO();
        dto.setOperatorId(operatorId);
        dto.setOperatorName(operatorName);
        dto.setComment(comment);
        dto.setOperationTimestamp(System.currentTimeMillis());
        return dto;
    }


    // ========= 兼容别名：为现有调用保留的工厂方法 =========
    public static OnboardStatusTransitionDTO forApproval(Long operatorId, String operatorName,
                                                         String comment, String merchantNo, Integer channelMask) {
        return createForApproval(operatorId, operatorName, comment, merchantNo, channelMask);
    }

    public static OnboardStatusTransitionDTO forRejection(Long operatorId, String operatorName,
                                                          String comment, String rejectReasonCode) {
        return createForRejection(operatorId, operatorName, comment, rejectReasonCode, null);
    }

    public static OnboardStatusTransitionDTO forSupplement(Long operatorId, String operatorName,
                                                           String comment) {
        return createForStatusChange(operatorId, operatorName, comment);
    }

    public static OnboardStatusTransitionDTO forResubmit(Long operatorId, String comment) {
        return createForStatusChange(operatorId, null, comment);
    }
}