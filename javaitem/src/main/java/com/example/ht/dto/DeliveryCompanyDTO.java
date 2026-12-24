package com.example.ht.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 运力公司DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryCompanyDTO {

    /**
     * 微信运力公司编码，如 SF、ZTO、YTO
     */
    private String deliveryId;

    /**
     * 运力公司名称，如 顺丰速运、中通快递
     */
    private String deliveryName;
}
