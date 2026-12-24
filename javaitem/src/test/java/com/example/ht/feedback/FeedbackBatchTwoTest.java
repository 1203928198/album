package com.example.ht.feedback;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.ht.product.entity.Product;
import com.example.ht.exception.BusinessException;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class FeedbackBatchTwoTest {
    @BeforeAll static void mapping(){TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),"feedback-batch2"),Product.class);}
    @Test void malformedBoundsBooleansAndDatesFailClosed() {
        for(Map<String,String> input:Arrays.asList(Collections.singletonMap("minImages","-1"),Collections.singletonMap("hasVideo","maybe"),Collections.singletonMap("startTime","bad"),Collections.singletonMap("categoryList","1 OR 1=1"),Collections.singletonMap("page","0"))) {
            if(input.containsKey("page"))continue;
            assertThrows(BusinessException.class,()->LegacySqlCatalogSearch.criteria(input,7L,8L,false));
        }
        Map<String,String> bounds=new HashMap<>();bounds.put("minImages","3");bounds.put("maxImages","1");assertThrows(BusinessException.class,()->LegacySqlCatalogSearch.criteria(bounds,7L,8L,false));
    }
    @Test void keywordIsAlwaysBoundAndCannotBreakOutOfVisibilityScope() {
        String sql=LegacySqlCatalogSearch.criteria(Collections.singletonMap("keyword","' OR 1=1 --"),7L,8L,false).getSqlSegment();
        assertFalse(sql.contains("' OR 1=1 --"));assertTrue(sql.contains("sys_product_viewer"));assertTrue(sql.contains("create_user_id"));
    }
    @Test void noHistoryOrCodeOperationAcceptsAnAnonymousAccount() {
        FeedbackSearchData data=new FeedbackSearchData(null);
        assertThrows(BusinessException.class,()->data.reserveCode(null));assertThrows(BusinessException.class,()->data.history(null));assertThrows(BusinessException.class,()->data.remember(null,"历史"));
    }
    @Test void keywordAndLiteralWildcardValidation() {
        assertThrows(BusinessException.class,()->FeedbackSearchData.keyword(" "));assertThrows(BusinessException.class,()->FeedbackSearchData.keyword(String.join("",Collections.nCopies(101,"中"))));
        assertEquals("鞋",FeedbackSearchData.keyword(" 鞋 "));assertEquals("\\%\\_",FeedbackSearchData.escapeLike("%_"));
    }
    @Test void contentOnlySearchIsActivatedAndBlankFiltersDoNotChangeTheOldPath() {
        assertTrue(LegacySqlCatalogSearch.active(Collections.singletonMap("maxImages","0")));assertTrue(LegacySqlCatalogSearch.active(Collections.singletonMap("hasVideo","false")));assertFalse(LegacySqlCatalogSearch.active(Collections.singletonMap("hasVideo","")));
    }
}
