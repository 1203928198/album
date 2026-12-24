// TransferContext.java
package com.example.ht.product.context;

import lombok.Data;
import java.util.Map;

@Data
public class TransferContext {
    private Long userId;
    private String strategyType;
    private Map<String, Object> priceRules;
    private Map<String, Object> visibilityRules;
    private Map<String, Object> textRules;
    private Map<String, Object> categoryRules;
    private Map<String, Object> specRules;
    private Object multiPriceRules;
    private Map<String, Object> otherConfig;

    public boolean shouldCopySpecs() {
        if (otherConfig == null) {
            return true;
        }
        return Boolean.TRUE.equals(otherConfig.getOrDefault("copySpecs", true));
    }

    public boolean shouldPublishImmediately() {
        if (otherConfig == null) {
            return true;
        }
        return Boolean.TRUE.equals(otherConfig.getOrDefault("publishImmediately", true));
    }
}
