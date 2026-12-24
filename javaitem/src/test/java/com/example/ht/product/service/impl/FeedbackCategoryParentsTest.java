package com.example.ht.product.service.impl;

import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.product.document.ProductCategoryDocument;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.repository.ProductCategoryEsRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.elasticsearch.core.*;
import org.springframework.data.elasticsearch.core.query.NativeSearchQuery;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FeedbackCategoryParentsTest {
    @Test void conversionWritesAllParentsAndKeepsLegacyPrimaryAndOtherFields() {
        ProductCategoryEsServiceImpl service=new ProductCategoryEsServiceImpl(mock(ProductCategoryEsRepository.class),new ElasticsearchConfig(),mock(ElasticsearchOperations.class));
        ProductCategory category=new ProductCategory();category.setId(1L);category.setUserId(7L);category.setParentId(10L);category.setParentIds("10,20,20,bad,-1");category.setCategoryIcon("images/a.png");category.setCategoryName("分类");category.setStatus(1);
        ProductCategoryDocument document=ReflectionTestUtils.invokeMethod(service,"convertToDocument",category);
        assertEquals(Arrays.asList(10L,20L),document.getParentIds());assertEquals(10L,document.getParentId());assertEquals(category.getCategoryIcon(),document.getCategoryIcon());assertEquals(7L,document.getUserId());
    }
    @Test void parentPredicateUsesNewArrayAndFallsBackOnlyWhenArrayIsMissing() {
        String query=ProductCategoryEsServiceImpl.parentQuery(20L).toString();assertTrue(query.contains("parentIds"));assertTrue(query.contains("parentId"));assertTrue(query.contains("must_not"));assertTrue(query.contains("exists"));assertTrue(query.contains("minimum_should_match"));
    }
    @Test @SuppressWarnings("unchecked") void childLookupFiltersOwnerStatusAndLevelAndAggregationIsSingleRequest() {
        ElasticsearchOperations operations=mock(ElasticsearchOperations.class);SearchHits<ProductCategoryDocument> hits=mock(SearchHits.class);when(hits.getSearchHits()).thenReturn(Collections.emptyList());when(operations.search(any(NativeSearchQuery.class),eq(ProductCategoryDocument.class))).thenReturn(hits);
        ProductCategoryEsServiceImpl service=new ProductCategoryEsServiceImpl(mock(ProductCategoryEsRepository.class),new ElasticsearchConfig(),operations);
        assertTrue(service.getSubCategories(7L,20L).isEmpty());ArgumentCaptor<NativeSearchQuery> query=ArgumentCaptor.forClass(NativeSearchQuery.class);verify(operations).search(query.capture(),eq(ProductCategoryDocument.class));String raw=query.getValue().getQuery().toString();assertTrue(raw.contains("userId"));assertTrue(raw.contains("status"));assertTrue(raw.contains("level"));assertTrue(raw.contains("parentIds"));
        clearInvocations(operations);service.countChildrenByParentIds(7L,Arrays.asList(10L,20L));verify(operations,times(1)).search(query.capture(),eq(ProductCategoryDocument.class));assertTrue(query.getValue().getAggregations().get(0).toString().contains("filters"));
    }
}
