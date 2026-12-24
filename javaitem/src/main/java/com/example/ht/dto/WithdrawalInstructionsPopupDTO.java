package com.example.ht.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class WithdrawalInstructionsPopupDTO {
    private String content;
    private boolean showPopup;
}
