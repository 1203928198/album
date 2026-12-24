package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.dto.*;
import com.example.ht.product.entity.Product;
import com.example.ht.user.entity.User;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.shopstat.event.ShopStatUserRebuildEvent;
import com.example.ht.product.service.ProductDocIndexService;
import com.example.ht.service.AdminProductService;
import com.example.ht.service.IdempotentService;
import com.example.ht.user.service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 管理后台商品管理Service实现类
 *
 * @author ht
 * @since 2024-01-01
 */
@Service
@Slf4j
public class AdminProductServiceImpl extends ServiceImpl<ProductMapper, Product> implements AdminProductService {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Autowired
    private UserService userService;

    @Autowired
    private IdempotentService idempotentService;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private ProductDocIndexService productDocIndexService;

    @Override
    public PageResult<AdminProductDTO> getProductList(AdminProductQueryDTO queryDTO) {
        log.info("管理后台查询商品列表: {}", queryDTO);

        // 构建查询条件
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();

        // 关键词搜索
        if (StringUtils.hasText(queryDTO.getKeyword())) {
            wrapper.and(w -> w.like(Product::getName, queryDTO.getKeyword())
                    .or().like(Product::getDescription, queryDTO.getKeyword())
                    .or().like(Product::getBarcode, queryDTO.getKeyword())
                    .or().like(Product::getProductCode, queryDTO.getKeyword()));
        }

        // 状态筛选
        if (queryDTO.getStatus() != null) {
            wrapper.eq(Product::getStatus, queryDTO.getStatus());
        }

        // 创建者筛选
        if (queryDTO.getCreateUserId() != null) {
            wrapper.eq(Product::getCreateUserId, queryDTO.getCreateUserId());
        }

        // 分类筛选
        if (StringUtils.hasText(queryDTO.getCategory())) {
            wrapper.like(Product::getCategoryList, queryDTO.getCategory());
        }

        // 价格范围
        if (StringUtils.hasText(queryDTO.getMinPrice())) {
            wrapper.ge(Product::getPrice, new BigDecimal(queryDTO.getMinPrice()));
        }
        if (StringUtils.hasText(queryDTO.getMaxPrice())) {
            wrapper.le(Product::getPrice, new BigDecimal(queryDTO.getMaxPrice()));
        }

        // 库存状态
        if (queryDTO.getInventoryStatus() != null) {
            if (queryDTO.getInventoryStatus() == 0) {
                // 缺货
                wrapper.le(Product::getInventory, 0);
            } else {
                // 有库存
                wrapper.gt(Product::getInventory, 0);
            }
        }

        // 时间范围
        if (StringUtils.hasText(queryDTO.getStartTime())) {
            wrapper.ge(Product::getCreateTime, LocalDateTime.parse(queryDTO.getStartTime() + " 00:00:00", FORMATTER));
        }
        if (StringUtils.hasText(queryDTO.getEndTime())) {
            wrapper.le(Product::getCreateTime, LocalDateTime.parse(queryDTO.getEndTime() + " 23:59:59", FORMATTER));
        }

        // 排序
        if ("create_time".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(Product::getCreateTime);
            } else {
                wrapper.orderByDesc(Product::getCreateTime);
            }
        } else if ("update_time".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(Product::getUpdateTime);
            } else {
                wrapper.orderByDesc(Product::getUpdateTime);
            }
        } else if ("price".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(Product::getPrice);
            } else {
                wrapper.orderByDesc(Product::getPrice);
            }
        } else {
            wrapper.orderByDesc(Product::getCreateTime);
        }

        // 分页查询
        Page<Product> page = new Page<>(queryDTO.getPage(), queryDTO.getSize());
        IPage<Product> result = this.page(page, wrapper);

        // 转换为DTO
        List<AdminProductDTO> dtoList = new ArrayList<>();
        for (Product product : result.getRecords()) {
            AdminProductDTO dto = convertToDTO(product);
            dtoList.add(dto);
        }

        return new PageResult<>(dtoList, result.getTotal(), queryDTO.getPage(), queryDTO.getSize());
    }

    @Override
    public AdminProductDTO getProductDetail(Long productId) {
        log.info("管理后台查询商品详情: productId={}", productId);

        Product product = this.getById(productId);
        if (product == null) {
            throw new BusinessException(404, "商品不存在");
        }

        return convertToDTO(product);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateProduct(AdminProductUpdateDTO updateDTO) {
        log.info("管理后台更新商品: {}", updateDTO);
        Product product = this.getById(updateDTO.getProductId());
        if (product == null) {
            throw new BusinessException(404, "商品不存在");
        }
        product.setName(updateDTO.getName());
        product.setDescription(updateDTO.getDescription());
        product.setImageList(updateDTO.getImageData());
        product.setDetailList(updateDTO.getDetailData());
        product.setInventory(updateDTO.getInventory());
        product.setPrice(updateDTO.getPrice().toString());
        product.setCategoryList(updateDTO.getCategory());

        product.setStatus(updateDTO.getStatus());
        product.setUpdateTime(LocalDateTime.now());

        boolean success = this.updateById(product);
        if (success) {
            eventPublisher.publishEvent(new ShopStatUserRebuildEvent(product.getCreateUserId()));
            productDocIndexService.rebuildByProduct(product);
            log.info("商品更新成功: productId={}, status={}, reason={}",
                    updateDTO.getProductId(), updateDTO.getStatus(), updateDTO.getReason());
        }

        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateProductStatus(AdminProductUpdateDTO updateDTO) {
        log.info("管理后台更新商品状态: {}", updateDTO);

        Product product = this.getById(updateDTO.getProductId());
        if (product == null) {
            throw new BusinessException(404, "商品不存在");
        }

        product.setStatus(updateDTO.getStatus());
        product.setUpdateTime(LocalDateTime.now());

        boolean success = this.updateById(product);
        if (success) {
            eventPublisher.publishEvent(new ShopStatUserRebuildEvent(product.getCreateUserId()));
            productDocIndexService.updateStatusByProductId(product.getId(), product.getStatus());
            log.info("商品状态更新成功: productId={}, status={}, reason={}",
                    updateDTO.getProductId(), updateDTO.getStatus(), updateDTO.getReason());
        }

        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateProductcategory(AdminProductUpdateDTO updateDTO) {
        log.info("管理后台更新商品分类: {}", updateDTO);

        Product product = this.getById(updateDTO.getProductId());
        if (product == null) {
            throw new BusinessException(404, "商品不存在");
        }

        product.setCategoryList(updateDTO.getCategory());
        product.setUpdateTime(LocalDateTime.now());

        boolean success = this.updateById(product);
        if (success) {
            eventPublisher.publishEvent(new ShopStatUserRebuildEvent(product.getCreateUserId()));
            log.info("商品分类更新成功: productId={}, status={}, reason={}",
                    updateDTO.getProductId(), updateDTO.getStatus(), updateDTO.getReason());
        }

        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteProduct(Long productId, String reason) {
        log.info("管理后台删除商品: productId={}, reason={}", productId, reason);

        Product product = this.getById(productId);
        if (product == null) {
            throw new BusinessException(404, "商品不存在");
        }

        boolean success = this.removeById(productId);
        if (success) {
            eventPublisher.publishEvent(new ShopStatUserRebuildEvent(product.getCreateUserId()));
            productDocIndexService.updateStatusByProductId(productId, 2);
            log.info("商品删除成功: productId={}, reason={}", productId, reason);
        }

        return success;
    }

    @Override
    public Map<String, Object> getProductStatistics() {
        log.info("管理后台查询商品统计信息");

        Map<String, Object> result = new HashMap<>();

        // 总商品数
        long totalProducts = this.count();

        // 已发布商品数
        long publishedProducts = this.count(new LambdaQueryWrapper<Product>().eq(Product::getStatus, 1));

        // 草稿商品数
        long draftProducts = this.count(new LambdaQueryWrapper<Product>().eq(Product::getStatus, 0));

        // 已下架商品数
        long offlineProducts = this.count(new LambdaQueryWrapper<Product>().eq(Product::getStatus, 2));

        // 缺货商品数
        long outOfStockProducts = this.count(new LambdaQueryWrapper<Product>().le(Product::getInventory, 0));

        // 今日新增商品
        LocalDateTime today = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
        long todayNewProducts = this.count(new LambdaQueryWrapper<Product>().ge(Product::getCreateTime, today));

        // 本月新增商品
        LocalDateTime monthStart = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        long monthNewProducts = this.count(new LambdaQueryWrapper<Product>().ge(Product::getCreateTime, monthStart));

        result.put("totalProducts", totalProducts);
        result.put("publishedProducts", publishedProducts);
        result.put("draftProducts", draftProducts);
        result.put("offlineProducts", offlineProducts);
        result.put("outOfStockProducts", outOfStockProducts);
        result.put("todayNewProducts", todayNewProducts);
        result.put("monthNewProducts", monthNewProducts);
        result.put("publishRate", totalProducts > 0 ? String.format("%.1f%%", (double) publishedProducts / totalProducts * 100) : "0%");

        return result;
    }

    @Override
    public Map<String, Object> getCategoryStatistics() {
        log.info("管理后台查询商品分类统计");

        Map<String, Object> result = new HashMap<>();

        try {
            // 获取所有商品的分类信息
            List<Product> allProducts = this.list(new LambdaQueryWrapper<Product>()
                    .isNotNull(Product::getCategoryList)
                    .ne(Product::getCategoryList, "")
                    .ne(Product::getCategoryList, "[]"));

            // 统计各种维度数据
            Map<String, Integer> statusCategoryStats = new HashMap<>();
            Map<String, Integer> categoryCounts = new HashMap<>();
            Map<String, BigDecimal> categoryValues = new HashMap<>();
            List<Map<String, Object>> categoryDetails = new ArrayList<>();

            // 解析分类数据
            for (Product product : allProducts) {
                String categoryListJson = product.getCategoryList();
                if (StringUtils.hasText(categoryListJson) && !"[]".equals(categoryListJson)) {
                    try {
                        // 解析JSON格式的分类列表
                        JsonNode categoryArray = OBJECT_MAPPER.readTree(categoryListJson);

                        if (categoryArray.isArray()) {
                            for (JsonNode categoryNode : categoryArray) {

                                String categoryName = categoryNode.has("name") ?
                                        categoryNode.get("name").asText() : categoryNode.asText();

                                if (StringUtils.hasText(categoryName)) {
                                    // 统计分类商品数量
                                    categoryCounts.merge(categoryName, 1, Integer::sum);

                                    // 统计分类商品总价值
                                    BigDecimal price = product.getPriceNum() != null ? product.getPriceNum() : BigDecimal.ZERO;
                                    categoryValues.merge(categoryName, price, BigDecimal::add);

                                    // 按状态统计分类
                                    String statusKey = categoryName + "_" + getStatusText(product.getStatus());
                                    statusCategoryStats.merge(statusKey, 1, Integer::sum);
                                }
                            }
                        }
                    } catch (Exception e) {
                        log.warn("解析商品分类信息失败: productId={}, categoryList={}",
                                product.getId(), categoryListJson, e);
                    }
                }
            }

            // 构建分类详细统计
            for (Map.Entry<String, Integer> entry : categoryCounts.entrySet()) {
                String categoryName = entry.getKey();
                Integer count = entry.getValue();
                BigDecimal totalValue = categoryValues.getOrDefault(categoryName, BigDecimal.ZERO);

                Map<String, Object> categoryDetail = new HashMap<>();
                categoryDetail.put("categoryName", categoryName);
                categoryDetail.put("productCount", count);
                categoryDetail.put("totalValue", totalValue);
                categoryDetail.put("averagePrice", count > 0 ?
                        totalValue.divide(new BigDecimal(count), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO); // 修复这里

                // 按状态的分布
                Map<String, Integer> statusDistribution = new HashMap<>();
                statusDistribution.put("草稿", statusCategoryStats.getOrDefault(categoryName + "_草稿", 0));
                statusDistribution.put("已发布", statusCategoryStats.getOrDefault(categoryName + "_已发布", 0));
                statusDistribution.put("已下架", statusCategoryStats.getOrDefault(categoryName + "_已下架", 0));
                categoryDetail.put("statusDistribution", statusDistribution);

                categoryDetails.add(categoryDetail);
            }

            // 按商品数量排序
            categoryDetails.sort((a, b) -> {
                Integer countA = (Integer) a.get("productCount");
                Integer countB = (Integer) b.get("productCount");
                return countB.compareTo(countA);
            });

            // 统计概览
            result.put("totalCategories", categoryCounts.size());
            result.put("totalProducts", allProducts.size());
            result.put("categoryDetails", categoryDetails);
            result.put("topCategories", categoryDetails.stream()
                    .limit(10)
                    .collect(java.util.stream.Collectors.toList()));

            // 分类覆盖率
            long totalProductCount = this.count();
            long categorizedProductCount = allProducts.size();
            String coverageRate = totalProductCount > 0 ?
                    String.format("%.1f%%", (double) categorizedProductCount / totalProductCount * 100) : "0%";
            result.put("categoryCoverageRate", coverageRate);

            log.info("分类统计完成: 总分类数={}, 总商品数={}, 覆盖率={}",
                    categoryCounts.size(), categorizedProductCount, coverageRate);

        } catch (Exception e) {
            log.error("查询商品分类统计失败", e);
            result.put("error", "统计数据获取失败: " + e.getMessage());
            result.put("totalCategories", 0);
            result.put("totalProducts", 0);
            result.put("categoryDetails", new ArrayList<>());
            result.put("categoryCoverageRate", "0%");
        }

        return result;
    }

    /**
     * 获取状态文本
     */
    private String getStatusText(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 0: return "草稿";
            case 1: return "已发布";
            case 2: return "已下架";
            default: return "未知";
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BatchOperationResultDTO batchPublishProducts(BatchProductOperationDTO operationDTO) {
        return executeBatchOperation(operationDTO, 1, "批量上架");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BatchOperationResultDTO batchUnpublishProducts(BatchProductOperationDTO operationDTO) {
        return executeBatchOperation(operationDTO, 2, "批量下架");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BatchOperationResultDTO batchDeleteProducts(BatchProductOperationDTO operationDTO) {
        return executeBatchOperation(operationDTO, -1, "批量删除"); // -1表示删除操作
    }

    /**
     * 执行批量操作
     */
    private BatchOperationResultDTO executeBatchOperation(BatchProductOperationDTO operationDTO, int targetStatus, String operationName) {
        long startTime = System.currentTimeMillis();
        String batchNumber = "BATCH_" + System.currentTimeMillis();

        log.info("开始{}操作: productIds={}, operator={}, batchNumber={}",
                operationName, operationDTO.getProductIds(), operationDTO.getOperatorId(), batchNumber);

        // 幂等性检查
        if (operationDTO.getIdempotentKey() != null) {
            BatchOperationResultDTO cachedResult = idempotentService.get(operationDTO.getIdempotentKey(), BatchOperationResultDTO.class);
            if (cachedResult != null) {
                log.info("幂等性命中，返回缓存结果: key={}", operationDTO.getIdempotentKey());
                return cachedResult;
            }
        }

        BatchOperationResultDTO result = new BatchOperationResultDTO();
        result.setBatchNumber(batchNumber);
        result.setTotalCount(operationDTO.getProductIds().size());
        result.setSuccessCount(0);
        result.setFailureCount(0);
        result.setSkippedCount(0);
        result.setSuccessProductIds(new ArrayList<>());
        result.setFailureDetails(new ArrayList<>());

        try {
            // 批量查询商品
            List<Product> products = this.listByIds(operationDTO.getProductIds());
            Map<Long, Product> productMap = products.stream()
                    .collect(java.util.stream.Collectors.toMap(Product::getId, p -> p));

            // 逐个处理
            Set<Long> affectedUserIds = new HashSet<>();
            for (Long productId : operationDTO.getProductIds()) {
                try {
                    Product product = productMap.get(productId);
                    if (product == null) {
                        addFailureDetail(result, productId, "未知", "商品不存在", "PRODUCT_NOT_FOUND");
                        continue;
                    }

                    // 状态校验
                    if (!operationDTO.getForceOperation() && !canPerformOperation(product, targetStatus)) {
                        String reason = getSkipReason(product.getStatus(), targetStatus);
                        addFailureDetail(result, productId, product.getName(), reason, "INVALID_STATUS");
                        result.setSkippedCount(result.getSkippedCount() + 1);
                        continue;
                    }

                    // 执行操作
                    if (targetStatus == -1) {
                        // 删除操作
                        this.removeById(productId);
                        productDocIndexService.updateStatusByProductId(productId, 2);
                    } else {
                        // 更新状态
                        product.setStatus(targetStatus);
                        product.setUpdateTime(LocalDateTime.now());
                        this.updateById(product);
                        productDocIndexService.updateStatusByProductId(productId, targetStatus);
                    }

                    result.getSuccessProductIds().add(productId);
                    result.setSuccessCount(result.getSuccessCount() + 1);
                    if (product.getCreateUserId() != null) {
                        affectedUserIds.add(product.getCreateUserId());
                    }

                } catch (Exception e) {
                    log.error("{}失败: productId={}", operationName, productId, e);
                    Product product = productMap.get(productId);
                    String productName = product != null ? product.getName() : "未知";
                    addFailureDetail(result, productId, productName, e.getMessage(), "OPERATION_FAILED");
                }
            }
            for (Long affectedUserId : affectedUserIds) {
                eventPublisher.publishEvent(new ShopStatUserRebuildEvent(affectedUserId));
            }

            result.setFailureCount(result.getFailureDetails().size() - result.getSkippedCount());
            result.setAllSuccess(result.getFailureCount() == 0 && result.getSkippedCount() == 0);
            result.setProcessingTime(System.currentTimeMillis() - startTime);

            log.info("{}操作完成: 总数={}, 成功={}, 失败={}, 跳过={}, 耗时={}ms",
                    operationName, result.getTotalCount(), result.getSuccessCount(),
                    result.getFailureCount(), result.getSkippedCount(), result.getProcessingTime());

            // 保存幂等性结果
            if (operationDTO.getIdempotentKey() != null) {
                idempotentService.save(operationDTO.getIdempotentKey(), result, 3600); // 1小时过期
            }

            return result;

        } catch (Exception e) {
            log.error("{}操作异常", operationName, e);
            throw new BusinessException(ErrorCode.PRODUCT_BATCH_OPERATION_FAILED.code(),
                    operationName + "操作失败: " + e.getMessage());
        }
    }

    /**
     * 检查是否可以执行操作
     */
    private boolean canPerformOperation(Product product, int targetStatus) {
        int currentStatus = product.getStatus();

        switch (targetStatus) {
            case 1: // 上架
                return currentStatus == 0 || currentStatus == 2; // 草稿或已下架
            case 2: // 下架
                return currentStatus == 1; // 已发布
            case -1: // 删除
                return true; // 都可以删除
            default:
                return false;
        }
    }

    /**
     * 获取跳过原因
     */
    private String getSkipReason(int currentStatus, int targetStatus) {
        String currentStatusText = getStatusText(currentStatus);
        String targetStatusText = targetStatus == 1 ? "上架" : (targetStatus == 2 ? "下架" : "删除");

        if (targetStatus == 1 && currentStatus == 1) {
            return "商品已是发布状态，无需重复上架";
        }
        if (targetStatus == 2 && currentStatus == 2) {
            return "商品已是下架状态，无需重复下架";
        }
        if (targetStatus == 2 && currentStatus != 1) {
            return "只有已发布的商品才能下架，当前状态：" + currentStatusText;
        }

        return "当前状态不允许" + targetStatusText + "操作，当前状态：" + currentStatusText;
    }

    /**
     * 添加失败详情
     */
    private void addFailureDetail(BatchOperationResultDTO result, Long productId, String productName,
                                  String failureReason, String errorCode) {
        BatchOperationResultDTO.FailureDetail detail = new BatchOperationResultDTO.FailureDetail(
                productId, productName, failureReason, errorCode);
        result.getFailureDetails().add(detail);
    }

    /**
     * 转换Product实体为AdminProductDTO
     */
    private AdminProductDTO convertToDTO(Product product) {
        AdminProductDTO dto = new AdminProductDTO();
        BeanUtils.copyProperties(product, dto);

        // 状态文本
        switch (product.getStatus()) {
            case 0:
                dto.setStatusText("草稿");
                break;
            case 1:
                dto.setStatusText("已发布");
                break;
            case 2:
                dto.setStatusText("已下架");
                break;
            default:
                dto.setStatusText("未知");
                break;
        }

        // 查询创建者昵称
        if (product.getCreateUserId() != null) {
            User createUser = userService.getById(product.getCreateUserId());
            if (createUser != null) {
                dto.setCreateUserNickname(createUser.getNickname());
            }
        }

        // 格式化时间
        if (product.getCreateTime() != null) {
            dto.setCreateTime(product.getCreateTime().format(FORMATTER));
        }
        if (product.getUpdateTime() != null) {
            dto.setUpdateTime(product.getUpdateTime().format(FORMATTER));
        }

        return dto;
    }

    @Override
    public BatchOperationResultDTO batchUpdateProductPrice(ExtendedBatchProductOperationDTO operationDTO) {
        String key = operationDTO.getIdempotentKey();
        if (key == null || key.isEmpty()) {
            key = idempotentService.generateKey("batch_price", operationDTO.getProductIds(), operationDTO.getOperatorId());
            operationDTO.setIdempotentKey(key);
        }
        BatchOperationResultDTO result = new BatchOperationResultDTO();
        int total = operationDTO.getProductIds() == null ? 0 : operationDTO.getProductIds().size();
        result.setTotalCount(total);
        result.setSuccessCount(0);
        result.setFailureCount(0);
        result.setSkippedCount(total);
        result.setAllSuccess(false);
        result.setBatchNumber(key);
        result.setProcessingTime(0L);
        idempotentService.save(key, result, 3600);
        return result;
    }

    @Override
    public BatchOperationResultDTO batchUpdateProductCategory(ExtendedBatchProductOperationDTO operationDTO) {
        String key = operationDTO.getIdempotentKey();
        if (key == null || key.isEmpty()) {
            key = idempotentService.generateKey("batch_category", operationDTO.getProductIds(), operationDTO.getOperatorId());
            operationDTO.setIdempotentKey(key);
        }
        BatchOperationResultDTO result = new BatchOperationResultDTO();
        int total = operationDTO.getProductIds() == null ? 0 : operationDTO.getProductIds().size();
        result.setTotalCount(total);
        result.setSuccessCount(0);
        result.setFailureCount(0);
        result.setSkippedCount(total);
        result.setAllSuccess(false);
        result.setBatchNumber(key);
        result.setProcessingTime(0L);
        idempotentService.save(key, result, 3600);
        return result;
    }

    @Override
    public BatchOperationResultDTO batchManageProductTags(ExtendedBatchProductOperationDTO operationDTO) {
        String key = operationDTO.getIdempotentKey();
        if (key == null || key.isEmpty()) {
            key = idempotentService.generateKey("batch_tags", operationDTO.getProductIds(), operationDTO.getOperatorId());
            operationDTO.setIdempotentKey(key);
        }
        BatchOperationResultDTO result = new BatchOperationResultDTO();
        int total = operationDTO.getProductIds() == null ? 0 : operationDTO.getProductIds().size();
        result.setTotalCount(total);
        result.setSuccessCount(0);
        result.setFailureCount(0);
        result.setSkippedCount(total);
        result.setAllSuccess(false);
        result.setBatchNumber(key);
        result.setProcessingTime(0L);
        idempotentService.save(key, result, 3600);
        return result;
    }

    @Override
    public BatchOperationResultDTO batchAuditProducts(ExtendedBatchProductOperationDTO operationDTO) {
        String key = operationDTO.getIdempotentKey();
        if (key == null || key.isEmpty()) {
            key = idempotentService.generateKey("batch_audit", operationDTO.getProductIds(), operationDTO.getOperatorId());
            operationDTO.setIdempotentKey(key);
        }
        BatchOperationResultDTO result = new BatchOperationResultDTO();
        int total = operationDTO.getProductIds() == null ? 0 : operationDTO.getProductIds().size();
        result.setTotalCount(total);
        result.setSuccessCount(0);
        result.setFailureCount(0);
        result.setSkippedCount(total);
        result.setAllSuccess(false);
        result.setBatchNumber(key);
        result.setProcessingTime(0L);
        idempotentService.save(key, result, 3600);
        return result;
    }
    
    @Override
    public BatchOperationResultDTO getBatchOperationResult(String idempotentKey) {
        return idempotentService.get(idempotentKey, BatchOperationResultDTO.class);
    }
}
