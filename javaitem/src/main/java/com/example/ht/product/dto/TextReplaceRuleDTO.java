package com.example.ht.product.dto;

import lombok.Data;

@Data
public class TextReplaceRuleDTO {
    private Boolean enabled = true;
    private String originalText;
    private String replaceText;
    private String description;
    private Boolean caseSensitive = false;
    private Boolean wholeWord = false;
    private Boolean isFullReplace = false;
}
