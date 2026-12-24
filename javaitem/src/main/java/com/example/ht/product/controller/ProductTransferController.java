// ProductTransferController.java
package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.product.dto.transfer.TransferRequestDTO;
import com.example.ht.product.dto.transfer.TransferResultDTO;
import com.example.ht.product.service.ProductTransferService;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/product/transfer")
@RequiredArgsConstructor
@Tag(name = "ProductTransfer", description = "商品转存统一接口")
public class ProductTransferController {

    private final ProductTransferService productTransferService;
    private final JwtUtil jwtUtil;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.feature.FeatureEntryService featureEntries;

    /**
     * 统一转存接口
     */
    @PostMapping("/execute")
    @Operation(summary = "执行商品转存")
    public Result<TransferResultDTO> executeTransfer(
            @RequestBody TransferRequestDTO request,
            HttpServletRequest httpRequest) {
        if (request != null && "single".equals(request.getTransferType())) featureEntries.requireEnabled("oneClickTransfer");
        if (request != null && "auto".equals(request.getTransferType())) featureEntries.requireEnabled("autoTransfer");
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            log.info("[转存] 用户ID: {}, 类型: {}", userId, request.getTransferType());

            TransferResultDTO result = productTransferService.executeTransfer(request,userId);

            if (result.isSuccess()) {
                return Result.success(200, result.getMessage(), result);
            } else {
                return Result.error(400, result.getMessage());
            }

        } catch (Exception e) {
            log.error("[转存] 失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 一键转存（兼容老接口）
     */
    @PostMapping("/single")
    @com.example.ht.feature.FeatureEntryRequired("oneClickTransfer")
    @Operation(summary = "一键转存单个商品")
    public Result<Long> transferSingle(
            @RequestBody Map<String, Object> params,
            HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
            Long productId = Long.valueOf(params.get("productId").toString());

            Long newProductId = productTransferService.transferSingle(userId, productId, params);

            return Result.success(200, "转存成功", newProductId);

        } catch (Exception e) {
            log.error("[一键转存] 失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 批量转存（兼容老接口）
     */
    @PostMapping("/batch")
    @Operation(summary = "批量转存商品")
    public Result<Map<String, Object>> transferBatch(
            @RequestBody Map<String, Object> params,
            HttpServletRequest httpRequest) {
        try {
            String token = extractToken(httpRequest);
            if (token == null) {
                return Result.error(401, "未登录");
            }

            Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));

            Map<String, Object> result = productTransferService.transferBatch(userId, params);

            return Result.success(200, "批量转存成功", result);

        } catch (Exception e) {
            log.error("[批量转存] 失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }
}
