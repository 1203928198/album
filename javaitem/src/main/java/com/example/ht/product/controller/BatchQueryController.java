package com.example.ht.product.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.service.impl.BatchQueryServiceImpl;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 批量查询控制器 - 减少前端请求次数
 * 
 * @author ht
 * @since 2024-03-02
 */
@Slf4j
@RestController
@RequestMapping("/batch")
@RequiredArgsConstructor
@Tag(name = "Batch", description = "批量查询接口")
public class BatchQueryController {

    private final BatchQueryServiceImpl batchQueryService;
    private final JwtUtil jwtUtil;

    /**
     * 批量获取用户相册页面所需的所有数据
     * 替代原来的多个单独请求，一次性返回所有数据
     */
    @GetMapping("/user/{userId}/album-data")
    @Operation(summary = "批量获取用户相册数据", 
               description = "一次性获取用户信息、商品列表、分类树、动态统计等数据")
    public Result<Map<String, Object>> getAlbumData(
            @PathVariable Long userId,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size,
            @RequestParam(value = "sortType", defaultValue = "comprehensive") String sortType,
            @RequestParam(value = "priceAscending", defaultValue = "true") Boolean priceAscending,
            @RequestParam(value = "keyword", defaultValue = "") String keyword,
            @RequestParam(value = "startTime", defaultValue = "") String startTime,
            @RequestParam(value = "endTime", defaultValue = "") String endTime,
            @RequestParam(value = "categoryList", defaultValue = "") String categoryList,
            @RequestParam(value = "sourceList", defaultValue = "") String sourceList,
            HttpServletRequest request) {
        
        try {
            log.info("[批量查询] 获取用户相册数据，用户ID：{}，页码：{}", userId, page);
            
            // 获取当前用户ID
            Long currentUserId = getCurrentUserId(request);
            
            // 并行获取所有数据
            CompletableFuture<Map<String, Object>> userProfileFuture = 
                CompletableFuture.supplyAsync(() -> batchQueryService.getUserProfile(userId));
                
            CompletableFuture<ProductPageResult> productsFuture =
                CompletableFuture.supplyAsync(() -> batchQueryService.getProductsByUserId(
                        userId,
                        currentUserId,
                        sortType,
                        priceAscending,
                        keyword,
                        startTime,
                        endTime,
                        sourceList,
                        categoryList,
                        page,
                        size
                ));
                
            CompletableFuture<Map<String, Object>> categoryTreeFuture = 
                CompletableFuture.supplyAsync(() -> batchQueryService.getCategoryTree(userId));
                
            CompletableFuture<Map<String, Object>> dynamicStatsFuture = 
                CompletableFuture.supplyAsync(() -> batchQueryService.getDynamicStats(userId));
                
            CompletableFuture<Map<String, Object>> shopHomeFuture = 
                CompletableFuture.supplyAsync(() -> batchQueryService.getShopHome(userId));

            // 等待所有异步任务完成
            Map<String, Object> userProfile = userProfileFuture.get();
            ProductPageResult products = productsFuture.get();
            Map<String, Object> categoryTree = categoryTreeFuture.get();
            Map<String, Object> dynamicStats = dynamicStatsFuture.get();
            Map<String, Object> shopHome = shopHomeFuture.get();

            // 组装返回结果
            Map<String, Object> result = new HashMap<>();
            result.put("userProfile", userProfile);
            result.put("products", products);
            result.put("categoryTree", categoryTree);
            result.put("dynamicStats", dynamicStats);
            result.put("shopHome", shopHome);
            result.put("timestamp", System.currentTimeMillis());

            log.info("[批量查询] 数据获取完成，用户ID：{}", userId);
            return Result.success(result);
            
        } catch (Exception e) {
            log.error("[批量查询] 获取用户相册数据失败，用户ID：{}", userId, e);
            return Result.error(500, "获取数据失败: " + e.getMessage());
        }
    }

    /**
     * 获取用户基本信息（带缓存）
     */
    @GetMapping("/user/{userId}/profile")
    @Operation(summary = "获取用户基本信息")
    @Cacheable(value = "userProfile", key = "#userId")
    public Result<Map<String, Object>> getUserProfile(@PathVariable Long userId) {
        try {
            Map<String, Object> profile = batchQueryService.getUserProfile(userId);
            return Result.success(profile);
        } catch (Exception e) {
            log.error("[用户信息] 获取失败，用户ID：{}", userId, e);
            return Result.error(500, "获取用户信息失败");
        }
    }

    /**
     * 获取动态统计信息（带缓存）
     */
    @GetMapping("/user/{userId}/dynamic-stats")
    @Operation(summary = "获取动态统计信息")
    @Cacheable(value = "dynamicStats", key = "#userId")
    public Result<Map<String, Object>> getDynamicStats(@PathVariable Long userId) {
        try {
            Map<String, Object> stats = batchQueryService.getDynamicStats(userId);
            return Result.success(stats);
        } catch (Exception e) {
            log.error("[动态统计] 获取失败，用户ID：{}", userId, e);
            return Result.error(500, "获取统计信息失败");
        }
    }

    /**
     * 从请求中提取当前用户ID
     */
    private Long getCurrentUserId(HttpServletRequest request) {
        try {
            String token = extractToken(request);
            if (token != null) {
                return Long.valueOf(jwtUtil.getUserIdFromToken(token));
            }
        } catch (Exception ignored) {
            // 忽略异常，返回null
        }
        return null;
    }

    /**
     * 提取Token
     */
    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }
}
