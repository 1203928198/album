// PriceRuleDTO.java
package com.example.ht.product.dto.transfer;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class PriceRuleDTO {
    private String markupType; // fixed, ratio, uniform
    private BigDecimal markupValue;
    private BigDecimal uniformPrice;
    private Boolean removeOriginalPrice = false;
    private Boolean removeOfficialPrice = false;
    private Boolean roundToTwoDecimal = false;
    private String priceMethod; // add, subtract
}