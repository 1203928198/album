package com.example.ht.user.dto;

import lombok.Data;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

@Data
public class InventoryDisplaySettingsDTO {
    @NotNull(message = "请选择库存展示模式")
    @Pattern(regexp = "hidden|exact|range", message = "库存展示模式无效")
    private String mode;
}
