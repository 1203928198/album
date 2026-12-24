package com.example.ht.product.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SpecTemplateDetailDTO {

    private Long templateId;

    private String templateName;

    private String description;

    private Boolean isDefault;

    private Integer specCount;

    private LocalDateTime createTime;

    private LocalDateTime lastUsedTime;

    private List<ProductSpecRequest.ProductSpecItem> specItems;
}