package com.example.ht.product.service;

import com.example.ht.product.dto.CategoryWithChildrenCountVO;
import com.example.ht.product.dto.ProductCategoryDTO;
import com.example.ht.product.entity.ProductCategory;

import java.util.List;
import java.util.Map;

public interface ProductCategoryService {

    /** Reorder a complete category level owned by the current user. */
    boolean reorderCategories(Long userId, Integer level, List<Long> categoryIds);

    /**
     * 获取分类树形结构
     */
    List<ProductCategory> getCategoryTree(Long userId);

    /**
     * 添加分类
     */
    Long addCategory(ProductCategoryDTO dto, Long userId);

    /**
     * 更新分类
     */
    boolean updateCategory(Long id, ProductCategoryDTO dto, Long userId);

    /**
     * 删除分类
     */
    boolean deleteCategory(Long id, Long userId);

    /**
     * 根据ID查询分类
     */
    ProductCategory getCategoryById(Long id);

    /**
     * 按ID列表批量查询分类（不限制用户ID）
     */
    List<ProductCategory> getCategoriesByIds(List<Long> ids);

    /**
     * 查询用户的所有分类
     */
    List<ProductCategory> getUserCategories(Long userId);

    /**
     * 获取一级分类及其二级分类数量
     */
    List<CategoryWithChildrenCountVO> getLevel1CategoriesWithChildrenCount(Long userId);

    /**
     * 查询子分类
     */
    List<ProductCategory> getSubCategories(Long parentId, Long userId);

    /**
     * 分页获取可关联的二级分类。
     *
     * <p>单店二级分类可能上千条，一次全量返回会把整表数据压在网络上，
     * 这里按 offset/limit 分页，keyword 非空时按名称模糊过滤。</p>
     *
     * @return list 当前页数据；hasMore 是否还有下一页
     */
    Map<String, Object> getAvailableSecondaryCategories(Long userId, String keyword, Integer offset, Integer limit);

    /**
     * 检查分类下是否有子分类
     */
    boolean hasChildren(Long categoryId);

    /**
     * 检查二级分类是否被商品绑定
     */
    boolean isCategoryBoundToProduct(Long categoryId, Long userId);


    /**
     * 根据ID查询分类详情
     *
     * @param withProducts 是否一并返回关联商品（false 时只回库取分类本身，不查 ES）
     */
    ProductCategory getCategoryDetailById(Long id, boolean withProducts);

    /**
     * 分页查询分类关联商品
     */
    Map<String, Object> getCategoryProductsById(Long id, Integer page, Integer size, String keyword);

    /**
     * 根据级别查询分类
     */
    List<ProductCategory> getCategoriesByLevel(Long userId, Integer level);

    /**
     * 验证分类级别和父ID的合法性
     */
    void validateCategoryLevel(Long parentId, Integer level);

    List<ProductCategory> getLevel2Categories(Long userId);
}
