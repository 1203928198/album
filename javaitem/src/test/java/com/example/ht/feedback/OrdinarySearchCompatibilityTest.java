package com.example.ht.feedback;

import com.example.ht.common.Result;
import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.product.controller.ProductController;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.entity.Product;
import com.example.ht.product.service.ProductCatalogEsSearch;
import com.example.ht.product.service.ProductService;
import com.example.ht.product.service.impl.ProductEsServiceImpl;
import com.example.ht.util.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.NativeSearchQuery;
import org.springframework.data.elasticsearch.core.query.Query;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrdinarySearchCompatibilityTest {
    private final ProductCatalogEsSearch catalog = mock(ProductCatalogEsSearch.class);
    private final ProductService products = mock(ProductService.class);
    private final FeedbackCatalogSearch adapter = new FeedbackCatalogSearch(catalog, products);

    @AfterEach void clearRequest() { RequestContextHolder.resetRequestAttributes(); }

    @Test void ordinaryKeywordsDoNotInterceptExistingListShopOrPinnedQueries() {
        for (String path : Arrays.asList("/api/product/list", "/product/my", "/product/user/7",
                "/product/userLite/7", "/product/user/7/pinned", "/public/shop/example/products")) {
            for (String keyword : Arrays.asList("鞋", "鞋子", "SKU-1", "BAR-5", "sneaker", "")) {
                MockHttpServletRequest request = request(path, keyword);
                request.addParameter("page", "2");
                request.addParameter("sortType", "price");
                request.addParameter("sourceList", "7");
                request.addParameter("categoryList", "8");
                assertNull(adapter.requested(7L, 9L, false), path + ": " + keyword);
            }
        }
        verifyNoInteractions(catalog, products);
    }

    @Test void emptyNewFilterParametersDoNotChangeOrdinarySearchRouting() {
        MockHttpServletRequest request = request("/product/list", "鞋");
        for (String key : Arrays.asList("hasVideo", "minImages", "maxImages", "hasPriceText", "textOnly")) {
            request.addParameter(key, "");
        }
        assertNull(adapter.requested(null, 9L, true));
        Map<String, String> params = new HashMap<>();
        params.put("keyword", "鞋");
        params.put("hasVideo", null);
        assertFalse(FeedbackCatalogSearch.active(params));
        verifyNoInteractions(catalog, products);
    }

    @Test void explicitContentFiltersStillUseNewProjectionIncludingFalseAndZero() {
        for (String[] filter : new String[][]{{"hasVideo", "false"}, {"hasVideo", "true"},
                {"minImages", "0"}, {"maxImages", "0"}, {"hasPriceText", "false"}, {"textOnly", "true"}}) {
            MockHttpServletRequest request = request("/product/list", "鞋");
            request.addParameter(filter[0], filter[1]);
            ProductPageResult expected = new ProductPageResult(1, 10, 0L, Collections.emptyList());
            when(catalog.search(anyMap(), isNull(), eq(9L), eq(true))).thenReturn(expected);
            assertSame(expected, adapter.requested(null, 9L, true));
            @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> capture = ArgumentCaptor.forClass(Map.class);
            verify(catalog).search(capture.capture(), isNull(), eq(9L), eq(true));
            assertEquals("鞋", capture.getValue().get("keyword"));
            assertEquals(filter[1], capture.getValue().get(filter[0]));
            verify(products).prepareFeedbackSearchResults(expected.getProducts(), 9L);
            clearInvocations(catalog, products);
        }
    }

    @Test void generatedSearchCodesKeepTheirExactSearchPath() {
        request("/product/list", " s0123456789a ");
        ProductPageResult expected = new ProductPageResult(1, 10, 0L, Collections.emptyList());
        when(catalog.search(anyMap(), isNull(), eq(9L), eq(true))).thenReturn(expected);
        assertSame(expected, adapter.requested(null, 9L, true));
        verify(catalog).search(anyMap(), isNull(), eq(9L), eq(true));
    }

    @Test void actualListControllerReturnsExistingSearchResultWithOriginalArguments() {
        MockHttpServletRequest request = request("/product/list", "鞋");
        request.addHeader("Authorization", "Bearer test-token");
        JwtUtil jwt = mock(JwtUtil.class);
        when(jwt.getUserIdFromToken("test-token")).thenReturn("9");
        ProductController controller = controller(jwt);
        Product legacy = new Product(); legacy.setId(123L);
        ProductPageResult expected = new ProductPageResult(2, 10, 1L, Collections.singletonList(legacy));
        when(products.getProductslistWithEs(2, 10, 9L, "鞋", "price", false,
                "2026-10-01", "2026-10-31", "7", "8", true)).thenReturn(expected);
        Result<ProductPageResult> result = controller.getlistProducts(request, 2, 10, "鞋", "price", false,
                "2026-10-01", "2026-10-31", "7", "8", true);
        assertTrue(result.getSuccess());
        assertSame(expected, result.getData());
        verify(products).getProductslistWithEs(2, 10, 9L, "鞋", "price", false,
                "2026-10-01", "2026-10-31", "7", "8", true);
        verifyNoInteractions(catalog);
    }

    @Test void actualListControllerKeepsMediaFiltersOutOfExistingSearchPath() {
        MockHttpServletRequest request = request("/product/list", "鞋");
        request.addHeader("Authorization", "Bearer test-token"); request.addParameter("minImages", "1");
        JwtUtil jwt = mock(JwtUtil.class);
        when(jwt.getUserIdFromToken("test-token")).thenReturn("9");
        ProductPageResult expected = new ProductPageResult(1, 10, 0L, Collections.emptyList());
        when(catalog.search(anyMap(), isNull(), eq(9L), eq(true))).thenReturn(expected);
        assertSame(expected, controller(jwt).getlistProducts(request, 1, 10, "鞋", "comprehensive", true,
                "", "", "", "", true).getData());
        verify(products, never()).getProductslistWithEs(anyInt(), anyInt(), anyLong(), anyString(),
                anyString(), anyBoolean(), anyString(), anyString(), anyString(), anyString(), anyBoolean());
    }

    @Test @SuppressWarnings("unchecked") void existingEsQueryUsesOldFieldsAndAcceptsDocumentWithoutProjection() {
        ElasticsearchOperations operations = mock(ElasticsearchOperations.class);
        ProductEsServiceImpl es = new ProductEsServiceImpl(null, operations, new ElasticsearchConfig(),
                null, null, null, null, null);
        ProductDocument legacy = ProductDocument.builder().id(123L).createUserId(7L).name("鞋")
                .status(1).deleted(0).build();
        assertNull(legacy.getCatalogVersion()); assertNull(legacy.getCatalogName());
        SearchHit<ProductDocument> hit = mock(SearchHit.class); when(hit.getContent()).thenReturn(legacy);
        SearchHits<ProductDocument> hits = mock(SearchHits.class);
        when(hits.getSearchHits()).thenReturn(Collections.singletonList(hit)); when(hits.getTotalHits()).thenReturn(1L);
        when(operations.search(any(Query.class), eq(ProductDocument.class))).thenReturn(hits);
        Page<ProductDocument> result = es.searchProductsList(Collections.singletonList(7L), "鞋", "price", false,
                "", "", Collections.emptyList(), Collections.emptyList(), 1, 10);
        assertEquals(1, result.getTotalElements()); assertSame(legacy, result.getContent().get(0));
        ArgumentCaptor<Query> capture = ArgumentCaptor.forClass(Query.class);
        verify(operations).search(capture.capture(), eq(ProductDocument.class));
        NativeSearchQuery query = (NativeSearchQuery) capture.getValue();
        String dsl = query.getQuery().toString();
        for (String field : Arrays.asList("name", "description", "productCode", "barcode", "createUserId", "status", "deleted"))
            assertTrue(dsl.contains("\"" + field + "\""), field);
        assertFalse(dsl.contains("catalog")); assertFalse(dsl.contains("galleryImageCount"));
        assertEquals(org.springframework.data.domain.Sort.Order.desc("priceNum"), query.getPageable().getSort().getOrderFor("priceNum"));
    }

    private ProductController controller(JwtUtil jwt) {
        ProductController controller = new ProductController(null, products, null, jwt, null, null, null,
                null, new ElasticsearchConfig(), null, null);
        ReflectionTestUtils.setField(controller, "feedbackCatalogSearch", adapter);
        return controller;
    }

    private MockHttpServletRequest request(String path, String keyword) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.addParameter("keyword", keyword);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }
}
