// TransferRequestDTO.java
package com.example.ht.product.dto.transfer;

import com.example.ht.product.dto.BatchTransferRequest;
import com.example.ht.product.dto.ShopSyncRuleDTO;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class TransferRequestDTO {
    private String transferType; // single, batch, auto
    private Long sourceProductId;
    private List<Long> batchProductIds;
    private Long sourceShopId;
    private Long ruleId;
    private TransferConfigDTO config;
    private BatchTransferRequest batchRequest;
    private ShopSyncRuleDTO syncRule;
    private Map<Long, PriceOverrideDTO> priceOverrides;
}

