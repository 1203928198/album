// BatchTransferRuleService.java
package com.example.ht.product.service;

import com.example.ht.product.dto.BatchTransferRuleDTO;
import java.util.List;

public interface BatchTransferRuleService {

    /**
     * 获取用户的批量转存规则（只有一条）
     */
    BatchTransferRuleDTO getUserBatchTransferRule(Long userId);

    /**
     * 保存或更新批量转存规则
     */
    Long saveOrUpdateBatchTransferRule(Long userId, BatchTransferRuleDTO ruleDTO);

    /**
     * 删除批量转存规则
     */
    boolean deleteBatchTransferRule(Long userId);

    /**
     * 应用批量转存规则到商品
     */
    void applyBatchTransferRule(com.example.ht.product.entity.Product product, BatchTransferRuleDTO rule);
}