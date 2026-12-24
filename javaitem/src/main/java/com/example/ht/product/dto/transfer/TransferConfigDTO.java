// TransferConfigDTO.java
package com.example.ht.product.dto.transfer;

import lombok.Data;

@Data
public class TransferConfigDTO {
    private String strategyType; // simple, batch, auto, rule
    private PriceRuleDTO priceRule;
    private VisibilityRuleDTO visibilityRule;
    private TextRuleDTO textRule;
    private CategoryRuleDTO categoryRule;
    private SpecRuleDTO specRule;
    private Boolean copySpecs = true;
    private Boolean adjustStock = false;
    private Integer newStock;
    private Boolean publishImmediately = true;
    private String codeStrategy;
    private String unpublishAt;
}


