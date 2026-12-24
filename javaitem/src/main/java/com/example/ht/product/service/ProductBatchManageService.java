package com.example.ht.product.service;

import com.example.ht.product.dto.batch.ProductBatchPriceRequest;
import com.example.ht.product.dto.batch.ProductBatchResultVO;
import com.example.ht.product.dto.batch.ProductBatchScheduleRequest;
import com.example.ht.product.dto.batch.ProductBatchTextRequest;
import com.example.ht.product.dto.batch.ProductBatchVisibilityRequest;

/**
 * 商家端商品批量管理服务（50.1-7）
 *
 * <p>批量改价/批量改文案/批量可见性/批量定时上下架的落地实现。
 * 批量下架/上架直接复用 ProductService.batchUnpublishProducts/batchPublishProducts
 * （现有 /product/batch/unpublish、/product/batch/publish 已满足，不再重复实现）。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
public interface ProductBatchManageService {

    ProductBatchResultVO batchGenerateCodes(Long userId,
            com.example.ht.product.dto.batch.ProductBatchCodeRequest request);

    /**
     * 批量价格调整（主档 price/price1~price4 与/或规格 SKU 各档）
     *
     * @param userId 当前商家ID（商品属主）
     * @param request 批量价格请求
     * @return 成功/失败/拦截明细
     */
    ProductBatchResultVO batchAdjustPrice(Long userId, ProductBatchPriceRequest request);

    /**
     * 批量文案调整（替换/前缀/后缀；name/description/productCode/barcode）
     *
     * @param userId 当前商家ID
     * @param request 批量文案请求
     * @return 成功/失败/拦截明细
     */
    ProductBatchResultVO batchUpdateText(Long userId, ProductBatchTextRequest request);

    /**
     * 批量设置商品可见性（0-所有人可见，1-仅自己可见；复用 batchSetViewer 执行体）
     *
     * @param userId 当前商家ID
     * @param request 批量可见性请求
     * @return 成功/失败/拦截明细
     */
    ProductBatchResultVO batchUpdateVisibility(Long userId, ProductBatchVisibilityRequest request);

    /**
     * 批量登记定时上/下架任务（写入待执行记录，由扫描任务到点执行）
     *
     * @param userId 当前商家ID
     * @param request 批量定时请求
     * @return 成功(已登记)/失败/拦截明细
     */
    ProductBatchResultVO batchScheduleProducts(Long userId, ProductBatchScheduleRequest request);
}
