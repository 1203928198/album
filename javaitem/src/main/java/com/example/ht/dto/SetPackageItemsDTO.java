package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

@Data
public class SetPackageItemsDTO {
    @NotNull(message = "packageId不能为空")
    private Long packageId;
    private List<Long> itemIds;
}

