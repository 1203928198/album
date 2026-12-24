package com.example.ht.user.dto;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.util.List;

@Data
public class DeliveryTemplateDTO {
    private Long id;

    @NotBlank(message = "模板名称不能为空")
    private String name;

    private String type;

    private BigDecimal fixedPrice;

    private String expressCompany;

    private Boolean isDefault;

    private Boolean requireIdCard;

    private String notDeliveryAreas;

    private Boolean expressEnabled;

    private Boolean pickupEnabled;

    private String expressOrderTip;

    private String pickupOrderTip;

    private Boolean pickupNeedContact;

    private List<ShippingAreaDTO> shippingAreas;
}