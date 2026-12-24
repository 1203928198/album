package com.example.ht.product.service;

import cn.hutool.json.JSONUtil;
import com.example.ht.product.dto.ProductRequest;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductParseResult;
import com.example.ht.product.entity.ProductSyncTask;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductParseResultMapper;
import com.example.ht.product.mapper.ProductSyncTaskMapper;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 商品同步服务
 * 实现商品URL解析和批量同步功能
 *
 * @author ysg
 * @date 2025-11-30
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSyncService {

    private final ProductSyncTaskMapper syncTaskMapper;
    private final ProductParseResultMapper parseResultMapper;
    private final ProductMapper productMapper;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 解析商品URL
     * 从商品详情页URL提取商品信息
     *
     * @param url 商品URL
     * @param priceStrategy 加价策略
     * @return 解析结果
     */
    public ProductParseResult parseProductUrl(String url, String priceStrategy) {
        log.info("开始解析商品URL url={}, strategy={}", url, priceStrategy);

        try {
            // 1. 识别URL类型
            String sourceType = identifySourceType(url);

            // 2. 模拟解析商品信息（生产环境需要实现真实的爬虫解析）
            ProductParseResult result = mockParseProduct(url, sourceType);

            // 3. 应用加价策略
            if (priceStrategy != null && result.getOriginalPrice() != null) {
                BigDecimal finalPrice = applyPriceStrategy(result.getOriginalPrice(), priceStrategy);
                result.setFinalPrice(finalPrice);
            } else {
                result.setFinalPrice(result.getOriginalPrice());
            }

            // 4. 设置解析状态
            result.setParseStatus(2); // 2-成功

            log.info("商品URL解析成功 url={}, title={}, price={}", url, result.getProductTitle(), result.getFinalPrice());

            return result;

        } catch (Exception e) {
            log.error("商品URL解析失败 url={}", url, e);

            // 返回失败结果
            ProductParseResult result = new ProductParseResult();
            result.setSourceUrl(url);
            result.setParseStatus(3); // 3-失败
            result.setErrorMessage(e.getMessage());
            return result;
        }
    }

    /**
     * 批量同步商品
     * 创建同步任务，异步处理商品同步
     *
     * @param urls 商品URL列表
     * @param userId 用户ID
     * @param priceStrategy 加价策略
     * @param categoryId 分类ID
     * @param defaultStock 默认库存
     * @return 任务编号
     */
    @Transactional(rollbackFor = Exception.class)
    public String batchSyncProducts(List<String> urls, Long userId, String priceStrategy,
                                   Long categoryId, Integer defaultStock) {
        // 1. 创建同步任务
        String taskNo = generateTaskNo();
        ProductSyncTask task = new ProductSyncTask();
        task.setTaskNo(taskNo);
        task.setUserId(userId);
        task.setSourceType("batch"); // 批量任务
        task.setSourceUrl(String.join(",", urls));
        task.setTotalCount(urls.size());
        task.setSuccessCount(0);
        task.setFailedCount(0);
        task.setStatus(0); // 0-待处理
        task.setPriceStrategy(priceStrategy);
        task.setCreateTime(LocalDateTime.now());

        syncTaskMapper.insert(task);

        // 2. 为每个URL创建解析结果记录
        for (String url : urls) {
            ProductParseResult parseResult = new ProductParseResult();
            parseResult.setTaskId(task.getId());
            parseResult.setSourceUrl(url);
            parseResult.setParseStatus(0); // 0-待解析
            parseResult.setSyncStatus(0); // 0-待同步
            parseResult.setStock(defaultStock);
            parseResult.setCreateTime(LocalDateTime.now());

            parseResultMapper.insert(parseResult);
        }

        // 3. 异步处理同步任务
        processSyncTaskAsync(task.getId(), priceStrategy, categoryId, defaultStock);

        log.info("创建批量同步任务成功 taskNo={}, userId={}, count={}", taskNo, userId, urls.size());

        return taskNo;
    }

    /**
     * 异步处理同步任务
     *
     * @param taskId 任务ID
     * @param priceStrategy 加价策略
     * @param categoryId 分类ID
     * @param defaultStock 默认库存
     */
    @Async("taskExecutor")
    public void processSyncTaskAsync(Long taskId, String priceStrategy, Long categoryId, Integer defaultStock) {
        log.info("开始异步处理同步任务 taskId={}", taskId);

        try {
            // 更新任务状态为处理中
            ProductSyncTask task = syncTaskMapper.selectById(taskId);
            task.setStatus(1); // 1-处理中
            syncTaskMapper.updateById(task);

            // 查询所有待处理的解析结果
            List<ProductParseResult> parseResults = parseResultMapper.selectByTaskId(taskId);

            int successCount = 0;
            int failedCount = 0;

            // 逐个处理
            for (ProductParseResult parseResult : parseResults) {
                try {
                    // 1. 解析商品
                    ProductParseResult parsed = parseProductUrl(parseResult.getSourceUrl(), priceStrategy);

                    // 2. 更新解析结果
                    parseResult.setProductTitle(parsed.getProductTitle());
                    parseResult.setProductDesc(parsed.getProductDesc());
                    parseResult.setOriginalPrice(parsed.getOriginalPrice());
                    parseResult.setFinalPrice(parsed.getFinalPrice());
                    parseResult.setMainImage(parsed.getMainImage());
                    parseResult.setDetailImages(parsed.getDetailImages());
                    parseResult.setSpecs(parsed.getSpecs());
                    parseResult.setParseStatus(2); // 2-成功
                    parseResult.setSyncStatus(1); // 1-同步中

                    parseResultMapper.updateById(parseResult);

                    // 3. 同步到商品表
                    Long productId = syncToProduct(parseResult, task.getUserId(), categoryId, defaultStock);

                    // 4. 更新同步状态
                    parseResult.setProductId(productId);
                    parseResult.setSyncStatus(2); // 2-成功
                    parseResultMapper.updateById(parseResult);

                    successCount++;

                } catch (Exception e) {
                    log.error("商品同步失败 url={}", parseResult.getSourceUrl(), e);

                    parseResult.setParseStatus(3); // 3-失败
                    parseResult.setSyncStatus(3); // 3-失败
                    parseResult.setErrorMessage(e.getMessage());
                    parseResultMapper.updateById(parseResult);

                    failedCount++;
                }
            }

            // 更新任务统计
            int finalStatus = (failedCount == 0) ? 2 : (successCount > 0 ? 3 : 4);
            syncTaskMapper.updateTaskStats(taskId, successCount, failedCount, finalStatus);

            log.info("同步任务处理完成 taskId={}, success={}, failed={}", taskId, successCount, failedCount);

        } catch (Exception e) {
            log.error("同步任务处理失败 taskId={}", taskId, e);

            // 更新任务为失败状态
            ProductSyncTask task = syncTaskMapper.selectById(taskId);
            task.setStatus(4); // 4-失败
            task.setErrorMessage(e.getMessage());
            syncTaskMapper.updateById(task);
        }
    }

    /**
     * 同步到商品表
     *
     * @param parseResult 解析结果
     * @param categoryId 分类ID
     * @param defaultStock 默认库存
     * @return 商品ID
     */
    private Long syncToProduct(ProductParseResult parseResult, Long userId, Long categoryId, Integer defaultStock) {
        // 创建商品对象
        Product product = new Product();
        product.setName(parseResult.getProductTitle());
        product.setDescription(parseResult.getProductDesc());
        product.setPriceNum(parseResult.getFinalPrice());
        product.setCategoryId(categoryId);
        product.setStock(defaultStock != null ? defaultStock : parseResult.getStock());
        product.setMainImage(parseResult.getMainImage());
        product.setImages(parseResult.getDetailImages());
        product.setStatus(1); // 1-上架
        product.setCreateUserId(userId);
        product.setSourceType(0);
        product.setSourceProductId(null);
        product.setCreateTime(LocalDateTime.now());

        productMapper.insert(product);
        eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                userId, product.getId(), 1L, 1L, true));

        log.info("商品同步成功 productId={}, title={}", product.getId(), product.getName());

        return product.getId();
    }

    /**
     * 查询同步任务状态
     *
     * @param taskNo 任务编号
     * @return 任务详情
     */
    public Map<String, Object> getSyncTaskStatus(String taskNo) {
        // 查询任务
        ProductSyncTask task = syncTaskMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ProductSyncTask>()
                .eq("task_no", taskNo)
        );

        if (task == null) {
            return null;
        }

        // 查询解析结果
        List<ProductParseResult> results = parseResultMapper.selectByTaskId(task.getId());

        // 组装返回数据
        Map<String, Object> data = new HashMap<>();
        data.put("taskNo", task.getTaskNo());
        data.put("status", task.getStatus());
        data.put("totalCount", task.getTotalCount());
        data.put("successCount", task.getSuccessCount());
        data.put("failedCount", task.getFailedCount());
        data.put("results", results);

        return data;
    }

    /**
     * 识别URL类型
     *
     * @param url 商品URL
     * @return 来源类型
     */
    private String identifySourceType(String url) {
        if (url.contains("taobao.com") || url.contains("tmall.com")) {
            return "taobao";
        } else if (url.contains("pinduoduo.com") || url.contains("yangkeduo.com")) {
            return "pinduoduo";
        } else if (url.contains("1688.com") || url.contains("alibaba.com")) {
            return "1688";
        } else {
            return "generic";
        }
    }

    /**
     * 模拟解析商品（生产环境需要实现真实的爬虫）
     *
     * @param url 商品URL
     * @param sourceType 来源类型
     * @return 解析结果
     */
    private ProductParseResult mockParseProduct(String url, String sourceType) {
        ProductParseResult result = new ProductParseResult();
        result.setSourceUrl(url);

        // 模拟数据
        result.setProductTitle("【" + sourceType + "】新款商品 高品质保证");
        result.setProductDesc("这是一款优质商品，性价比超高，欢迎选购！");
        result.setOriginalPrice(new BigDecimal("99.00"));
        result.setMainImage("https://example.com/images/product-main.jpg");
        result.setDetailImages(JSONUtil.toJsonStr(Arrays.asList(
            "https://example.com/images/detail-1.jpg",
            "https://example.com/images/detail-2.jpg",
            "https://example.com/images/detail-3.jpg"
        )));

        // 模拟规格数据
        Map<String, List<String>> specs = new HashMap<>();
        specs.put("颜色", Arrays.asList("黑色", "白色", "红色"));
        specs.put("尺码", Arrays.asList("S", "M", "L", "XL"));
        result.setSpecs(JSONUtil.toJsonStr(specs));

        result.setStock(999);

        return result;
    }

    /**
     * 应用加价策略
     *
     * @param originalPrice 原价
     * @param strategy 策略
     * @return 最终价格
     */
    private BigDecimal applyPriceStrategy(BigDecimal originalPrice, String strategy) {
        if (strategy == null || strategy.isEmpty()) {
            return originalPrice;
        }

        if (strategy.startsWith("fixed_")) {
            // 固定加价: fixed_10 表示加10元
            String amountStr = strategy.substring(6);
            BigDecimal amount = new BigDecimal(amountStr);
            return originalPrice.add(amount).setScale(2, RoundingMode.HALF_UP);

        } else if (strategy.startsWith("percent_")) {
            // 百分比加价: percent_20 表示加价20%
            String percentStr = strategy.substring(8);
            BigDecimal percent = new BigDecimal(percentStr).divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
            BigDecimal increase = originalPrice.multiply(percent);
            return originalPrice.add(increase).setScale(2, RoundingMode.HALF_UP);

        } else {
            // 默认不加价
            return originalPrice;
        }
    }

    /**
     * 分页查询同步任务历史列表
     *
     * @param userId 用户ID
     * @param status 任务状态（pending/processing/success/failed）
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @param page 页码
     * @param pageSize 每页数量
     * @return 任务列表
     */
    public Map<String, Object> getTaskHistory(Long userId, String status, LocalDateTime startDate,
                                              LocalDateTime endDate, Integer page, Integer pageSize) {
        log.info("查询同步任务历史 userId={}, status={}, page={}, pageSize={}", userId, status, page, pageSize);

        // 使用MyBatis-Plus分页查询
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<ProductSyncTask> pageParam =
            new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, pageSize);

        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProductSyncTask> wrapper =
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();

        wrapper.eq(ProductSyncTask::getUserId, userId)
               .eq(status != null && !"all".equals(status), ProductSyncTask::getStatus, status)
               .ge(startDate != null, ProductSyncTask::getCreateTime, startDate)
               .le(endDate != null, ProductSyncTask::getCreateTime, endDate)
               .orderByDesc(ProductSyncTask::getCreateTime);

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<ProductSyncTask> result =
            syncTaskMapper.selectPage(pageParam, wrapper);

        Map<String, Object> response = new HashMap<>();
        response.put("items", result.getRecords());
        response.put("total", result.getTotal());
        response.put("hasNext", result.getCurrent() < result.getPages());

        log.info("查询同步任务历史完成 total={}, current={}, pages={}",
                result.getTotal(), result.getCurrent(), result.getPages());

        return response;
    }

    /**
     * 生成任务编号
     *
     * @return 任务编号
     */
    private String generateTaskNo() {
        return "SYNC" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }
}
