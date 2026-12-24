package com.example.ht.producttag.vo;

import lombok.Data;

@Data
public class ProductAttrTagVO {
    private Long id;
    private Integer tagType;
    private String type;
    private String name;
    private String colorHex;
    private Integer isSystem;
    private Long ownerUserId;
    private Integer sortOrder;
    private Integer status;
}
