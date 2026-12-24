package com.example.ht.product.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.EsFullSyncRunner;
import com.example.ht.product.service.ProductEsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 商品 ES 同步控制器
 */
@Slf4j
@RestController
@RequestMapping("/product/es-sync")
@RequiredArgsConstructor
@Tag(name = "ProductEsSync", description = "商品ES同步接口")
public class ProductEsSyncController {

    private final ProductEsService productEsService;
    private final ProductMapper productMapper;
    private final EsFullSyncRunner esFullSyncRunner;

    /**
     * 全量同步所有商品到 ES（ID范围查询 + 断点续传）。
     *
     * <p>循环体已抽到 {@link EsFullSyncRunner}，与管理端「全量同步开关」共用同一份实现；
     * 本接口的请求/返回语义保持不变。</p>
     *
     * @param reset 是否重置进度并从头开始同步
     */
    @PostMapping("/sync-all")
    @Operation(summary = "全量同步所有商品到ES")
    public Result<String> syncAllProducts(@RequestParam(defaultValue = "false") Boolean reset) {
        EsFullSyncRunner.FullSyncResult result = esFullSyncRunner.runFullSync(Boolean.TRUE.equals(reset));
        if (result.getCode() != 200) {
            return Result.error(result.getCode(), result.getMessage());
        }
        return Result.success(200, "同步成功", result.getMessage());
    }

    /**
     * 按用户ID同步商品到 ES
     */
    @PostMapping("/sync-by-user/{userId}")
    @Operation(summary = "按用户ID同步商品到ES")
    public Result<String> syncProductsByUserId(@PathVariable Long userId) {
        try {
            List<Product> products = productMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Product>()
                            .eq(Product::getCreateUserId, userId)
            );

            productEsService.syncProducts(products);
            log.info("用户{}的商品同步成功，共{}条", userId, products.size());

            return Result.success(200, "同步成功", "共同步 " + products.size() + " 条商品");
        } catch (Exception e) {
            log.error("同步用户商品到ES失败: userId={}", userId, e);
            return Result.error(500, "同步失败: " + e.getMessage());
        }
    }

    /**
     * 按ID范围同步商品到 ES（支持断点续传）
     */
    @PostMapping("/sync-range")
    @Operation(summary = "按ID范围同步商品到ES")
    public Result<String> syncProductsByIdRange(
            @RequestParam Long startId,
            @RequestParam Long endId) {
        try {
            log.info("开始同步ID范围: {} - {}", startId, endId);

            // 查询指定ID范围的商品，按ID升序
            List<Product> products = productMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Product>()
                            .ge(Product::getId, startId)
                            .le(Product::getId, endId)
                            .orderByAsc(Product::getId)
            );

            if (products.isEmpty()) {
                log.info("ID范围 {} - {} 没有商品数据", startId, endId);
                return Result.success(200, "同步成功", "共同步 0 条商品");
            }

            // 分批同步到ES，每次500条
            int syncBatchSize = 500;
            int totalSynced = 0;

            for (int i = 0; i < products.size(); i += syncBatchSize) {
                int end = Math.min(i + syncBatchSize, products.size());
                List<Product> batch = products.subList(i, end);
                productEsService.syncProducts(batch);
                totalSynced += batch.size();
            }

            log.info("ID范围 {} - {} 同步成功，共{}条", startId, endId, totalSynced);
            return Result.success(200, "同步成功", "共同步 " + totalSynced + " 条商品");

        } catch (Exception e) {
            log.error("同步ID范围商品到ES失败: startId={}, endId={}", endId, e);
            return Result.error(500, "同步失败: " + e.getMessage());
        }
    }
}
