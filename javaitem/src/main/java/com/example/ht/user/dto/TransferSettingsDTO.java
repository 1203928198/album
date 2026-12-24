package com.example.ht.user.dto;


import lombok.Data;

@Data
public class TransferSettingsDTO {
    private Boolean barcodeEnabled;
    private Boolean productCodeEnabled;
    private Boolean hideDescPrice;
    private Boolean autoFillPrice;
    private Boolean hideContact;
    private Boolean hideContactImage;
}
