// TextRuleDTO.java
package com.example.ht.product.dto.transfer;

import com.example.ht.product.dto.TextAppendRuleDTO;
import com.example.ht.product.dto.TextReplaceRuleDTO;
import lombok.Data;
import java.util.List;

@Data
public class TextRuleDTO {
    private List<TextReplaceRuleDTO> replaceRules;
    private TextAppendRuleDTO appendRules;
    private Boolean filterContactInfo = false;
}