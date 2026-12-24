package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 更新物流信息DTO
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
@Schema(description = "更新物流信息DTO")
public class UpdateLogisticsDTO {

    @NotBlank(message = "订单号不能为空")
    @Schema(description = "订单号", required = true)
    private String orderNo;

    @NotBlank(message = "快递公司不能为空")
    @Schema(description = "快递公司代码", required = true, example = "SF")
    private String logisticsCompany;

    @NotBlank(message = "快递单号不能为空")
    @Schema(description = "快递单号", required = true)
    private String trackingNo;
}


