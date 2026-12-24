package com.example.ht.product.dto;

import lombok.Data;

@Data
public class TextAppendRuleDTO {
    private String position;           // 追加位置：begin/end
    private String appendText;         // 追加文案
    private Boolean applyToAll;        // 是否应用到所有商品
    private Boolean enabled;
}
