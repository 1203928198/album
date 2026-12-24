package com.example.ht.ocr.controller;

import com.example.ht.common.Result;
import com.example.ht.ocr.service.TransferOcrStatsService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/ocr/transfer-stats")
@RequiredArgsConstructor
@Tag(name = "管理后台-转存OCR识别统计", description = "转存OCR识别统计概览/用户列表/商品列表/使用趋势")
public class TransferOcrStatsController {

    private final TransferOcrStatsService ocrStatsService;
    private final com.example.ht.ocrstats.OcrStatsReadService statsReadService;
    private final AdminPermissionUtil adminPermissionUtil;

    @GetMapping("/overview")
    @Operation(summary = "转存OCR识别概览", description = "总量卡片 + 商品类型待识别 + 识别类型待识别")
    public Result<Map<String, Object>> overview() {
        requireAdmin("查看转存OCR识别统计概览");
        try {
            return Result.success(statsReadService.overview());
        } catch (Exception e) {
            log.warn("查询转存OCR识别概览失败", e);
            return Result.error("查询转存OCR识别概览失败: " + e.getMessage());
        }
    }

    @GetMapping("/query")
    @Operation(summary = "OCR用户列表", description = "按用户聚合转存OCR识别情况，支持状态/时间/关键词筛选")
    public Result<Map<String, Object>> queryUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        requireAdmin("查看转存OCR识别用户列表");
        try {
            return Result.success(statsReadService.users(keyword,startTime,endTime,status,page,size));
        } catch (Exception e) {
            log.warn("查询OCR用户列表失败", e);
            return Result.error("查询OCR用户列表失败: " + e.getMessage());
        }
    }

    @GetMapping("/products")
    @Operation(summary = "OCR商品列表", description = "转存OCR识别的商品明细，支持按类型/用户/关键词筛选")
    public Result<Map<String, Object>> queryProducts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String productId,
            @RequestParam(required = false) String productName,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String productType,
            @RequestParam(required = false) String ocrType) {
        requireAdmin("查看转存OCR识别商品列表");
        try {
            com.example.ht.ocrstats.ProductSearchFilter search=new com.example.ht.ocrstats.ProductSearchFilter(productId,productName,description,userId,productType,ocrType);
            Map<String,Object> result=statsReadService.products(search,page,size);
            return Result.success(result);
        } catch (Exception e) {
            log.warn("查询OCR商品列表失败", e);
            return Result.error("查询OCR商品列表失败: " + e.getMessage());
        }
    }

    @GetMapping("/trend")
    @Operation(summary = "转存OCR使用趋势", description = "按日/小时聚合转存OCR识别数量趋势")
    public Result<Map<String, Object>> trend(
            @RequestParam(required = false, defaultValue = "day") String granularity,
            @RequestParam(required = false) String startDay,
            @RequestParam(required = false) String endDay) {
        requireAdmin("查看转存OCR使用趋势");
        try {
            return Result.success(statsReadService.trend(startDay,endDay,granularity));
        } catch (Exception e) {
            log.warn("查询转存OCR使用趋势失败", e);
            return Result.error("查询转存OCR使用趋势失败: " + e.getMessage());
        }
    }

    @GetMapping("/results")
    public Result<Map<String,Object>> results(@RequestParam Long taskId) {
        requireAdmin("查看转存OCR识别明细");
        if(taskId==null || taskId<=0)return Result.error("任务ID无效");
        return Result.success(ocrStatsService.productResults(taskId));
    }

    private void requireAdmin(String operation) {
        adminPermissionUtil.checkAdminPermission(operation, PermissionService.PERM_TRANSFER_OCR_STATS);
    }
}