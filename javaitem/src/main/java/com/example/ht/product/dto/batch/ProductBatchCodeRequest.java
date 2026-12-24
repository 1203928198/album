package com.example.ht.product.dto.batch;

import lombok.Data;
import javax.validation.constraints.*;
import java.util.List;

@Data
public class ProductBatchCodeRequest {
    @NotEmpty @Size(max = 500)
    private List<@NotNull @Positive Long> productIds;
}
