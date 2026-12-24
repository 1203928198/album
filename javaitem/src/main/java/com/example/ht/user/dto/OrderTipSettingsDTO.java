package com.example.ht.user.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/**
 * 卖家在买家确认订单页展示的下单提示。
 */
@Data
public class OrderTipSettingsDTO {

    @Size(max = 400, message = "下单提示不能超过400字")
    private String content;
}
