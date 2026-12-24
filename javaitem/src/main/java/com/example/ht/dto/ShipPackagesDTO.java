package com.example.ht.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import java.util.List;

@Data
public class ShipPackagesDTO {

    /** 订单号 */
    @NotBlank(message = "orderNo不能为空")
    private String orderNo;

    /** 包裹列表（允许为空表示仅置发货状态，不落明细） */
    @Valid
    private List<PackageDTO> packages;

    @Data
    public static class PackageDTO {
        /** 物流公司（可选） */
        private String logisticsCompany;
        /** 微信运力公司编码（如 SF、ZTO），用于上报微信物流 */
        private String deliveryId;
        /** 运单号（可选） */
        private String trackingNo;
        /** 订单项ID集合（可选） */
        private List<Long> itemIds;
    }
}

