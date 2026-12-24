package com.example.ht.feedback;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.dto.ProductSearchQueryDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductPriceService;
import com.example.ht.product.service.impl.ProductServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Constructor;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SearchKeywordCollationTest {
    @BeforeAll static void mapping() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "search-collation"), Product.class);
    }

    @Test void ordinaryUnicodeKeywordsNeverCompareAgainstTheAsciiCodeColumn() {
        for (String keyword : Arrays.asList("鞋子", "鞋子👟", "café", "中文S0123456789A", "S0123456789中", "' OR 1=1 --", "SKU-1", "%_")) {
            LambdaQueryWrapper<Product> query = LegacySqlCatalogSearch.criteria(Collections.singletonMap("keyword", keyword), null, 9L, true);
            String sql = query.getSqlSegment();
            assertFalse(sql.contains("sys_product_search_code"), keyword);
            assertTrue(sql.contains("name LIKE") && sql.contains("description LIKE") && sql.contains("product_code LIKE") && sql.contains("barcode LIKE"));
            assertTrue(sql.contains("user_follow") && sql.contains("sys_product_viewer"));
            assertFalse(sql.contains(keyword));
        }
    }

    @Test void validCodesStillUseAnExactBoundLookupWithVisibilityAndScope() {
        LambdaQueryWrapper<Product> query = LegacySqlCatalogSearch.criteria(Collections.singletonMap("keyword", " s0123456789a "), 7L, 9L, true);
        String sql = query.getSqlSegment();
        assertTrue(sql.contains("sys_product_search_code") && sql.contains("c.state=1"));
        assertFalse(sql.contains("S0123456789A") || sql.contains("name LIKE"));
        assertTrue(query.getParamNameValuePairs().containsValue("S0123456789A"));
        assertTrue(sql.contains("user_follow") && sql.contains("sys_product_viewer"));
    }

    @Test void codeRecognitionMatchesTheServerGeneratedFormat() {
        assertEquals("S0123456789A", FeedbackSearchData.normalizedSearchCode(" s0123456789a "));
        for (String invalid : Arrays.asList("", "鞋子", "S0123456789", "S0123456789AB", "S0123456789G", "Ｓ0123456789A"))
            assertNull(FeedbackSearchData.normalizedSearchCode(invalid), invalid);
        assertNull(FeedbackSearchData.normalizedSearchCode(null));
    }

    @Test @SuppressWarnings("unchecked")
    void alternateProductSearchDelegatesToEsWithoutProductSql() throws Exception {
        ProductMapper mapper = mock(ProductMapper.class);
        com.example.ht.product.service.ProductCatalogEsSearch engine=mock(com.example.ht.product.service.ProductCatalogEsSearch.class);
        when(engine.search(anyMap(),isNull(),eq(9L),eq(false))).thenReturn(new com.example.ht.product.dto.ProductPageResult(1,20,0L,Collections.emptyList()));
        Constructor<?> constructor=Arrays.stream(ProductServiceImpl.class.getDeclaredConstructors()).max(Comparator.comparingInt(Constructor::getParameterCount)).get();
        Object[] args=new Object[constructor.getParameterCount()];
        for(int i=0;i<args.length;i++) {Class<?> type=constructor.getParameterTypes()[i];if(type==ProductMapper.class)args[i]=mapper;if(type==ProductPriceService.class)args[i]=mock(ProductPriceService.class);}
        ProductServiceImpl service=(ProductServiceImpl)constructor.newInstance(args);ReflectionTestUtils.setField(service,"catalogEsSearch",engine);
        ProductSearchQueryDTO query=new ProductSearchQueryDTO();query.setKeyword("鞋子");query.setMinImages(0);service.searchProducts(query,9L);
        org.mockito.ArgumentCaptor<Map> request=org.mockito.ArgumentCaptor.forClass(Map.class);verify(engine).search(request.capture(),isNull(),eq(9L),eq(false));
        assertEquals("鞋子",request.getValue().get("keyword"));assertEquals("0",request.getValue().get("minImages"));verifyNoInteractions(mapper);
    }
}
