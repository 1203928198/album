package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 赠送卡密请求DTO
 */
@Data
public class TransferCardDTO {

    /** 目标用户ID */
    @NotNull(message = "目标用户ID不能为空")
    private Long targetUserId;

    /** 要赠送的卡密ID列表 */
    @NotEmpty(message = "卡密列表不能为空")
    private List<Integer> cardIds;

    /** 支付方式：1=微信支付，2=佣金支付，3=免费赠送 */
    @NotNull(message = "支付方式不能为空")
    private Integer paymentMethod;

    /** 备注 */
    private String remark;
}
