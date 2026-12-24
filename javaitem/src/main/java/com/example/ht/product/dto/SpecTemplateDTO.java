package com.example.ht.product.dto;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import java.util.List;

@Data
public class SpecTemplateDTO {

    @NotBlank(message = "模板名称不能为空")
    private String templateName;

    private String description;

    private Boolean isDefault = false;

    private List<ProductSpecRequest.ProductSpecItem> specItems;
}