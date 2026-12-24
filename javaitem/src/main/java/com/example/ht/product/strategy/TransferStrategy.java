// TransferStrategy.java
package com.example.ht.product.strategy;

import com.example.ht.product.context.TransferContext;
import com.example.ht.product.entity.Product;
import java.math.BigDecimal;
import java.util.Map;

public interface TransferStrategy {

    /**
     * 应用转存策略
     */
    Product applyTransferStrategy(Product sourceProduct, Product targetProduct, TransferContext context);

    /**
     * 处理价格
     */
    String processPrice(String originalPrice, Map<String, Object> priceRule);

    /**
     * 处理描述
     */
    String processDescription(String description, Map<String, Object> textRules);

    /**
     * 处理分类
     */
    String processCategory(String originalCategory, Map<String, Object> categoryRules);

    /**
     * 处理规格
     */
    String processSpec(String originalSpec, Map<String, Object> specRules);
}