package com.example.ht.product.repository;

import com.example.ht.product.document.ProductCategoryDocument;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 商品分类 ES 仓库
 */
@Repository
public interface ProductCategoryEsRepository extends ElasticsearchRepository<ProductCategoryDocument, Long> {

    /**
     * 根据用户ID和级别查询分类
     */
    List<ProductCategoryDocument> findByUserIdAndLevelOrderBySortOrderAsc(Long userId, Integer level);

    /**
     * 根据用户ID和级别和状态查询分类
     */
    List<ProductCategoryDocument> findByUserIdAndLevelAndStatusOrderBySortOrderAsc(Long userId, Integer level, Integer status);

    /**
     * 根据用户ID查询所有分类
     */
    List<ProductCategoryDocument> findByUserIdOrderBySortOrderAsc(Long userId);

    /**
     * 根据用户ID和父分类ID查询子分类
     */
    List<ProductCategoryDocument> findByUserIdAndParentIdOrderBySortOrderAsc(Long userId, Long parentId);

    /**
     * 根据用户ID和父分类ID和状态查询子分类
     */
    List<ProductCategoryDocument> findByUserIdAndParentIdAndStatusOrderBySortOrderAsc(Long userId, Long parentId, Integer status);
}
