package com.example.ht.dto.moveProducts;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Tag {
    private Long tagId;
    private String tagName;
    private String tagImage;
    private Integer itemCount;
}
