// ProductTransferService.java
package com.example.ht.product.service;

import com.example.ht.product.dto.transfer.TransferRequestDTO;
import com.example.ht.product.dto.transfer.TransferResultDTO;
import java.util.Map;

public interface ProductTransferService {

    /**
     * 执行转存操作
     */
    TransferResultDTO executeTransfer(TransferRequestDTO request,Long userId);

    /**
     * 一键转存（单个）
     */
    Long transferSingle(Long userId, Long sourceProductId, Map<String, Object> config);

    /**
     * 批量转存
     */
    Map<String, Object> transferBatch(Long userId, Map<String, Object> request);

    /**
     * 自动同步
     */
    Boolean autoSync(Long userId, Long sourceShopId, Map<String, Object> rule);
}