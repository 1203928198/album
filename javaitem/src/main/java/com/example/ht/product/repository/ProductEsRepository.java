package com.example.ht.product.repository;

import com.example.ht.product.document.ProductDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;

/**
 * 商品 Elasticsearch Repository
 */
@Repository
public interface ProductEsRepository extends ElasticsearchRepository<ProductDocument, Long> {

    /**
     * 根据分类ID和用户ID查询商品
     */
    Page<ProductDocument> findByCreateUserIdAndCategoryIdAndDeletedAndStatus(
            Long createUserId,
            Long categoryId,
            Integer deleted,
            Integer status,
            Pageable pageable
    );

    /**
     * 根据分类ID、用户ID和关键词查询商品（搜索名称和描述）
     */
    Page<ProductDocument> findByCreateUserIdAndCategoryIdAndDeletedAndStatusAndNameContainingOrDescriptionContaining(
            Long createUserId,
            Long categoryId,
            Integer deleted,
            Integer status,
            String nameKeyword,
            String descriptionKeyword,
            Pageable pageable
    );

    /**
     * 根据多分类ID（模糊匹配）和用户ID查询商品
     * categoryIds 字段格式如: "1,2,3" 使用 FIND_IN_SET 类似的模糊匹配
     */
    Page<ProductDocument> findByCreateUserIdAndCategoryIdsContainingAndDeletedAndStatus(
            Long createUserId,
            String categoryId,
            Integer deleted,
            Integer status,
            Pageable pageable
    );

    /**
     * 根据多分类ID（模糊匹配）、用户ID和关键词查询商品
     */
    Page<ProductDocument> findByCreateUserIdAndCategoryIdsContainingAndDeletedAndStatusAndNameContainingOrDescriptionContaining(
            Long createUserId,
            String categoryId,
            Integer deleted,
            Integer status,
            String nameKeyword,
            String descriptionKeyword,
            Pageable pageable
    );
}
