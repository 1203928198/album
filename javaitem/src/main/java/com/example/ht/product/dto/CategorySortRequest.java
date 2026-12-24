package com.example.ht.product.dto;

import lombok.Data;
import javax.validation.constraints.*;
import java.util.List;

@Data
public class CategorySortRequest {
    @NotNull @Min(1) @Max(2)
    private Integer level;
    @NotEmpty @Size(max = 2000)
    private List<@NotNull @Positive Long> categoryIds;
}
