package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "回调记录分页查询（管理端）")
public class AdminCallbackQueryDTO {
    @Schema(description = "页码", example = "1")
    @javax.validation.constraints.NotNull(message = "page 不能为空")
    @javax.validation.constraints.Min(value = 1, message = "page 必须大于0")
    private Integer page = 1;

    @Schema(description = "每页大小", example = "20")
    @javax.validation.constraints.NotNull(message = "size 不能为空")
    @javax.validation.constraints.Min(value = 1, message = "size 必须大于0")
    private Integer size = 20;

    @Schema(description = "支付渠道，如 WECHAT/ALIPAY")
    private String channel;

    @Schema(description = "回调类型，如 PAY_SUCCESS/PAY_FAIL/REFUND_SUCCESS")
    private String callbackType;

    @Schema(description = "处理结果：0-未处理，1-处理成功，2-处理失败")
    private Integer processResult;

    @Schema(description = "是否死信：0-否，1-是")
    private Integer dead;

    @Schema(description = "起始时间，yyyy-MM-dd HH:mm:ss")
    private String startTime;

    @Schema(description = "结束时间，yyyy-MM-dd HH:mm:ss")
    private String endTime;
}

