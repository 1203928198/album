package com.example.ht.user.dto;

import lombok.Data;

@Data
public class ProductSettingsDTO {
    private Boolean hideDescPrice;
    private Boolean autoFillPrice;
    private Boolean hideContact;
    private Boolean hideContactWay;
    private Boolean priceShielding;
    private Boolean priceExtraction;
}