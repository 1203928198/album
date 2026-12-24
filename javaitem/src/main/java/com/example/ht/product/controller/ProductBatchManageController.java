package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.batch.ProductBatchPriceRequest;
import com.example.ht.product.dto.batch.ProductBatchResultVO;
import com.example.ht.product.dto.batch.ProductBatchScheduleRequest;
import com.example.ht.product.dto.batch.ProductBatchTextRequest;
import com.example.ht.product.dto.batch.ProductBatchVisibilityRequest;
import com.example.ht.product.service.ProductBatchManageService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 商家端商品批量管理控制器（50.1-7，路径风格与 /product/batch/* 一致）
 *
 * <ul>
 *   <li>POST /product/batch/price       批量价格调整（主档五价/规格SKU，金额或比例加价/减价/直接设定）</li>
 *   <li>POST /product/batch/text        批量文案调整（替换/前缀/后缀；name/description/productCode/barcode）</li>
 *   <li>POST /product/batch/visibility  批量商品可见性（0-所有人可见/1-仅自己可见，复用 batchSetViewer 执行体）</li>
 *   <li>POST /product/batch/schedule    批量登记定时上/下架（扫描任务到点执行）</li>
 * </ul>
 *
 * <p>批量下架/上架复用既有 POST /product/batch/unpublish、/product/batch/publish（已满足 C，
 * 本控制器不重复实现）。鉴权：商家ID = 登录用户ID（= sys_product.create_user_id 属主校验）。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Slf4j
@RestController
@RequestMapping("/product/batch")
@RequiredArgsConstructor
@Tag(name = "ProductBatch", description = "商家端商品批量管理（价格/文案/可见性/定时）")
public class ProductBatchManageController {

    private final ProductBatchManageService productBatchManageService;

    @PostMapping("/code")
    @Operation(summary = "批量生成商品货号")
    public Result<ProductBatchResultVO> generateCodes(
            @Valid @RequestBody com.example.ht.product.dto.batch.ProductBatchCodeRequest request) {
        return wrap("批量生成货号", productBatchManageService.batchGenerateCodes(currentUserId(), request));
    }

    @PostMapping("/price")
    @Operation(summary = "批量价格调整",
            description = "支持主档五价(price/price1~price4)与规格SKU各档，按金额/比例加价减价或直接设定；" +
                    "direction=setOriginal 因无原价字段被拦截；每商品返回成功/失败原因")
    public Result<ProductBatchResultVO> batchPrice(@Valid @RequestBody ProductBatchPriceRequest request) {
        Long userId = currentUserId();
        log.info("[批量改价] userId={}, productIds={}, scope={}, priceField={}, mode={}, direction={}, value={}",
                userId, request.getProductIds(), request.getScope(), request.getPriceField(),
                request.getMode(), request.getDirection(), request.getValue());
        ProductBatchResultVO result = productBatchManageService.batchAdjustPrice(userId, request);
        return wrap("批量改价", result);
    }

    @PostMapping("/text")
    @Operation(summary = "批量文案调整",
            description = "支持 name/description/productCode/barcode 的整字段替换、原文替换、前缀/后缀追加；" +
                    "不存在的字段(如 friendCopy)返回字段缺口拦截原因")
    public Result<ProductBatchResultVO> batchText(@Valid @RequestBody ProductBatchTextRequest request) {
        Long userId = currentUserId();
        log.info("[批量改文案] userId={}, productIds={}, field={}, action={}", userId,
                request.getProductIds(), request.getField(), request.getAction());
        ProductBatchResultVO result = productBatchManageService.batchUpdateText(userId, request);
        return wrap("批量改文案", result);
    }

    @PostMapping("/visibility")
    @Operation(summary = "批量设置商品可见性",
            description = "visible: 0-所有人可见，1-仅自己可见（商品级 viewer 字段，复用既有 set-viewer 能力）")
    public Result<ProductBatchResultVO> batchVisibility(@Valid @RequestBody ProductBatchVisibilityRequest request) {
        Long userId = currentUserId();
        log.info("[批量可见性] userId={}, productIds={}, visible={}", userId, request.getProductIds(), request.getVisible());
        ProductBatchResultVO result = productBatchManageService.batchUpdateVisibility(userId, request);
        return wrap("批量设置可见性", result);
    }

    @PostMapping("/schedule")
    @Operation(summary = "批量登记定时上/下架",
            description = "为商品写入待执行定时任务（executeTime yyyy-MM-dd HH:mm:ss），到点由后台任务自动执行")
    public Result<ProductBatchResultVO> batchSchedule(@Validated @RequestBody ProductBatchScheduleRequest request) {
        Long userId = currentUserId();
        log.info("[批量定时] userId={}, productIds={}, action={}, executeTime={}", userId,
                request.getProductIds(), request.getAction(), request.getExecuteTime());
        ProductBatchResultVO result = productBatchManageService.batchScheduleProducts(userId, request);
        return wrap("批量登记定时任务", result);
    }

    /**
     * 统一返回：参数级拦截抛 BusinessException（Result.error）；执行完成后一律 code=200 返回明细
     * （successIds/failedIds/failReasons），由 message 说明整体结果，前端据此展示拦截提示。
     */
    private Result<ProductBatchResultVO> wrap(String actionName, ProductBatchResultVO result) {
        if (result.getFailedCount() == null || result.getFailedCount() == 0) {
            return Result.success(200, actionName + "成功，共" + result.getSuccessCount() + "个商品", result);
        }
        if (result.getSuccessCount() == null || result.getSuccessCount() == 0) {
            return Result.success(200, actionName + "失败，" + result.getFailedCount()
                    + "个商品被拦截，原因见 failReasons", result);
        }
        return Result.success(200, actionName + "部分成功：成功" + result.getSuccessCount()
                + "个，失败" + result.getFailedCount() + "个（详见 failReasons）", result);
    }

    private Long currentUserId() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            throw new BusinessException(401, "未登录");
        }
        return userId;
    }
}
