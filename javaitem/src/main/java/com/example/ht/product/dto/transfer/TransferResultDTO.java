// TransferResultDTO.java
package com.example.ht.product.dto.transfer;

import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class TransferResultDTO {
    private boolean success;
    private String message;
    private Long newProductId;
    private List<Long> newProductIds;
    private List<TransferDetailDTO> details;
    private Map<String, Object> summary;

    @Data
    public static class TransferDetailDTO {
        private Long sourceProductId;
        private Long newProductId;
        private String status; // success, failed
        private String error;
        private String sourceName;
        private String newPrice;
    }
}