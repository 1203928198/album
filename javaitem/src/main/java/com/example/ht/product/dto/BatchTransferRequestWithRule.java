package com.example.ht.product.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class BatchTransferRequestWithRule extends BatchTransferRequest {
    /**
     * 是否使用批量转存规则
     */
    private Boolean useBatchRule = false;

    /**
     * 使用哪个规则（如果为null则使用默认规则）
     */
    private Long ruleId;
}