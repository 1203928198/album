package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class ModifyPackageDTO {
    @NotNull(message = "packageId不能为空")
    private Long packageId;
    private String logisticsCompany;
    private String trackingNo;
}

