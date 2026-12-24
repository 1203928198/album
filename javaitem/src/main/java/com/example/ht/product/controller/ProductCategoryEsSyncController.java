package com.example.ht.product.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.service.ProductCategoryEsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 商品分类 ES 同步控制器
 */
@Slf4j
@RestController
@RequestMapping("/product/category/es-sync")
@RequiredArgsConstructor
@Tag(name = "ProductCategoryEsSync", description = "商品分类ES同步接口")
public class ProductCategoryEsSyncController {

    private final ProductCategoryEsService categoryEsService;
    private final ProductCategoryMapper categoryMapper;
    /** 修正：原为 {@code private}（非 final），{@code @RequiredArgsConstructor} 不会注入，运行时会 NPE。 */
    private final ElasticsearchConfig elasticsearchConfig;

    /**
     * 全量同步所有分类到 ES。
     *
     * <p>按主键分批拉取 + 批量写入，避免一次性 {@code selectList} 在分类量级达到百万时
     * 造成 JVM 内存压力（OOM）。分批走主键区间，无深分页代价。</p>
     */
    @PostMapping("/sync-all")
    @Operation(summary = "全量同步所有分类到ES")
    public Result<String> syncAllCategories() {
        // 修正：原判断写反——启用时反而返回「分类同步已关闭」
        if (!elasticsearchConfig.isCategoryEnabled()) {
            return Result.error(405, "分类同步已关闭");
        }
        try {
            log.info("开始全量同步商品分类到ES");

            final int batchSize = 1000;
            Long lastId = null;
            int total = 0;
            while (true) {
                // 按主键升序分批，替代原先一次性 selectList（百万级会 OOM）
                List<ProductCategory> batch = categoryMapper.selectAllAfterId(lastId, batchSize);
                if (batch == null || batch.isEmpty()) {
                    break;
                }
                categoryEsService.syncCategories(batch);
                lastId = batch.get(batch.size() - 1).getId();
                total += batch.size();
                if (batch.size() < batchSize) {
                    break;
                }
            }

            if (total == 0) {
                return Result.success(200, "数据库中没有商品分类", "0 条");
            }

            log.info("商品分类同步到ES完成，共同步 {} 条", total);
            return Result.success(200, "同步成功", "共同步 " + total + " 条分类");

        } catch (Exception e) {
            log.error("同步商品分类到ES失败", e);
            return Result.error(500, "同步失败: " + e.getMessage());
        }
    }

    /**
     * 按用户ID同步分类到 ES
     */
    @PostMapping("/sync-by-user/{userId}")
    @Operation(summary = "按用户ID同步分类到ES")
    public Result<String> syncCategoriesByUserId(@PathVariable Long userId) {
        try {
            log.info("开始同步用户{}的商品分类到ES", userId);

            LambdaQueryWrapper<ProductCategory> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ProductCategory::getUserId, userId)
                   .orderByAsc(ProductCategory::getId);
            List<ProductCategory> categories = categoryMapper.selectList(wrapper);

            if (categories.isEmpty()) {
                return Result.success(200, "用户没有商品分类", "0 条");
            }

            categoryEsService.syncCategories(categories);
            log.info("用户{}的商品分类同步成功，共{}条", userId, categories.size());

            return Result.success(200, "同步成功", "共同步 " + categories.size() + " 条分类");
        } catch (Exception e) {
            log.error("同步用户分类到ES失败: userId={}", userId, e);
            return Result.error(500, "同步失败: " + e.getMessage());
        }
    }

    /**
     * 按级别同步分类到 ES
     */
    @PostMapping("/sync-by-level/{level}")
    @Operation(summary = "按级别同步分类到ES")
    public Result<String> syncCategoriesByLevel(@PathVariable Integer level) {
        try {
            log.info("开始同步级别{}的商品分类到ES", level);

            LambdaQueryWrapper<ProductCategory> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ProductCategory::getLevel, level)
                   .orderByAsc(ProductCategory::getId);
            List<ProductCategory> categories = categoryMapper.selectList(wrapper);

            if (categories.isEmpty()) {
                return Result.success(200, "该级别没有商品分类", "0 条");
            }

            categoryEsService.syncCategories(categories);
            log.info("级别{}的商品分类同步成功，共{}条", level, categories.size());

            return Result.success(200, "同步成功", "共同步 " + categories.size() + " 条分类");
        } catch (Exception e) {
            log.error("同步级别分类到ES失败: level={}", level, e);
            return Result.error(500, "同步失败: " + e.getMessage());
        }
    }

    /**
     * 清空 ES 分类索引
     */
    @DeleteMapping("/clear-all")
    @Operation(summary = "清空ES分类索引")
    public Result<String> clearAllCategories() {
        try {
            categoryEsService.deleteAll();
            log.info("ES分类索引已清空");
            return Result.success(200, "清空成功", null);
        } catch (Exception e) {
            log.error("清空ES分类索引失败", e);
            return Result.error(500, "清空失败: " + e.getMessage());
        }
    }
}
