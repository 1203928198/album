package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.ProductAuditDTO;
import com.example.ht.entity.ProductAudit;
import com.example.ht.security.PermissionService;
import com.example.ht.service.ProductAuditService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/**
 * 商品审核管理控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/admin/audit")
@RequiredArgsConstructor
@Tag(name = "管理后台-商品审核", description = "商品审核管理相关接口")
public class AdminAuditController {

    private final ProductAuditService productAuditService;
    private final AdminPermissionUtil adminPermissionUtil;

    /**
     * 获取待审核商品列表
     */
    @GetMapping("/pending")
    @Operation(summary = "获取待审核商品列表", description = "获取所有待审核的商品")
    public Result<List<ProductAuditDTO>> getPendingAudits() {
        adminPermissionUtil.checkAdminPermission("商品审核管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台查询待审核商品列表");
        
        List<ProductAuditDTO> result = productAuditService.getPendingAudits();
        
        return Result.success(result);
    }

    /**
     * 审核商品
     */
    @PostMapping("/review/{auditId}")
    @Operation(summary = "审核商品", description = "对商品进行审核处理")
    public Result<Boolean> auditProduct(
            @Parameter(description = "审核记录ID") @PathVariable Long auditId,
            @Parameter(description = "审核状态：1-通过，2-拒绝") @RequestParam @NotNull Integer auditStatus,
            @Parameter(description = "审核意见") @RequestParam(required = false) String auditComment,
            @Parameter(description = "违规类型") @RequestParam(required = false) Integer violationType,
            @Parameter(description = "违规原因") @RequestParam(required = false) String violationReason) {
        
        adminPermissionUtil.checkAdminPermission("商品审核管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台审核商品: auditId={}, auditStatus={}", auditId, auditStatus);
        
        // 获取当前管理员ID（简化处理）
        Long auditorId = 1L; // 实际应该从当前登录用户获取
        
        boolean success = productAuditService.auditProduct(auditId, auditorId, auditStatus, 
                auditComment, violationType, violationReason);
        
        return Result.success(success);
    }

    /**
     * 获取商品审核历史
     */
    @GetMapping("/history/{productId}")
    @Operation(summary = "获取商品审核历史", description = "获取指定商品的所有审核记录")
    public Result<List<ProductAudit>> getAuditHistory(
            @Parameter(description = "商品ID") @PathVariable Long productId) {
        
        adminPermissionUtil.checkAdminPermission("商品审核查询", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台查询商品审核历史: productId={}", productId);
        
        List<ProductAudit> result = productAuditService.getAuditHistory(productId);
        
        return Result.success(result);
    }

    /**
     * 获取审核统计信息
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取审核统计信息", description = "获取审核相关的统计数据")
    public Result<Map<String, Object>> getAuditStatistics() {
        adminPermissionUtil.checkAdminPermission("商品审核统计", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("管理后台查询审核统计信息");
        
        Map<String, Object> result = productAuditService.getAuditStatistics();
        
        return Result.success(result);
    }

    /**
     * 获取违规文案模板
     */
    @GetMapping("/violation-template/{violationType}")
    @Operation(summary = "获取违规文案模板", description = "根据违规类型获取对应的文案模板")
    public Result<String> getViolationTemplate(
            @Parameter(description = "违规类型") @PathVariable String violationType) {
        
        adminPermissionUtil.checkAdminPermission("商品审核管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("获取违规文案模板: violationType={}", violationType);
        
        String template = productAuditService.getViolationTemplate(violationType);
        
        return Result.success(template);
    }

    /**
     * 提交商品审核
     */
    @PostMapping("/submit/{productId}")
    @Operation(summary = "提交商品审核", description = "将商品提交到审核流程")
    public Result<Long> submitAudit(
            @Parameter(description = "商品ID") @PathVariable Long productId) {
        
        adminPermissionUtil.checkAdminPermission("商品审核管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("提交商品审核: productId={}", productId);
        
        Long auditId = productAuditService.submitAudit(productId);
        
        return Result.success(auditId);
    }

    /**
     * 自动检测商品违规内容
     */
    @PostMapping("/auto-detect/{productId}")
    @Operation(summary = "自动检测违规内容", description = "对商品进行自动违规检测")
    public Result<Map<String, Object>> autoDetectViolation(
            @Parameter(description = "商品ID") @PathVariable Long productId) {
        
        adminPermissionUtil.checkAdminPermission("商品审核管理", PermissionService.PERM_PRODUCT_CATALOG);
        log.info("自动检测商品违规内容: productId={}", productId);
        
        Map<String, Object> result = productAuditService.autoDetectViolation(productId);
        
        return Result.success(result);
    }
}