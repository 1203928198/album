package com.example.ht.product.service;

import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.exception.BusinessException;
import com.example.ht.feedback.FeedbackCatalogSearch;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.entity.Product;
import com.example.ht.user.mapper.UserFollowMapper;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.data.elasticsearch.core.*;
import org.springframework.data.elasticsearch.core.query.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ProductCatalogEsSearchTest {
    ElasticsearchOperations operations; ProductEsService products; UserFollowMapper follows; ElasticsearchConfig config; ProductCatalogEsSearch service;
    @BeforeEach void setup(){operations=mock(ElasticsearchOperations.class);products=mock(ProductEsService.class);follows=mock(UserFollowMapper.class);config=new ElasticsearchConfig();service=new ProductCatalogEsSearch(operations,config,products,follows);when(follows.selectFollowingIdsByFollowerId(9L)).thenReturn(Arrays.asList(7L));}
    @Test @SuppressWarnings("unchecked") void esOwnsFilteringExactTotalAndPagination() {
        SearchHits<ProductDocument> hits=mock(SearchHits.class);SearchHit<ProductDocument> hit=mock(SearchHit.class);ProductDocument doc=ProductDocument.builder().id(1L).build();Product row=new Product();row.setId(1L);
        when(hit.getContent()).thenReturn(doc);when(hits.getSearchHits()).thenReturn(Collections.singletonList(hit));when(hits.getTotalHits()).thenReturn(12345L);
        when(operations.search(any(Query.class),eq(ProductDocument.class))).thenReturn(hits);when(products.convertToProduct(doc)).thenReturn(row);
        Map<String,String> p=new HashMap<>();p.put("keyword","鞋子");p.put("minImages","0");p.put("hasVideo","false");p.put("page","2");p.put("size","10");
        ProductPageResult result=service.search(p,null,9L,true);assertEquals(12345,result.getTotal());assertEquals(1,result.getProducts().size());
        ArgumentCaptor<Query> capture=ArgumentCaptor.forClass(Query.class);verify(operations).search(capture.capture(),eq(ProductDocument.class));
        NativeSearchQuery query=(NativeSearchQuery)capture.getValue();String json=query.getQuery().toString();
        assertTrue(json.contains("galleryVideoCount")&&json.contains("viewerUserIds")&&json.contains("createUserId"));
        assertFalse(json.contains("feedback_media_count"));assertEquals(1,query.getPageable().getPageNumber());assertEquals(Boolean.TRUE,query.getTrackTotalHits());
    }
    @Test void esFailureNeverFallsBackToMysqlOrRunsAReadinessScan() {
        when(operations.search(any(Query.class),eq(ProductDocument.class))).thenThrow(new IllegalStateException("ES down"));
        assertEquals(503,assertThrows(BusinessException.class,()->service.search(Collections.emptyMap(),7L,9L,false)).getCode());
        verify(operations,never()).count(any(Query.class),eq(ProductDocument.class));
        verifyNoInteractions(products);
    }
    @Test void advancedSearchKeepsItsExplicitSortAndDoesNotAddPinnedPriority() {
        Map<String,String> params=new HashMap<>();params.put("searchMode","advanced");
        assertEquals("createTime",ProductCatalogEsSearch.sort(params).iterator().next().getProperty());
        params.put("sortField","name");params.put("sortDirection","asc");
        assertEquals(org.springframework.data.domain.Sort.Order.asc("catalogSortName"),ProductCatalogEsSearch.sort(params).iterator().next());
        params.put("sortField","update_time");params.put("sortDirection","desc");
        assertEquals(org.springframework.data.domain.Sort.Order.desc("updateTime"),ProductCatalogEsSearch.sort(params).iterator().next());
    }
    @Test @SuppressWarnings("unchecked") void emptyEsResultIsSuccessfulAndDoesNotTriggerAFallback() {
        SearchHits<ProductDocument> hits=mock(SearchHits.class);when(hits.getSearchHits()).thenReturn(Collections.emptyList());when(operations.search(any(Query.class),eq(ProductDocument.class))).thenReturn(hits);
        assertEquals(0,service.search(Collections.emptyMap(),7L,null,false).getTotal());verifyNoInteractions(products,follows);
    }
    @Test void anonymousVisibilityIsExplicitAndSelectedUsersRequireTheAcl() {
        String anon=ProductCatalogEsSearch.criteria(Collections.emptyMap(),Collections.singletonList(7L),null).toString();
        assertTrue(anon.contains("viewer")&&anon.contains("catalogVersion"));assertFalse(anon.contains("viewerUserIds"));
        String selected=ProductCatalogEsSearch.criteria(Collections.emptyMap(),Collections.singletonList(7L),9L).toString();
        assertTrue(selected.contains("viewerUserIds")&&selected.contains("minimum_should_match"));
    }
    @Test void invalidContentDatesAndScopeInputsFailBeforeQueryingEs() {
        for(Map<String,String> p:Arrays.asList(Collections.singletonMap("minImages","-1"),Collections.singletonMap("hasVideo","maybe"),Collections.singletonMap("startTime","bad"),Collections.singletonMap("categoryList","1 OR 1=1")))
            assertThrows(BusinessException.class,()->service.search(p,7L,9L,false));
        Map<String,String> bounds=new HashMap<>();bounds.put("minImages","3");bounds.put("maxImages","1");assertThrows(BusinessException.class,()->service.search(bounds,7L,9L,false));verifyNoInteractions(operations);
    }
    @Test void pinnedHttpAdapterUsesTheSameEsSearchAndPreservesFilters() {
        ProductCatalogEsSearch engine=mock(ProductCatalogEsSearch.class);ProductService products=mock(ProductService.class);FeedbackCatalogSearch adapter=new FeedbackCatalogSearch(engine,products);
        MockHttpServletRequest request=new MockHttpServletRequest("GET","/product/user/7/pinned");request.addParameter("minImages","0");request.addParameter("excludePinned","true");
        when(engine.search(anyMap(),eq(7L),eq(9L),eq(false))).thenReturn(new ProductPageResult(1,20,0L,Collections.emptyList()));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {adapter.requested(7L,9L,false);ArgumentCaptor<Map> p=ArgumentCaptor.forClass(Map.class);verify(engine).search(p.capture(),eq(7L),eq(9L),eq(false));assertEquals("true",p.getValue().get("pinnedOnly"));assertEquals("0",p.getValue().get("minImages"));assertFalse(p.getValue().containsKey("excludePinned"));}
        finally {RequestContextHolder.resetRequestAttributes();}
    }
}
