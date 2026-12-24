package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 管理后台商家更新DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminMerchantUpdateDTO {

    /**
     * 进件ID
     */
    @NotNull(message = "进件ID不能为空")
    private Long id;

    /**
     * 状态
     */
    @NotBlank(message = "状态不能为空")
    private String status;

    /**
     * 操作原因
     */
    private String reason;

    /**
     * 拒绝原因（当状态为rejected时必填）
     */
    private String rejectReason;
}