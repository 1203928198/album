package com.example.ht.dto;

import lombok.Data;
import javax.validation.constraints.*;

@Data
public class WithdrawalInstructionsShownDTO {
    @NotNull
    @Min(1)
    @Max(2)
    private Integer accountType;
}
