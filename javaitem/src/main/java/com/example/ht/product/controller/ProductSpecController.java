package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.*;
import com.example.ht.product.service.ProductSpecService;
import com.example.ht.product.service.ProductSpecTemplateService;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * 商品规格控制器
 * 负责处理商品规格的增删改查操作，支持按规则、颜色等维度分组查询
 */
@Slf4j
@RestController
@RequestMapping("/product/specs")
@RequiredArgsConstructor
@Tag(name = "ProductSpec", description = "商品规格接口")
public class ProductSpecController {

    private final ProductSpecService productSpecService;
    private final ProductSpecTemplateService templateService;
    private final JwtUtil jwtUtil;

    /**
     * 保存商品规格
     */
    @PostMapping
    @Operation(summary = "保存商品规格", description = "创建或更新商品的规格信息，会替换所有现有规格")
    public ResponseEntity<Result<Void>> saveProductSpecs(@RequestBody ProductSpecRequest request) {
        try {
            productSpecService.saveProductSpecs(request);
            return ResponseEntity.ok(Result.success(200, "规格保存成功", null));
        } catch (Exception e) {
            log.error("保存商品规格失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "规格保存失败: " + e.getMessage()));
        }
    }

    /**
     * 更新商品规格
     */
    @PutMapping
    @Operation(summary = "更新商品规格", description = "更新商品的规格信息，会替换所有现有规格")
    public ResponseEntity<Result<Void>> updateProductSpecs(@RequestBody ProductSpecRequest request) {
        try {
            productSpecService.updateProductSpecs(request);
            return ResponseEntity.ok(Result.success(200, "规格更新成功", null));
        } catch (Exception e) {
            log.error("更新商品规格失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "规格更新失败: " + e.getMessage()));
        }
    }

    /**
     * 获取分组后的规格信息（按规则优先分组）
     */
    @GetMapping("/{productId}/grouped")
    @Operation(summary = "获取分组规格信息", description = "返回按规则和颜色分组的规格数据，规则优先")
    public ResponseEntity<Result<ProductSpecGroupedDTO>> getGroupedSpecs(@PathVariable Long productId) {
        try {
            ProductSpecGroupedDTO result = productSpecService.getProductSpecsGrouped(productId);
            return ResponseEntity.ok(Result.success(200, "查询成功", result));
        } catch (Exception e) {
            log.error("获取分组规格失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "查询失败: " + e.getMessage()));
        }
    }

    /**
     * 按规则分组获取规格信息（主要展示方式）
     */
    @GetMapping("/{productId}/rule")
    @Operation(summary = "按规则分组获取规格", description = "返回按规则分组的规格列表")
    public ResponseEntity<Result<Map<String, List<ProductSpecGroupedDTO.SpecColorGroup>>>> getSpecsByRule(
            @PathVariable Long productId) {
        try {
            Map<String, List<ProductSpecGroupedDTO.SpecColorGroup>> result =
                    productSpecService.getSpecsGroupedByRule(productId);
            return ResponseEntity.ok(Result.success(200, "查询成功", result));
        } catch (Exception e) {
            log.error("按规则分组查询规格失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "查询失败: " + e.getMessage()));
        }
    }

    /**
     * 按颜色分组获取规格信息
     */
    @GetMapping("/{productId}/color")
    @Operation(summary = "按颜色分组获取规格", description = "返回按颜色分组的规格列表")
    public ResponseEntity<Result<Map<String, List<ProductSpecGroupedDTO.ProductSpecDetail>>>> getSpecsByColor(
            @PathVariable Long productId) {
        try {
            Map<String, List<ProductSpecGroupedDTO.ProductSpecDetail>> result =
                    productSpecService.getSpecsGroupedByColor(productId);
            return ResponseEntity.ok(Result.success(200, "查询成功", result));
        } catch (Exception e) {
            log.error("按颜色分组查询规格失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "查询失败: " + e.getMessage()));
        }
    }

    /**
     * 获取所有规则列表
     */
    @GetMapping("/{productId}/rules")
    @Operation(summary = "获取所有规则", description = "返回商品的所有规则列表（去重排序）")
    public ResponseEntity<Result<List<String>>> getAllRules(@PathVariable Long productId) {
        try {
            List<String> rules = productSpecService.getAllRules(productId);
            return ResponseEntity.ok(Result.success(200, "查询成功", rules));
        } catch (Exception e) {
            log.error("获取规则列表失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "查询失败: " + e.getMessage()));
        }
    }

    /**
     * 获取所有颜色列表
     */
    @GetMapping("/{productId}/colors")
    @Operation(summary = "获取所有颜色", description = "返回商品的所有颜色列表（去重排序）")
    public ResponseEntity<Result<List<String>>> getAllColors(@PathVariable Long productId) {
        try {
            List<String> colors = productSpecService.getAllColors(productId);
            return ResponseEntity.ok(Result.success(200, "查询成功", colors));
        } catch (Exception e) {
            log.error("获取颜色列表失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "查询失败: " + e.getMessage()));
        }
    }

    /**
     * 获取商品所有规格信息
     */
    @GetMapping("/{productId}")
    @Operation(summary = "获取所有规格信息", description = "返回商品的完整规格列表")
    public ResponseEntity<Result<List<ProductSpecGroupedDTO.ProductSpecDetail>>> getAllSpecs(
            @PathVariable Long productId) {
        try {
            List<ProductSpecGroupedDTO.ProductSpecDetail> result = productSpecService.getAllSpecs(productId);
            return ResponseEntity.ok(Result.success(200, "查询成功", result));
        } catch (Exception e) {
            log.error("获取规格列表失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "查询失败: " + e.getMessage()));
        }
    }

    /**
     * 删除商品所有规格
     */
    @DeleteMapping("/{productId}")
    @Operation(summary = "删除商品规格", description = "删除指定商品的所有规格信息")
    public ResponseEntity<Result<Void>> deleteSpecs(@PathVariable Long productId) {
        try {
            productSpecService.deleteProductSpecs(productId);
            return ResponseEntity.ok(Result.success(200, "规格删除成功", null));
        } catch (Exception e) {
            log.error("删除规格失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "删除失败: " + e.getMessage()));
        }
    }

    /**
     * 检查商品是否有规格信息
     */
    @GetMapping("/{productId}/has-specs")
    @Operation(summary = "检查是否有规格", description = "检查商品是否设置了规格信息")
    public ResponseEntity<Result<Boolean>> hasSpecs(@PathVariable Long productId) {
        try {
            boolean hasSpecs = productSpecService.hasSpecs(productId);
            return ResponseEntity.ok(Result.success(200, "查询成功", hasSpecs));
        } catch (Exception e) {
            log.error("检查规格存在性失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "查询失败: " + e.getMessage()));
        }
    }

    /**
     * 创建或更新规格模板（每个用户只有一个）
     */
    @PostMapping("/template/save")
    @Operation(summary = "保存规格模板", description = "创建或更新用户的规格模板（每个用户只有一个）")
    public ResponseEntity<Result<Void>> saveTemplate(
            @RequestBody SpecTemplateDTO request,
            HttpServletRequest httpRequest) {
        try {
            Long userId = getUserIdFromRequest(httpRequest);
            templateService.saveTemplate(userId, request);
            return ResponseEntity.ok(Result.success(200, "模板保存成功", null));
        } catch (Exception e) {
            log.error("保存模板失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "保存失败: " + e.getMessage()));
        }
    }

    /**
     * 获取用户的规格模板
     */
    @GetMapping("/template/my")
    @Operation(summary = "获取我的模板", description = "获取当前用户的规格模板")
    public ResponseEntity<Result<SpecTemplateDetailDTO>> getMyTemplate(
            HttpServletRequest httpRequest) {
        try {
            Long userId = getUserIdFromRequest(httpRequest);
            SpecTemplateDetailDTO template = templateService.getMyTemplate(userId);
            return ResponseEntity.ok(Result.success(200, "查询成功", template));
        } catch (Exception e) {
            log.error("获取模板失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "查询失败: " + e.getMessage()));
        }
    }

    /**
     * 删除我的模板
     */
    @DeleteMapping("/template/my")
    @Operation(summary = "删除我的模板", description = "删除当前用户的规格模板")
    public ResponseEntity<Result<Void>> deleteMyTemplate(HttpServletRequest httpRequest) {
        try {
            Long userId = getUserIdFromRequest(httpRequest);
            boolean success = templateService.deleteMyTemplate(userId);
            if (success) {
                return ResponseEntity.ok(Result.success(200, "删除成功", null));
            } else {
                return ResponseEntity.badRequest().body(Result.error(400, "删除失败"));
            }
        } catch (Exception e) {
            log.error("删除模板失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "删除失败: " + e.getMessage()));
        }
    }

    /**
     * 从商品保存到我的模板（覆盖现有模板）
     */
    @PostMapping("/template/save-from-product")
    @Operation(summary = "从商品保存到我的模板", description = "将商品规格保存到我的模板（覆盖现有）")
    public ResponseEntity<Result<Void>> saveTemplateFromProduct(
            @RequestBody Map<String, Object> params,
            HttpServletRequest httpRequest) {
        try {
            Long userId = getUserIdFromRequest(httpRequest);
            Long productId = Long.valueOf(params.get("productId").toString());
            String templateName = params.getOrDefault("templateName", "我的规格模板").toString();

            templateService.saveTemplateFromProduct(userId, productId, templateName);
            return ResponseEntity.ok(Result.success(200, "保存模板成功", null));
        } catch (Exception e) {
            log.error("保存模板失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "保存失败: " + e.getMessage()));
        }
    }

    /**
     * 应用我的模板到商品
     */
    @PostMapping("/template/apply-to-product")
    @Operation(summary = "应用我的模板到商品", description = "将我的模板应用到指定商品")
    public ResponseEntity<Result<ProductSpecRequest>> applyMyTemplateToProduct(
            @RequestBody Map<String, Object> params,
            HttpServletRequest httpRequest) {
        try {
            Long userId = getUserIdFromRequest(httpRequest);
            Long productId = Long.valueOf(params.get("productId").toString());

            ProductSpecRequest specRequest = templateService.applyMyTemplateToProduct(
                    productId, userId);
            return ResponseEntity.ok(Result.success(200, "应用成功", specRequest));
        } catch (Exception e) {
            log.error("应用模板失败", e);
            return ResponseEntity.badRequest().body(Result.error(400, "应用失败: " + e.getMessage()));
        }
    }

    // ============ 辅助方法 ============

    private Long getUserIdFromRequest(HttpServletRequest httpRequest) {
        String token = extractToken(httpRequest);
        if (token == null) {
            throw new BusinessException(401, "未登录");
        }
        String userIdStr = jwtUtil.getUserIdFromToken(token);
        return Long.valueOf(userIdStr);
    }

    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }
}