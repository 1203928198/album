package com.example.ht.controller;

import com.example.ht.annotation.AuditLog;
import com.example.ht.dto.ExtendedBatchProductOperationDTO;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.*;
import com.example.ht.service.AdminProductService;
import com.example.ht.security.PermissionService;
import com.example.ht.service.IdempotentService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 管理后台商品管理Controller
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/product")
@Tag(name = "管理后台-商品管理", description = "管理后台商品管理相关接口")
@Slf4j
public class AdminProductController {

    @Autowired
    private AdminProductService adminProductService;

    @Autowired
    private AdminPermissionUtil adminPermissionUtil;
    
    @Autowired
    private IdempotentService idempotentService;

    /**
     * 分页查询商品列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询商品列表", description = "管理员查询商品列表，支持关键词搜索和多条件筛选")
    public Result<PageResult<AdminProductDTO>> getProductList(AdminProductQueryDTO queryDTO) {
//        adminPermissionUtil.checkAdminPermission("商品列表查询");
        log.info("管理后台查询商品列表: {}", queryDTO);
        
        PageResult<AdminProductDTO> result = adminProductService.getProductList(queryDTO);
        
        return Result.success(result);
    }

    /**
     * 查询商品详情
     */
    @GetMapping("/{productId}")
    @Operation(summary = "查询商品详情", description = "根据商品ID查询商品详细信息")
    public Result<AdminProductDTO> getProductDetail(
            @Parameter(description = "商品ID") @PathVariable Long productId) {
        adminPermissionUtil.checkAdminPermission("商品详情查询", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台查询商品详情: productId={}", productId);
        
        AdminProductDTO result = adminProductService.getProductDetail(productId);
        
        return Result.success(result);
    }

    /**
     * 更新商品状态
     */
    @PutMapping("/update")
    @Operation(summary = "更新商品", description = "管理员更新商品")
    public Result<Boolean> updateProduct(@Validated @RequestBody AdminProductUpdateDTO updateDTO) {
        adminPermissionUtil.checkAdminPermission("商品管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台更新商品: {}", updateDTO);

        boolean success = adminProductService.updateProduct(updateDTO);

        return Result.success(success);
    }

    /**
     * 更新商品状态
     */
    @PutMapping("/status")
    @Operation(summary = "更新商品状态", description = "管理员更新商品状态（草稿/发布/下架）")
    public Result<Boolean> updateProductStatus(@Validated @RequestBody AdminProductUpdateDTO updateDTO) {
//        adminPermissionUtil.checkAdminPermission("商品状态管理");
        log.info("管理后台更新商品状态: {}", updateDTO);
        
        boolean success = adminProductService.updateProductStatus(updateDTO);
        
        return Result.success(success);
    }
    /**
     * 更新商品分类
     */
    @PutMapping("/category")
    @Operation(summary = "更新商品分类", description = "管理员更新商品分类（草稿/发布/下架）")
    public Result<Boolean> updateProductcategory(@Validated @RequestBody AdminProductUpdateDTO updateDTO) {
        adminPermissionUtil.checkAdminPermission("商品分类状态管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台更新商品分类: {}", updateDTO);

        boolean success = adminProductService.updateProductcategory(updateDTO);

        return Result.success(success);
    }

    /**
     * 删除商品
     */
    @DeleteMapping("/{productId}")
    @Operation(summary = "删除商品", description = "管理员删除商品")
    public Result<Boolean> deleteProduct(
            @Parameter(description = "商品ID") @PathVariable Long productId,
            @Parameter(description = "删除原因") @RequestParam(required = false) String reason) {
//        adminPermissionUtil.checkAdminPermission("商品删除管理");
        log.info("管理后台删除商品: productId={}, reason={}", productId, reason);
        
        boolean success = adminProductService.deleteProduct(productId, reason);
        
        return Result.success(success);
    }

    /**
     * 获取商品统计信息
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取商品统计信息", description = "获取商品总数、各状态商品数、库存统计等信息")
    public Result<Map<String, Object>> getProductStatistics() {
        adminPermissionUtil.checkAdminPermission("商品统计查询", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台查询商品统计信息");
        
        Map<String, Object> result = adminProductService.getProductStatistics();
        
        return Result.success(result);
    }

    /**
     * 获取商品分类统计
     */
    @GetMapping("/category-statistics")
    @Operation(summary = "获取商品分类统计", description = "获取各分类商品数量统计")
    public Result<Map<String, Object>> getCategoryStatistics() {
        adminPermissionUtil.checkAdminPermission("商品分类统计", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台查询商品分类统计");
        
        Map<String, Object> result = adminProductService.getCategoryStatistics();
        
        return Result.success(result);
    }
    
    /**
     * 批量上架商品
     */
    @PostMapping("/batch/publish")
    @Operation(summary = "批量上架商品", description = "批量将商品设置为已发布状态")
    public Result<BatchOperationResultDTO> batchPublishProducts(@Validated @RequestBody BatchProductOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量商品管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台批量上架商品: productIds={}", operationDTO.getProductIds());
        
        // 生成幂等性键
        if (operationDTO.getIdempotentKey() == null) {
            operationDTO.setIdempotentKey(idempotentService.generateKey("batch_publish", 
                    operationDTO.getProductIds(), operationDTO.getOperatorId()));
        }
        
        operationDTO.setOperationType(1);
        BatchOperationResultDTO result = adminProductService.batchPublishProducts(operationDTO);
        
        return Result.success(result);
    }
    
    /**
     * 批量下架商品
     */
    @PostMapping("/batch/unpublish")
    @Operation(summary = "批量下架商品", description = "批量将商品设置为已下架状态")
    public Result<BatchOperationResultDTO> batchUnpublishProducts(@Validated @RequestBody BatchProductOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量商品管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台批量下架商品: productIds={}", operationDTO.getProductIds());
        
        // 生成幂等性键
        if (operationDTO.getIdempotentKey() == null) {
            operationDTO.setIdempotentKey(idempotentService.generateKey("batch_unpublish", 
                    operationDTO.getProductIds(), operationDTO.getOperatorId()));
        }
        
        operationDTO.setOperationType(2);
        BatchOperationResultDTO result = adminProductService.batchUnpublishProducts(operationDTO);
        
        return Result.success(result);
    }
    
    /**
     * 批量删除商品
     */
    @PostMapping("/batch/delete")
    @Operation(summary = "批量删除商品", description = "批量删除商品（逻辑删除）")
    public Result<BatchOperationResultDTO> batchDeleteProducts(@Validated @RequestBody BatchProductOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量商品删除", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台批量删除商品: productIds={}", operationDTO.getProductIds());
        
        // 生成幂等性键
        if (operationDTO.getIdempotentKey() == null) {
            operationDTO.setIdempotentKey(idempotentService.generateKey("batch_delete", 
                    operationDTO.getProductIds(), operationDTO.getOperatorId()));
        }
        
        operationDTO.setOperationType(3);
        BatchOperationResultDTO result = adminProductService.batchDeleteProducts(operationDTO);
        
        return Result.success(result);
    }
    
    /**
     * 扩展批量修改商品价格
     */
    @PostMapping("/batch/price")
    @Operation(summary = "批量修改商品价格", description = "批量修改商品价格，支持固定价格、百分比调整等")
    @AuditLog(operationType = "BATCH_PRICE_UPDATE", operationModule = "PRODUCT", description = "批量修改商品价格", sensitive = true, riskLevel = "HIGH")
    public Result<BatchOperationResultDTO> batchUpdateProductPrice(@Validated @RequestBody ExtendedBatchProductOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量商品价格管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台批量修改商品价格: productIds={}, adjustType={}", operationDTO.getProductIds(), operationDTO.getPriceAdjustType());
        
        operationDTO.setOperationType(4);
        BatchOperationResultDTO result = adminProductService.batchUpdateProductPrice(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 批量修改商品分类
     */
    @PostMapping("/batch/category")
    @Operation(summary = "批量修改商品分类", description = "批量将商品移动到指定分类")
    @AuditLog(operationType = "BATCH_CATEGORY_UPDATE", operationModule = "PRODUCT", description = "批量修改商品分类", sensitive = false, riskLevel = "MEDIUM")
    public Result<BatchOperationResultDTO> batchUpdateProductCategory(@Validated @RequestBody ExtendedBatchProductOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量商品管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台批量修改商品分类: productIds={}, targetCategoryId={}", operationDTO.getProductIds(), operationDTO.getTargetCategoryId());
        
        operationDTO.setOperationType(5);
        BatchOperationResultDTO result = adminProductService.batchUpdateProductCategory(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 批量管理商品标签
     */
    @PostMapping("/batch/tags")
    @Operation(summary = "批量管理商品标签", description = "批量添加、移除或替换商品标签")
    @AuditLog(operationType = "BATCH_TAGS_UPDATE", operationModule = "PRODUCT", description = "批量管理商品标签", sensitive = false, riskLevel = "LOW")
    public Result<BatchOperationResultDTO> batchManageProductTags(@Validated @RequestBody ExtendedBatchProductOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量商品管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台批量管理商品标签: productIds={}, tagOperation={}", operationDTO.getProductIds(), operationDTO.getTagOperationType());
        
        operationDTO.setOperationType(6);
        BatchOperationResultDTO result = adminProductService.batchManageProductTags(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 批量审核商品
     */
    @PostMapping("/batch/audit")
    @Operation(summary = "批量审核商品", description = "批量审核商品，支持批量通过或拒绝")
    @AuditLog(operationType = "BATCH_PRODUCT_AUDIT", operationModule = "PRODUCT", description = "批量审核商品", sensitive = true, riskLevel = "HIGH")
    public Result<BatchOperationResultDTO> batchAuditProducts(@Validated @RequestBody ExtendedBatchProductOperationDTO operationDTO) {
        adminPermissionUtil.checkAdminPermission("批量商品审核", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台批量审核商品: productIds={}, auditStatus={}", operationDTO.getProductIds(), operationDTO.getAuditStatus());
        
        operationDTO.setOperationType(7);
        BatchOperationResultDTO result = adminProductService.batchAuditProducts(operationDTO);
        
        return Result.success(result);
    }

    /**
     * 查询批量操作结果
     */
    @GetMapping("/batch/result/{idempotentKey}")
    @Operation(summary = "查询批量操作结果", description = "根据幂等性键查询批量操作结果")
    public Result<BatchOperationResultDTO> getBatchOperationResult(
            @Parameter(description = "幂等性键") @PathVariable String idempotentKey) {
        adminPermissionUtil.checkAdminPermission("批量商品管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("查询批量操作结果: idempotentKey={}", idempotentKey);
        
        BatchOperationResultDTO result = idempotentService.get(idempotentKey, BatchOperationResultDTO.class);
        if (result == null) {
            return Result.error(404, "操作结果不存在或已过期");
        }
        
        return Result.success(result);
    }
}