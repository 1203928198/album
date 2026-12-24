package com.example.ht.product.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.product.dto.CategoryWithChildrenCountVO;
import com.example.ht.product.dto.ProductCategoryDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductCategoryEsService;
import com.example.ht.product.service.ProductCategoryService;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.shopstat.event.ShopStatProductBatchChangedEvent;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProductCategoryServiceImpl extends ServiceImpl<ProductCategoryMapper, ProductCategory> implements ProductCategoryService {

    private final ProductCategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final com.example.ht.config.ElasticsearchConfig elasticsearchConfig;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean reorderCategories(Long userId, Integer level, List<Long> categoryIds) {
        if (userId == null || level == null || (level != 1 && level != 2)
                || categoryIds == null || categoryIds.isEmpty() || categoryIds.size() > 2000
                || categoryIds.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(categoryIds).size() != categoryIds.size()) {
            throw new com.example.ht.exception.BusinessException(400, "分类排序参数无效");
        }
        List<ProductCategory> own = categoryMapper.selectList(new LambdaQueryWrapper<ProductCategory>()
                .eq(ProductCategory::getUserId, userId).eq(ProductCategory::getLevel, level));
        Set<Long> currentIds = own.stream().map(ProductCategory::getId).collect(Collectors.toSet());
        if (!currentIds.equals(new HashSet<>(categoryIds))) {
            throw new com.example.ht.exception.BusinessException(409, "分类列表已变化，请刷新后重新排序");
        }
        for (int index = 0; index < categoryIds.size(); index++) {
            int updated = categoryMapper.update(null,
                    new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<ProductCategory>()
                            .eq(ProductCategory::getId, categoryIds.get(index))
                            .eq(ProductCategory::getUserId, userId)
                            .set(ProductCategory::getSortOrder, index));
            if (updated != 1) throw new com.example.ht.exception.BusinessException(409, "分类已变化，请重试");
        }
        clearCategoryCache(userId);
        syncUserCategoriesToEsAfterCommit(userId, null);
        return true;
    }

    @Autowired(required = false)
    private ProductEsService productEsService;

    @Autowired(required = false)
    private ProductCategoryEsService categoryEsService;

    // 常量定义
    private static final Integer LEVEL_ONE = 1;
    private static final Integer LEVEL_TWO = 2;
    private static final Long ROOT_PARENT_ID = 0L;
    private static final Integer DEFAULT_STATUS = 1;
    private static final Integer DEFAULT_SORT_ORDER = 0;
    private static final Integer CATEGORY_PRODUCT_DEFAULT_PAGE_SIZE = 30;
    private static final Integer CATEGORY_PRODUCT_MAX_PAGE_SIZE = 100;
    // 可关联二级分类的分页参数（单次最多 500 条，避免一次拉全量）
    private static final Integer AVAILABLE_SECONDARY_DEFAULT_LIMIT = 100;
    private static final Integer AVAILABLE_SECONDARY_MAX_LIMIT = 500;

    // 分类查询缓存：key = "userId_level"，TTL 60秒（分类变更极少）
    private static final long CATEGORY_CACHE_TTL_MILLIS = 60_000L;
    private static final ConcurrentMap<String, CachedCategoryList> CATEGORY_CACHE = new ConcurrentHashMap<>();

    @Data
    private static class CachedCategoryList {
        private Object data;
        private long timestamp;

        public CachedCategoryList(Object data, long timestamp) {
            this.data = data;
            this.timestamp = timestamp;
        }

        public boolean isValid() {
            return System.currentTimeMillis() - timestamp < CATEGORY_CACHE_TTL_MILLIS;
        }
    }

    @Data
    private static class CategoryProductPageResult {
        private final List<Product> products;
        private final boolean hasMore;
    }

    /**
     * 解析分类关联的父分类集合。
     *
     * <p>以 parent_ids 为准；parent_id 作为兜底一并计入，兼容层级搬家、一键转存等
     * 只写 parent_id 的旁路插入，下次写回时自动补全。</p>
     */
    private static Set<Long> resolveParentIds(ProductCategory category) {
        Set<Long> parentIds = new LinkedHashSet<>();
        if (StringUtils.isNotBlank(category.getParentIds())) {
            for (String part : category.getParentIds().split(",")) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    parentIds.add(Long.valueOf(trimmed));
                } catch (NumberFormatException e) {
                    log.warn("非法的 parent_ids 片段: {}", trimmed);
                }
            }
        }
        if (category.getParentId() != null && category.getParentId() > 0) {
            parentIds.add(category.getParentId());
        }
        return parentIds;
    }

    /**
     * 回写父分类集合：parent_id 固定取集合首个（主父），空集合置 0 且 parent_ids 写空串。
     *
     * <p>空集合必须写成空串而不是 null：MyBatis-Plus 默认 NOT_NULL 更新策略会跳过 null 字段，
     * 导致解绑后集合清不掉。</p>
     */
    private static void applyParentIds(ProductCategory category, Set<Long> parentIds) {
        if (parentIds == null || parentIds.isEmpty()) {
            category.setParentIds("");
            category.setParentId(ROOT_PARENT_ID);
            return;
        }
        category.setParentIds(parentIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
        category.setParentId(parentIds.iterator().next());
    }

    @Override
    public List<ProductCategory> getCategoryTree(Long userId) {
        // 查询用户的所有分类
        List<ProductCategory> allCategories = categoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getUserId, userId)
                        .orderByAsc(ProductCategory::getSortOrder)
        );

        // 构建树形结构
        return buildCategoryTree(allCategories);
    }

    /**
     * 构建分类树形结构。
     *
     * <p>二级分类可同时挂在多个一级分类下，所以先按父集合分组再挂载（O(n+m)，
     * 店铺分类树是公开接口，避免双层遍历）。</p>
     */
    private List<ProductCategory> buildCategoryTree(List<ProductCategory> allCategories) {
        List<ProductCategory> tree = new ArrayList<>();

        // 找到所有一级分类
        List<ProductCategory> level1Categories = allCategories.stream()
                .filter(category -> LEVEL_ONE.equals(category.getLevel()))
                .collect(Collectors.toList());

        // 找到所有二级分类
        List<ProductCategory> level2Categories = allCategories.stream()
                .filter(category -> LEVEL_TWO.equals(category.getLevel()))
                .collect(Collectors.toList());

        Map<Long, List<ProductCategory>> childrenByParent = new HashMap<>();
        List<ProductCategory> independentLevel2Categories = new ArrayList<>();
        for (ProductCategory level2Category : level2Categories) {
            Set<Long> parentIds = resolveParentIds(level2Category);
            if (parentIds.isEmpty()) {
                independentLevel2Categories.add(level2Category);
                continue;
            }
            for (Long parentId : parentIds) {
                childrenByParent.computeIfAbsent(parentId, key -> new ArrayList<>()).add(level2Category);
            }
        }

        // 构建一级分类及其子分类
        for (ProductCategory level1Category : level1Categories) {
            level1Category.setChildren(
                    childrenByParent.getOrDefault(level1Category.getId(), new ArrayList<>()));
            tree.add(level1Category); // 总是添加一级分类，即使没有子分类
        }

        // 添加未挂到任何一级分类的二级分类
        tree.addAll(independentLevel2Categories);

        return tree;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addCategory(ProductCategoryDTO dto, Long userId) {
        log.info("=== 添加分类 ===");
        log.info("接收到的DTO: {}", dto);
        log.info("categoryIcon: {}", dto.getCategoryIcon());
        log.info("parentId: {}", dto.getParentId());
        log.info("level: {}", dto.getLevel());
        
        // 验证级别和父ID的合法性
        validateCategoryLevel(dto.getParentId(), dto.getLevel());

        // 验证父分类是否属于当前用户
        if (!ROOT_PARENT_ID.equals(dto.getParentId())) {
            validateCategoryOwnership(dto.getParentId(), userId);
        }

        // 创建分类实体
        ProductCategory category = createCategoryFromDTO(dto, userId);
        log.info("创建的分类实体: {}", category);
        log.info("分类图标值: {}", category.getCategoryIcon());
        
        categoryMapper.insert(category);

        Long categoryId = category.getId();
        log.info("分类创建成功，ID: {}", categoryId);

        // 处理分类关联关系
        handleCategoryRelations(dto, categoryId, userId);

        clearCategoryCache(userId);
        // 不依赖 Canal：事务提交后直接重灌该用户分类到 ES
        syncUserCategoriesToEsAfterCommit(userId, null);
        return categoryId;
    }

    /**
     * 从DTO创建分类实体
     */
    private ProductCategory createCategoryFromDTO(ProductCategoryDTO dto, Long userId) {
        ProductCategory category = new ProductCategory();
        category.setUserId(userId);
        category.setParentId(dto.getParentId());
        category.setParentIds(dto.getParentId() != null && dto.getParentId() > 0
                ? String.valueOf(dto.getParentId()) : "");
        category.setCategoryName(dto.getCategoryName());
        category.setCategoryIcon(dto.getCategoryIcon());
        category.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : DEFAULT_SORT_ORDER);
        category.setLevel(dto.getLevel());
        category.setStatus(DEFAULT_STATUS);
        return category;
    }

    /**
     * 处理分类关联关系
     */
    private void handleCategoryRelations(ProductCategoryDTO dto, Long categoryId, Long userId) {
        if (LEVEL_ONE.equals(dto.getLevel())) {
            // 一级分类：处理二级分类关联
            handleSecondaryCategoryAssociation(dto.getSecondaryCategoryIds(), categoryId, userId);
        } else if (LEVEL_TWO.equals(dto.getLevel())) {
            // 二级分类：处理商品关联
            updateProductCategoryForSpecificProduct(
                    dto.getProductIds(),
                    dto.getRemovedProductIds(),
                    Boolean.TRUE.equals(dto.getIncrementalProductUpdate()),
                    categoryId,
                    dto.getCategoryName(),
                    userId
            );
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCategory(Long id, ProductCategoryDTO dto, Long userId) {
        log.info("=== 更新分类 ===");
        log.info("分类ID: {}", id);
        log.info("接收到的DTO: {}", dto);
        log.info("categoryIcon: {}", dto.getCategoryIcon());
        
        ProductCategory existingCategory = getAndValidateCategory(id, userId);
        if (existingCategory == null) {
            log.error("分类不存在或不属于当前用户，ID: {}", id);
            return false;
        }

        log.info("更新前的分类: {}", existingCategory);

        // 验证级别和父ID的合法性
        validateCategoryLevel(dto.getParentId(), dto.getLevel());

        // 验证父分类是否属于当前用户
        if (!ROOT_PARENT_ID.equals(dto.getParentId())) {
            validateCategoryOwnership(dto.getParentId(), userId);
        }

        // 更新分类基本信息
        updateCategoryFromDTO(existingCategory, dto);
        
        log.info("更新后的分类: {}", existingCategory);
        log.info("更新后的categoryIcon: {}", existingCategory.getCategoryIcon());

        boolean success = categoryMapper.updateById(existingCategory) > 0;
        
        log.info("数据库更新结果: {}", success);

        // 处理关联关系
        handleCategoryRelations(dto, id, userId);
        clearCategoryCache(userId);
        // 不依赖 Canal：事务提交后直接重灌该用户分类到 ES
        syncUserCategoriesToEsAfterCommit(userId, null);
        return success;
    }

    /**
     * 获取并验证分类
     */
    private ProductCategory getAndValidateCategory(Long id, Long userId) {
        return categoryMapper.selectOne(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getId, id)
                        .eq(ProductCategory::getUserId, userId)
        );
    }

    /**
     * 验证分类所有权
     */
    private void validateCategoryOwnership(Long categoryId, Long userId) {
        if (categoryId != null && !ROOT_PARENT_ID.equals(categoryId)) {
            ProductCategory parentCategory = categoryMapper.selectOne(
                    new LambdaQueryWrapper<ProductCategory>()
                            .eq(ProductCategory::getId, categoryId)
                            .eq(ProductCategory::getUserId, userId)
            );
            if (parentCategory == null) {
                throw new RuntimeException("父分类不存在或不属于当前用户");
            }
        }
    }

    /**
     * 从DTO更新分类实体
     */
    private void updateCategoryFromDTO(ProductCategory category, ProductCategoryDTO dto) {
        category.setCategoryName(dto.getCategoryName());
        category.setCategoryIcon(dto.getCategoryIcon());
        category.setLevel(dto.getLevel());
        // 小分类可挂多个大分类：已有关联时不接受编辑页提交的 parentId，避免主父被改来改去
        if (LEVEL_ONE.equals(dto.getLevel()) || resolveParentIds(category).isEmpty()) {
            category.setParentId(dto.getParentId());
        }
        if (dto.getSortOrder() != null) {
            category.setSortOrder(dto.getSortOrder());
        }
    }

    @Override
    public void validateCategoryLevel(Long parentId, Integer level) {
        if (LEVEL_ONE.equals(level)) {
            // 一级分类的父ID必须是0
            if (!ROOT_PARENT_ID.equals(parentId)) {
                throw new RuntimeException("一级分类的父ID必须为0");
            }
        } else if (LEVEL_TWO.equals(level)) {
            // 二级分类的父ID可以是0（未关联状态）或者有效的父分类ID
            if (!ROOT_PARENT_ID.equals(parentId) && parentId == null) {
                throw new RuntimeException("二级分类的父ID必须是0或有效的分类ID");
            }
        } else {
            throw new RuntimeException("不支持的分类级别: " + level);
        }
    }

    @Override
    public List<ProductCategory> getLevel2Categories(Long userId) {
        return categoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getUserId, userId)
                        .ne(ProductCategory::getParentId, ROOT_PARENT_ID)
                        .orderByAsc(ProductCategory::getSortOrder)
        );
    }
    /**
     * 处理二级分类关联
     */
    private void handleSecondaryCategoryAssociation(String secondaryCategoryIds, Long categoryId, Long userId) {
        if (StringUtils.isBlank(secondaryCategoryIds)) {
            // 空列表：只解开本大分类的关联，其它大分类的绑定保持不变
            detachParentFromSubCategories(categoryId, userId);
            return;
        }
        // 先获取当前已关联的二级分类，再处理新的关联关系
        List<ProductCategory> currentlyAssociated = getSubCategories(categoryId, userId);
        processNewSecondaryAssociations(secondaryCategoryIds, categoryId, userId, currentlyAssociated);
    }

    /**
     * 从子分类的父集合中摘掉指定一级分类。
     *
     * <p>主父被摘掉时顺延到剩余的第一个父；集合为空时 parent_id 置 0、parent_ids 置空串。</p>
     */
    private void detachParentFromSubCategories(Long parentId, Long userId) {
        for (ProductCategory subCategory : getSubCategories(parentId, userId)) {
            Set<Long> parentIds = resolveParentIds(subCategory);
            if (parentIds.remove(parentId)) {
                applyParentIds(subCategory, parentIds);
                categoryMapper.updateById(subCategory);
            }
        }
    }

    /**
     * 处理新的二级分类关联
     */
    private void processNewSecondaryAssociations(String secondaryCategoryIds, Long categoryId,
                                                 Long userId, List<ProductCategory> currentlyAssociated) {
        String[] secondaryIds = secondaryCategoryIds.split(",");
        Set<Long> newSecondaryIds = new HashSet<>();

        // 解析新的二级分类ID
        for (String secondaryId : secondaryIds) {
            try {
                Long id = Long.valueOf(secondaryId.trim());
                newSecondaryIds.add(id);
            } catch (NumberFormatException e) {
                log.warn("无效的二级分类ID格式: {}", secondaryId);
            }
        }

        // 移除不再关联的二级分类（只摘掉本大分类）
        for (ProductCategory existingCategory : currentlyAssociated) {
            if (newSecondaryIds.contains(existingCategory.getId())) {
                continue;
            }
            Set<Long> parentIds = resolveParentIds(existingCategory);
            if (parentIds.remove(categoryId)) {
                applyParentIds(existingCategory, parentIds);
                categoryMapper.updateById(existingCategory);
            }
        }

        // 添加新的关联
        for (Long secondaryId : newSecondaryIds) {
            associateSecondaryCategory(secondaryId, categoryId, userId);
        }
    }

    /**
     * 关联二级分类到一级分类。
     *
     * <p>关系写入 parent_ids 集合：只有集合为空时，本次的一级分类才会成为 parent_id（主父），
     * 已有主父时只追加为副父，不覆盖原归属。</p>
     */
    private void associateSecondaryCategory(Long secondaryId, Long categoryId, Long userId) {
        // 验证二级分类属于当前用户
        ProductCategory secondaryCategory = categoryMapper.selectOne(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getId, secondaryId)
                        .eq(ProductCategory::getUserId, userId)
        );

        if (secondaryCategory == null) {
            log.warn("二级分类不存在或不属于当前用户: {}", secondaryId);
            return;
        }

        if (!LEVEL_TWO.equals(secondaryCategory.getLevel())) {
            log.warn("分类 {} 不是二级分类", secondaryId);
            return;
        }

        Set<Long> parentIds = resolveParentIds(secondaryCategory);
        if (parentIds.contains(categoryId)) {
            // 已关联，保持幂等
            return;
        }
        parentIds.add(categoryId);
        applyParentIds(secondaryCategory, parentIds);
        categoryMapper.updateById(secondaryCategory);
    }

    /**
     * 解析逗号分隔的商品ID字符串
     */
    private List<Long> parseProductIds(String productIdsStr) {
        List<Long> productIdList = new ArrayList<>();
        if (StringUtils.isNotBlank(productIdsStr)) {
            String[] ids = productIdsStr.split(",");
            for (String idStr : ids) {
                try {
                    Long productId = Long.parseLong(idStr.trim());
                    productIdList.add(productId);
                } catch (NumberFormatException e) {
                    log.warn("无效的商品ID格式: {}", idStr);
                }
            }
        }
        return productIdList;
    }

    /**
     * 更新特定商品的分类信息
     */
    private void updateProductCategoryForSpecificProduct(String productIds, String removedProductIds, boolean incremental,
                                                         Long categoryId, String categoryName, Long userId) {
        List<Long> selectedProductIds = parseProductIds(productIds);
        Set<Long> selectedIdSet = new HashSet<>(selectedProductIds);

        Map<Long, Product> changedProductMap = new HashMap<>();

        if (incremental) {
            List<Long> removedIds = parseProductIds(removedProductIds);
            if (!removedIds.isEmpty()) {
                List<Product> removedProducts = productMapper.selectBatchIds(removedIds);
                for (Product product : removedProducts) {
                    if (product == null || product.getId() == null) continue;
                    if (!userId.equals(product.getCreateUserId())) continue;
                    if (removeCategoryFromProduct(product, categoryId)) {
                        changedProductMap.put(product.getId(), product);
                    }
                }
            }
        } else {
            List<Product> boundProducts = productMapper.selectBoundProductsByCategoryAndUserId(userId, "[" + categoryId + "]");
            for (Product product : boundProducts) {
                if (product == null || product.getId() == null) continue;
                if (!selectedIdSet.contains(product.getId())) {
                    if (removeCategoryFromProduct(product, categoryId)) {
                        changedProductMap.put(product.getId(), product);
                    }
                } else if (addCategoryToProduct(product, categoryId, categoryName)) {
                    changedProductMap.put(product.getId(), product);
                }
            }
        }

        if (!selectedProductIds.isEmpty()) {
            List<Product> selectedProducts = productMapper.selectBatchIds(selectedProductIds);
            for (Product product : selectedProducts) {
                if (product == null || product.getId() == null) continue;
                if (!userId.equals(product.getCreateUserId())) continue;
                if (addCategoryToProduct(product, categoryId, categoryName)) {
                    changedProductMap.put(product.getId(), product);
                }
            }
        }

        for (Product product : changedProductMap.values()) {
            productMapper.updateById(product);
        }
        // 只把「已上架且今日创建/更新」的商品计入今日动态（updateById 不改 update_time，
        // 与 rebuild 的 update_time>=today 口径保持一致，避免动态数虚增）
        List<Long> activeProductIds = changedProductMap.values().stream()
                .filter(product -> Integer.valueOf(1).equals(product.getStatus()))
                .filter(ProductCategoryServiceImpl::isTodayDynamic)
                .map(Product::getId)
                .collect(Collectors.toList());
        eventPublisher.publishEvent(new ShopStatProductBatchChangedEvent(
                userId, activeProductIds, 0L, 0L, true));
        // 分类变更只改了商品表，ES 商品索引不会自动更新：提交后把变更商品重新同步并刷新，
        // 保证分类修改页立刻能查到最新绑定关系（Canal 停机时同样生效）
        syncChangedProductsToEsAfterCommit(new ArrayList<>(changedProductMap.values()));
    }

    /**
     * 从用户的所有商品中移除指定的分类
     */
    private void removeCategoryFromUserProducts(Long categoryId, Long userId) {
        List<Product> userProducts = productMapper.selectBoundProductsByCategoryAndUserId(userId, "[" + categoryId + "]");
        List<Long> activeProductIds = new ArrayList<>();

        for (Product product : userProducts) {
            try {
                if (removeCategoryFromProduct(product, categoryId)) {
                    productMapper.updateById(product);
                    if (Integer.valueOf(1).equals(product.getStatus()) && isTodayDynamic(product)) {
                        activeProductIds.add(product.getId());
                    }
                }
            } catch (Exception e) {
                log.error("解析商品ID {} 的分类列表失败", product.getId(), e);
            }
        }
        eventPublisher.publishEvent(new ShopStatProductBatchChangedEvent(
                userId, activeProductIds, 0L, 0L, true));
    }

    /**
     * 从JSON数组中移除指定分类
     */
    private boolean removeCategoryFromArray(JSONArray categoryArray, Long categoryId) {
        boolean modified = false;

        for (int i = 0; i < categoryArray.size(); i++) {
            JSONObject categoryObj = categoryArray.getJSONObject(i);
            Long catId = categoryObj.getLong("id");
            if (catId != null && catId.equals(categoryId)) {
                categoryArray.remove(i);
                modified = true;
                i--; // 调整索引
                break;
            }
        }

        return modified;
    }

    private boolean removeCategoryFromProduct(Product product, Long categoryId) {
        JSONArray categoryArray = parseOrCreateCategoryArray(product.getCategoryList());
        boolean modified = removeCategoryFromArray(categoryArray, categoryId);
        if (modified) {
            product.setCategoryList(categoryArray.toString());
        }
        return modified;
    }

    /**
     * 今日动态判定：商品已上架，且今日创建或今日更新。
     *
     * <p>分类移动/删分类走 updateById 时不会刷新 update_time（无 @TableField(fill)），
     * 若对所有上架商品都计今日动态，会让 shop_stat.dynamic_num 与 rebuild（update_time>=today）
     * 不一致。这里按商品自身的 create_time/update_time 判定，保持增量与重建口径一致。</p>
     */
    private static boolean isTodayDynamic(Product product) {
        if (product == null) {
            return false;
        }
        LocalDate today = LocalDate.now();
        if (isSameDay(product.getCreateTime(), today)) {
            return true;
        }
        return isSameDay(product.getUpdateTime(), today);
    }

    private static boolean isSameDay(LocalDateTime time, LocalDate day) {
        return time != null && time.toLocalDate().isEqual(day);
    }

    /**
     * 为指定商品添加分类信息（商品已预加载，不再查库）
     */
    private boolean addCategoryToProduct(Product product, Long categoryId, String categoryName) {
        JSONArray categoryArray = parseOrCreateCategoryArray(product.getCategoryList());

        // 添加或更新分类信息
        boolean modified = updateCategoryInArray(categoryArray, categoryId, categoryName);

        if (modified) {
            product.setCategoryList(categoryArray.toString());
        }
        return modified;
    }

    /**
     * 解析或创建分类数组
     */
    private JSONArray parseOrCreateCategoryArray(String categoryList) {
        if (categoryList == null || categoryList.isEmpty()) {
            return new JSONArray();
        }

        try {
            return JSONUtil.parseArray(categoryList);
        } catch (Exception e) {
            log.error("解析商品分类列表失败", e);
            return new JSONArray();
        }
    }

    /**
     * 在数组中更新分类信息
     */
    private boolean updateCategoryInArray(JSONArray categoryArray, Long categoryId, String categoryName) {
        JSONObject newCategory = new JSONObject();
        newCategory.set("id", categoryId);        // 使用 set() 替代 put()
        newCategory.set("name", categoryName);     // 使用 set() 替代 put()

        // 检查是否已存在该分类
        boolean exists = false;
        boolean modified = false;
        for (int i = 0; i < categoryArray.size(); i++) {
            JSONObject existingCategory = categoryArray.getJSONObject(i);
            Long existingId = existingCategory.getLong("id");
            if (existingId != null && existingId.equals(categoryId)) {
                String existingName = existingCategory.getStr("name");
                if (categoryName == null ? existingName != null : !categoryName.equals(existingName)) {
                    existingCategory.set("name", categoryName);  // 使用 set() 替代 put()
                    modified = true;
                }
                exists = true;
                break;
            }
        }

        if (!exists) {
            categoryArray.add(newCategory);
            modified = true;
        }
        return modified;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCategory(Long id, Long userId) {
        ProductCategory category = getAndValidateCategory(id, userId);
        if (category == null) {
            return false;
        }

        if (LEVEL_ONE.equals(category.getLevel())) {
            // 一级分类删除：只解除该大分类与子分类的关联，其它大分类的绑定保留
            detachParentFromSubCategories(id, userId);
        } else {
            // 二级分类删除检查
            if (isCategoryBoundToProduct(id, userId)) {
                throw new RuntimeException("该二级分类已被商品绑定，无法删除");
            }

            // 清除与用户商品的关联
            removeCategoryFromUserProducts(id, userId);
        }

        boolean result = categoryMapper.deleteById(id) > 0;

        clearCategoryCache(userId);
        // 不依赖 Canal：事务提交后移除已删分类，并重灌该用户剩余分类（一级分类删除会重置子分类 parent_id）
        syncUserCategoriesToEsAfterCommit(userId, id);
        return result;
    }

    @Override
    public List<ProductCategory> getCategoriesByLevel(Long userId, Integer level) {
        String cacheKey = userId + "_" + level;
        CachedCategoryList cached = CATEGORY_CACHE.get(cacheKey);
        if (cached != null && cached.isValid()) {
            return (List<ProductCategory>) cached.getData();
        }

        // 只走 ES（数据库只写不读：不再降级 MySQL）：ES 查询异常直接向上抛出
        List<ProductCategory> result = categoryEsService.getCategoriesByLevel(userId, level).stream()
                .map(this::convertCategoryDocToEntity)
                .collect(Collectors.toList());
        log.debug("使用ES查询分类成功，userId={}, level={}, count={}", userId, level, result.size());

        CATEGORY_CACHE.put(cacheKey, new CachedCategoryList(result, System.currentTimeMillis()));
        log.debug("写入分类缓存: userId={}, level={}, count={}", userId, level, result.size());
        return result;
    }

    /**
     * 获取一级分类及其二级分类数量
     */
    @Override
    public List<CategoryWithChildrenCountVO> getLevel1CategoriesWithChildrenCount(Long userId) {
        String cacheKey = userId + "_1_withCount";
        CachedCategoryList cached = CATEGORY_CACHE.get(cacheKey);
        if (cached != null && cached.isValid()) {
            return (List<CategoryWithChildrenCountVO>) cached.getData();
        }

        // 只走 ES（数据库只写不读：不再降级 MySQL）：ES 查询异常直接向上抛出
        List<ProductCategory> level1Categories = categoryEsService.getCategoriesByLevel(userId, LEVEL_ONE).stream()
                .map(this::convertCategoryDocToEntity)
                .collect(Collectors.toList());
        log.debug("使用ES查询一级分类成功，userId={}, count={}", userId, level1Categories.size());

        if (level1Categories.isEmpty()) {
            List<CategoryWithChildrenCountVO> empty = Collections.emptyList();
            CATEGORY_CACHE.put(cacheKey, new CachedCategoryList(empty, System.currentTimeMillis()));
            return empty;
        }

        // 统计二级分类数量：小分类可挂多个一级分类，ES 的 parentId 只有主父，改查库后按父集合分组
        List<Long> categoryIds = level1Categories.stream()
                .map(ProductCategory::getId)
                .collect(Collectors.toList());
        Map<Long, Integer> childrenCountMap = loadLevel2ChildrenCountMap(userId);

        // 使用ES批量统计每个一级分类的商品数量（失败仅记录日志，不影响主流程）
        Map<Long, Long> productCountMap = new HashMap<>();
        if (productEsService != null) {
            try {
                productCountMap = productEsService.countProductsByCategoryIds(userId, categoryIds);
                log.debug("ES统计一级分类商品数量完成，userId={}, counts={}", userId, productCountMap);
            } catch (Exception e) {
                log.error("ES统计一级分类商品数量失败，userId={}", userId, e);
            }
        }
        final Map<Long, Long> finalProductCountMap = productCountMap;

        // 转换为VO并设置子分类数量和商品数量
        List<CategoryWithChildrenCountVO> result = level1Categories.stream().map(category -> {
            CategoryWithChildrenCountVO vo = new CategoryWithChildrenCountVO();
            BeanUtils.copyProperties(category, vo);
            vo.setChildrenCount(childrenCountMap.getOrDefault(category.getId(), 0));
            vo.setProductCount(finalProductCountMap.getOrDefault(category.getId(), 0L));
            return vo;
        }).collect(Collectors.toList());

        CATEGORY_CACHE.put(cacheKey, new CachedCategoryList(result, System.currentTimeMillis()));
        return result;
    }

    /**
     * 统计一级分类下的二级分类数量。
     *
     * <p>小分类可同时挂多个一级分类，而 ES 文档里的 parentId 只有主父，
     * term 聚合会漏计，因此按用户查出全部二级分类后按父集合在内存分组
     * （单用户分类数很少，单次查询即可）。</p>
     *
     * @param userId 用户ID
     * @return key=一级分类id, value=二级分类数量
     */
    private Map<Long, Integer> loadLevel2ChildrenCountMap(Long userId) {
        Map<Long, Integer> childrenCountMap = new HashMap<>();
        List<ProductCategory> level2Categories = categoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getUserId, userId)
                        .eq(ProductCategory::getLevel, LEVEL_TWO));
        for (ProductCategory level2Category : level2Categories) {
            for (Long parentId : resolveParentIds(level2Category)) {
                childrenCountMap.merge(parentId, 1, Integer::sum);
            }
        }
        return childrenCountMap;
    }

    @Override
    public ProductCategory getCategoryById(Long id) {
        return categoryMapper.selectById(id);
    }

    @Override
    public List<ProductCategory> getCategoriesByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        // 去重避免重复主键，按ID批量查询，不做用户ID过滤
        List<Long> distinctIds = ids.stream()
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (distinctIds.isEmpty()) {
            return new ArrayList<>();
        }
        return categoryMapper.selectBatchIds(distinctIds);
    }

    @Override
    public List<ProductCategory> getUserCategories(Long userId) {
        return categoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getUserId, userId)
                        .orderByAsc(ProductCategory::getSortOrder)
        );
    }

    @Override
    public List<ProductCategory> getSubCategories(Long parentId, Long userId) {
        return categoryMapper.selectList(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getUserId, userId)
                        // parent_ids 为多父集合；parent_id 兜底兼容只写单父的旁路插入（层级搬家/转存）
                        .apply("(parent_id = {0} OR FIND_IN_SET({0}, parent_ids))", parentId)
                        .orderByAsc(ProductCategory::getSortOrder)
        );
    }

    /**
     * 分页获取可关联的二级分类。
     *
     * <p>小分类可挂多个一级分类，已关联其它大分类的也要出现在候选里，
     * 因此这里不按父分类过滤；已在本大分类下的项由前端置灰。</p>
     */
    @Override
    public Map<String, Object> getAvailableSecondaryCategories(Long userId, String keyword,
                                                               Integer offset, Integer limit) {
        int start = offset == null || offset < 0 ? 0 : offset;
        int size = limit == null || limit < 1
                ? AVAILABLE_SECONDARY_DEFAULT_LIMIT
                : Math.min(limit, AVAILABLE_SECONDARY_MAX_LIMIT);

        LambdaQueryWrapper<ProductCategory> wrapper = new LambdaQueryWrapper<ProductCategory>()
                .eq(ProductCategory::getUserId, userId)
                .eq(ProductCategory::getLevel, LEVEL_TWO);
        if (StringUtils.isNotBlank(keyword)) {
            wrapper.like(ProductCategory::getCategoryName, keyword.trim());
        }
        // sort_order 有大量重复值，追加 id 保证翻页顺序稳定（不重不漏）
        wrapper.orderByAsc(ProductCategory::getSortOrder)
                .orderByAsc(ProductCategory::getId);
        // 多取一条用于判断是否还有下一页，省掉一次 count 查询
        wrapper.last("LIMIT " + start + ", " + (size + 1));

        List<ProductCategory> rows = categoryMapper.selectList(wrapper);
        boolean hasMore = rows.size() > size;
        List<ProductCategory> list = hasMore ? new ArrayList<>(rows.subList(0, size)) : rows;

        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("hasMore", hasMore);
        return result;
    }

    @Override
    public boolean hasChildren(Long categoryId) {
        return categoryMapper.selectCount(
                new LambdaQueryWrapper<ProductCategory>()
                        .eq(ProductCategory::getParentId, categoryId)
        ) > 0;
    }

    @Override
    public boolean isCategoryBoundToProduct(Long categoryId, Long userId) {
        // 只查询当前用户的商品
        List<Product> userProducts = productMapper.selectList(
                new LambdaQueryWrapper<Product>()
                        .eq(Product::getCreateUserId, userId)
                        .isNotNull(Product::getCategoryList)
                        .like(Product::getCategoryList, String.valueOf(categoryId))
        );

        return userProducts.stream()
                .anyMatch(product -> isProductBoundToCategory(product, categoryId));
    }

    /**
     * 检查商品是否绑定了指定分类
     */
    private boolean isProductBoundToCategory(Product product, Long categoryId) {
        if (product.getCategoryList() == null || product.getCategoryList().isEmpty()) {
            return false;
        }

        try {
            JSONArray categoryArray = JSONUtil.parseArray(product.getCategoryList());
            for (int i = 0; i < categoryArray.size(); i++) {
                JSONObject categoryObj = categoryArray.getJSONObject(i);
                Long catId = categoryObj.getLong("id");
                if (catId != null && catId.equals(categoryId)) {
                    return true;
                }
            }
        } catch (Exception e) {
            log.error("解析商品分类列表失败", e);
        }

        return false;
    }

    @Override
    public ProductCategory getCategoryDetailById(Long id, boolean withProducts) {
        ProductCategory category = categoryMapper.selectById(id);
        // withProducts=false 供只回显分类本身的编辑页使用：跳过 ES 商品查询与商品数据序列化
        if (category == null || !withProducts) {
            return category;
        }
        // 优先使用ES查询分类关联商品；仅当ES查询异常且开启"降级MySQL查询"开关时，才降级到数据库查询
        List<Product> relatedProducts;
        try {
            relatedProducts = getProductsByCategoryIdFromEs(
                    id,
                    category.getUserId(),
                    null,
                    1,
                    CATEGORY_PRODUCT_DEFAULT_PAGE_SIZE
            ).getProducts();
        } catch (Exception e) {
            log.warn("ES查询分类关联商品失败: categoryId={}", id, e);
            if (elasticsearchConfig.isMysqlFallbackEnabled()) {
                relatedProducts = getProductsByCategoryId(
                        id,
                        category.getUserId(),
                        null,
                        1,
                        CATEGORY_PRODUCT_DEFAULT_PAGE_SIZE
                ).getProducts();
            } else {
                // 降级开关关闭：不理会降级查询，向上抛出异常
                throw new RuntimeException("ES查询分类关联商品失败，且降级MySQL查询开关未开启", e);
            }
        }
        category.setProducts(relatedProducts);
        category.setProductIds(relatedProducts.stream()
                .filter(product -> product != null && product.getId() != null)
                .map(Product::getId)
                .collect(Collectors.toList()));
        return category;
    }

    @Override
    public Map<String, Object> getCategoryProductsById(Long id, Integer page, Integer size, String keyword) {
        ProductCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new RuntimeException("分类不存在");
        }

        int currentPage = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? CATEGORY_PRODUCT_DEFAULT_PAGE_SIZE : Math.min(size, CATEGORY_PRODUCT_MAX_PAGE_SIZE);
        String searchKeyword = StringUtils.isBlank(keyword) ? null : keyword.trim();

        // 优先使用ES查询；仅当ES查询异常且开启"降级MySQL查询"开关时，才降级到数据库查询
        CategoryProductPageResult pageResult;
        try {
            pageResult = getProductsByCategoryIdFromEs(id, category.getUserId(), searchKeyword, currentPage, pageSize);
        } catch (Exception e) {
            log.warn("ES查询分类商品失败: categoryId={}, keyword={}", id, searchKeyword, e);
            if (elasticsearchConfig.isMysqlFallbackEnabled()) {
                pageResult = getProductsByCategoryId(id, category.getUserId(), searchKeyword, currentPage, pageSize);
            } else {
                // 降级开关关闭：不理会降级查询，向上抛出异常
                throw new RuntimeException("ES查询分类商品失败，且降级MySQL查询开关未开启", e);
            }
        }

        List<Product> products = new ArrayList<>(pageResult.getProducts());
        new com.example.ht.product.service.ProductVisibilityAccess(productMapper).retainReadable(
                products, com.example.ht.security.SecurityUserUtil.currentUserIdOrNull());

        Map<String, Object> result = new HashMap<>();
        result.put("products", products);
        result.put("total", null);
        result.put("page", currentPage);
        result.put("size", pageSize);
        result.put("finished", !pageResult.isHasMore());
        return result;
    }

    /**
     * 根据分类ID查询关联的商品
     */
    private CategoryProductPageResult getProductsByCategoryId(Long categoryId, Long userId, String keyword, Integer page, Integer size) {
        int currentPage = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? CATEGORY_PRODUCT_DEFAULT_PAGE_SIZE : Math.min(size, CATEGORY_PRODUCT_MAX_PAGE_SIZE);
        int offset = (currentPage - 1) * pageSize;
        int fetchSize = pageSize + 1;
        String categoryJson = "[" + categoryId + "]";
        List<String> keywordTokens = splitSearchWords(keyword);
        List<Product> rows;
        if (StringUtils.isBlank(keyword)) {
            rows = productMapper.selectProductPageByCategoryAndUserId(userId, categoryJson, null, Collections.emptyList(), offset, fetchSize);
        } else {
            rows = getProductsByCategoryIdWithKeyword(userId, categoryJson, keyword, keywordTokens, offset, fetchSize);
        }
        boolean hasMore = rows.size() > pageSize;
        List<Product> result = hasMore ? new ArrayList<>(rows.subList(0, pageSize)) : rows;
        return new CategoryProductPageResult(result, hasMore);
    }

    private List<Product> getProductsByCategoryIdWithKeyword(Long userId,
                                                             String categoryJson,
                                                             String keyword,
                                                             List<String> keywordTokens,
                                                             int offset,
                                                             int fetchSize) {
        int candidateSize = offset + fetchSize;
        List<Product> liteProducts = productMapper.selectProductPageByCategoryAndUserIdLiteKeyword(
                userId, categoryJson, keyword, keywordTokens, 0, candidateSize);
        if (liteProducts.size() > offset) {
            int liteEnd = Math.min(liteProducts.size(), offset + fetchSize);
            List<Product> result = new ArrayList<>(liteProducts.subList(offset, liteEnd));
            int remaining = fetchSize - result.size();
            if (remaining <= 0 || liteProducts.size() >= candidateSize) {
                return result;
            }

            List<Product> descriptionProducts = productMapper.selectProductPageByCategoryAndUserIdDescriptionKeyword(
                    userId, categoryJson, keyword, keywordTokens, 0, remaining);
            result.addAll(descriptionProducts);
            return result;
        }

        if (liteProducts.size() >= candidateSize) {
            return Collections.emptyList();
        }

        int descriptionOffset = Math.max(0, offset - liteProducts.size());
        return productMapper.selectProductPageByCategoryAndUserIdDescriptionKeyword(
                userId, categoryJson, keyword, keywordTokens, descriptionOffset, fetchSize);
    }

    // <--- 修复点：分词搜索，文案太长时整串LIKE无法匹配，分词后提高命中率
    private List<String> splitSearchWords(String searchWords) {
        if (searchWords == null || searchWords.trim().isEmpty()) {
            return Collections.emptyList();
        }
        String normalized = searchWords.trim();
        if (normalized.length() < 4) {
            return Collections.emptyList();
        }
        return java.util.Arrays.stream(normalized.split("[\\s,，。；;、/|]+"))
                .map(String::trim)
                .filter(token -> token.length() >= 2)
                .distinct()
                .limit(8)
                .collect(Collectors.toList());
    }

    /**
     * 使用 ES 根据分类ID查询关联的商品（性能优化版本）
     */
    private CategoryProductPageResult getProductsByCategoryIdFromEs(Long categoryId, Long userId, String keyword, Integer page, Integer size) {
        try {
            int currentPage = page == null || page < 1 ? 1 : page;
            int pageSize = size == null || size < 1 ? CATEGORY_PRODUCT_DEFAULT_PAGE_SIZE : Math.min(size, CATEGORY_PRODUCT_MAX_PAGE_SIZE);

            org.springframework.data.domain.Page<com.example.ht.product.document.ProductDocument> esPage;

            if (StringUtils.isBlank(keyword)) {
                // 使用 categoryIds 模糊查询，支持商品属于多个分类的场景
                esPage = productEsService.searchProductsByCategoryIds(userId, categoryId, currentPage, pageSize + 1);
            } else {
                esPage = productEsService.searchProductsByCategoryIdsAndKeyword(userId, categoryId, keyword.trim(), currentPage, pageSize + 1);
            }

            List<Product> products = esPage.getContent().stream()
                    .limit(pageSize)
                    .map(productEsService::convertToProduct)
                    .collect(Collectors.toList());

            boolean hasMore = esPage.getContent().size() > pageSize;

            return new CategoryProductPageResult(products, hasMore);
        } catch (Exception e) {
            log.error("ES查询商品失败，降级到数据库: categoryId={}, userId={}, keyword={}", categoryId, userId, keyword, e);
            throw e;
        }
    }

    /**
     * 清除当前用户的分类缓存（增删改分类后调用）
     */
    private void clearCategoryCache(Long userId) {
        if (userId == null) return;
        // 前缀匹配清理该用户全部分类缓存（覆盖 _1/_2/_1_withCount 等任意级别组合）
        String prefix = userId + "_";
        CATEGORY_CACHE.keySet().removeIf(key -> key.startsWith(prefix));
    }

    /**
     * 分类增删改后同步 ES（<b>不依赖 Canal</b>）。
     *
     * <p>放在事务提交后执行：事务回滚时不应写 ES，同时保证读到的是最终数据。
     * 同步「该用户全部分类」而非单条，是因为一级分类的增删改会连带修改其二级分类的
     * {@code parent_id}（展示用的主父），只同步单条会漏掉这些子分类。</p>
     *
     * <p>失败只记录日志，绝不影响分类增删改本身的返回结果；ES 开关关闭时
     * {@code syncCategories} 内部会自行跳过。</p>
     *
     * @param userId            分类所属用户
     * @param deletedCategoryId 本次删除的分类 id（无删除传 null），需从 ES 索引中移除
     */
    private void syncUserCategoriesToEsAfterCommit(Long userId, Long deletedCategoryId) {
        if (userId == null) {
            return;
        }
        Runnable syncAction = () -> {
            try {
                if (deletedCategoryId != null) {
                    deleteCategoryFromEs(deletedCategoryId);
                }
                if (categoryEsService == null) {
                    log.warn("ProductCategoryEsService未注入，跳过分类变更后的ES同步");
                    return;
                }
                List<ProductCategory> categories = categoryMapper.selectList(
                        new LambdaQueryWrapper<ProductCategory>()
                                .eq(ProductCategory::getUserId, userId));
                if (!categories.isEmpty()) {
                    categoryEsService.syncCategories(categories);
                }
                // 写完即刷新：不刷新要等索引的 refresh 间隔才可见，紧接着的列表查询会读到旧快照
                categoryEsService.refreshCategoryIndex();
                // 刷新之后再清缓存，避免把刷新前的旧快照缓存 60 秒
                clearCategoryCache(userId);
            } catch (Exception e) {
                log.error("分类变更后同步ES失败（不依赖Canal的自保链路）, userId={}, deletedId={}",
                        userId, deletedCategoryId, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    syncAction.run();
                }
            });
        } else {
            syncAction.run();
        }
    }

    /**
     * 分类变更后同步受影响的商品到 ES 并刷新索引。
     *
     * <p>按 id 回库重取后再同步：{@code category_ids} 是数据库生成列，分类增删只改了
     * {@code category_list}，内存里的商品对象仍带变更前的 {@code categoryIds}，
     * 直接拿去同步会把旧分类写回 ES，等于没同步。</p>
     *
     * <p>放在事务提交后执行：回滚时不应写 ES。ES 开关关闭或失败只记日志，
     * 由 Canal / 兜底巡检 / 全量同步保证最终一致。</p>
     */
    private void syncChangedProductsToEsAfterCommit(List<Product> changedProducts) {
        if (changedProducts == null || changedProducts.isEmpty()) {
            return;
        }
        List<Long> productIds = new ArrayList<>();
        for (Product product : changedProducts) {
            if (product != null && product.getId() != null && !productIds.contains(product.getId())) {
                productIds.add(product.getId());
            }
        }
        if (productIds.isEmpty()) {
            return;
        }
        Runnable syncAction = () -> {
            if (productEsService == null) {
                log.warn("ProductEsService未注入，跳过分类变更后的商品ES同步");
                return;
            }
            try {
                int batchSize = 500;
                for (int i = 0; i < productIds.size(); i += batchSize) {
                    List<Long> batchIds = productIds.subList(i, Math.min(i + batchSize, productIds.size()));
                    List<Product> freshProducts = productMapper.selectBatchIds(batchIds);
                    if (freshProducts == null || freshProducts.isEmpty()) {
                        continue;
                    }
                    productEsService.syncProducts(freshProducts);
                }
                productEsService.refreshProductIndex();
            } catch (Exception e) {
                log.error("分类变更后同步商品到ES失败（不影响分类变更本身）, count={}",
                        productIds.size(), e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    syncAction.run();
                }
            });
        } else {
            syncAction.run();
        }
    }

    /**
     * ES 文档转实体
     */
    private ProductCategory convertCategoryDocToEntity(com.example.ht.product.document.ProductCategoryDocument doc) {
        ProductCategory entity = new ProductCategory();
        entity.setId(doc.getId());
        entity.setUserId(doc.getUserId());
        entity.setParentId(doc.getParentId());
        entity.setCategoryName(doc.getCategoryName());
        entity.setCategoryIcon(doc.getCategoryIcon());
        entity.setSortOrder(doc.getSortOrder());
        entity.setLevel(doc.getLevel());
        entity.setStatus(doc.getStatus());
        entity.setCreateTime(doc.getCreateTime());
        entity.setUpdateTime(doc.getUpdateTime());
        return entity;
    }

    /**
     * 同步分类到ES
     */
    private void syncCategoryToEs(ProductCategory category) {
        if (categoryEsService == null) {
            log.warn("ProductCategoryEsService未注入，跳过ES同步");
            return;
        }

        // 检查是否启用分类 ES
        if (!elasticsearchConfig.isEnabled()) {
            log.debug("分类 ES 同步已禁用，跳过同步: categoryId={}", category.getId());
            return;
        }

        try {
            categoryEsService.syncCategories(Collections.singletonList(category));
            log.debug("分类同步到ES成功: id={}", category.getId());
        } catch (Exception e) {
            log.error("分类同步到ES失败: id={}", category.getId(), e);
        }
    }

    /**
     * 从ES中删除分类
     */
    private void deleteCategoryFromEs(Long categoryId) {
        if (categoryEsService == null) {
            log.warn("ProductCategoryEsService未注入，跳过ES删除");
            return;
        }

        // 检查是否启用分类 ES
        if (!elasticsearchConfig.isEnabled()) {
            log.debug("分类 ES 删除已禁用，跳过删除: categoryId={}", categoryId);
            return;
        }

        try {
            categoryEsService.deleteCategory(categoryId);
            log.debug("分类从ES删除成功: id={}", categoryId);
        } catch (Exception e) {
            log.error("分类从ES删除失败: id={}", categoryId, e);
        }
    }
}
