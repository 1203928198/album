package com.example.ht.producttag.dto;

import lombok.Data;

import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class ProductAttrTagUpdateDTO {
    @Size(max = 50, message = "name 最长 50")
    private String name;

    @Pattern(regexp = "^$|^#?[0-9a-fA-F]{6}$", message = "colorHex 格式应为 #RRGGBB")
    private String colorHex;

    private Integer sortOrder;

    private Integer status;
}
