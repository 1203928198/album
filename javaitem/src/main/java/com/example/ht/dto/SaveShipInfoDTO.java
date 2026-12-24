package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.Valid;

/**
 * 保存发货信息DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class SaveShipInfoDTO {

    /** 订单号 */
    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    /** 发货人信息 */
    @Valid
    private SenderInfo senderInfo;

    @Data
    public static class SenderInfo {
        /** 发货人姓名 */
        @NotBlank(message = "发货人姓名不能为空")
        private String name;

        /** 发货人电话 */
        @NotBlank(message = "发货人电话不能为空")
        private String phone;

        /** 发货地址 */
        @NotBlank(message = "发货地址不能为空")
        private String address;
    }
}



