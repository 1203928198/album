package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import javax.validation.constraints.Pattern;

@Data
public class WithdrawalInstructionsConfigDTO {
    @NotNull
    private Boolean selfEnabled;

    @NotNull
    private Boolean commissionEnabled;

    @NotNull
    @Pattern(regexp = "ONCE|LOGIN|ALWAYS")
    private String selfFrequency = "ALWAYS";

    @NotNull
    @Pattern(regexp = "ONCE|LOGIN|ALWAYS")
    private String commissionFrequency = "ALWAYS";

    @NotNull
    @Size(max = 5000)
    private String selfInstructions;

    @NotNull
    @Size(max = 5000)
    private String commissionInstructions;
}
