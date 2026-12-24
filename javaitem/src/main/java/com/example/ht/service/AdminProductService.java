package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.*;

import java.util.Map;

/**
 * 管理后台商品管理Service接口
 *
 * @author ht
 * @since 2024-01-01
 */
public interface AdminProductService {

    PageResult<AdminProductDTO> getProductList(AdminProductQueryDTO queryDTO);

    AdminProductDTO getProductDetail(Long productId);

    boolean updateProduct(AdminProductUpdateDTO updateDTO);

    boolean updateProductStatus(AdminProductUpdateDTO updateDTO);

    boolean updateProductcategory(AdminProductUpdateDTO updateDTO);

    boolean deleteProduct(Long productId, String reason);

    Map<String, Object> getProductStatistics();

    Map<String, Object> getCategoryStatistics();

    com.example.ht.dto.BatchOperationResultDTO batchPublishProducts(com.example.ht.dto.BatchProductOperationDTO operationDTO);

    com.example.ht.dto.BatchOperationResultDTO batchUnpublishProducts(com.example.ht.dto.BatchProductOperationDTO operationDTO);

    com.example.ht.dto.BatchOperationResultDTO batchDeleteProducts(com.example.ht.dto.BatchProductOperationDTO operationDTO);

    // 新增：扩展批量操作（占位最小实现用）
    com.example.ht.dto.BatchOperationResultDTO batchUpdateProductPrice(com.example.ht.dto.ExtendedBatchProductOperationDTO operationDTO);
    com.example.ht.dto.BatchOperationResultDTO batchUpdateProductCategory(com.example.ht.dto.ExtendedBatchProductOperationDTO operationDTO);
    com.example.ht.dto.BatchOperationResultDTO batchManageProductTags(com.example.ht.dto.ExtendedBatchProductOperationDTO operationDTO);
    com.example.ht.dto.BatchOperationResultDTO batchAuditProducts(com.example.ht.dto.ExtendedBatchProductOperationDTO operationDTO);
    
    // 批量操作结果查询
    com.example.ht.dto.BatchOperationResultDTO getBatchOperationResult(String idempotentKey);
}