package com.example.ht.feedback;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.*;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductService;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.exception.BusinessException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Never connects to the application datasource; only the opt-in disposable local schema. */
@EnabledIfSystemProperty(named="feedback.batch2.jdbc",matches="jdbc:mysql://127\\.0\\.0\\.1:33079/codex_feedback_batch2")
class FeedbackBatchTwoMysqlTest {
    static JdbcTemplate jdbc;static TransactionTemplate tx;static FeedbackSearchData data;static ProductMapper mapper;static LegacySqlCatalogSearch catalog;
    @BeforeAll static void setup() throws Exception {
        DriverManagerDataSource ds=new DriverManagerDataSource(System.getProperty("feedback.batch2.jdbc"),"root","");ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        jdbc=new JdbcTemplate(ds);tx=new TransactionTemplate(new DataSourceTransactionManager(ds));data=new FeedbackSearchData(jdbc);
        MybatisConfiguration conf=new MybatisConfiguration();conf.setMapUnderscoreToCamelCase(true);conf.addMapper(ProductMapper.class);
        MybatisPlusInterceptor plugins=new MybatisPlusInterceptor();plugins.addInnerInterceptor(new PaginationInnerInterceptor());conf.addInterceptor(plugins);
        MybatisSqlSessionFactoryBean bean=new MybatisSqlSessionFactoryBean();bean.setDataSource(ds);bean.setConfiguration(conf);
        mapper=new SqlSessionTemplate(Objects.requireNonNull(bean.getObject())).getMapper(ProductMapper.class);
        // Mirror the entity's persisted columns, avoiding any dependency on live schema/data.
        TableInfo info=TableInfoHelper.getTableInfo(Product.class);List<String> fields=new ArrayList<>();fields.add("id BIGINT PRIMARY KEY");
        for(TableFieldInfo field:info.getFieldList()) {
            Class<?> type=field.getPropertyType();String sqlType=type==LocalDateTime.class?"DATETIME":Number.class.isAssignableFrom(type)?"DECIMAL(24,6)":type==Boolean.class?"INT":"LONGTEXT";
            fields.add("`"+field.getColumn()+"` "+sqlType+(field.getColumn().equals("deleted")?" DEFAULT 0":""));
        }
        jdbc.execute("CREATE TABLE IF NOT EXISTS sys_product("+String.join(",",fields)+")");
        jdbc.execute("CREATE TABLE IF NOT EXISTS sys_product_source_user(product_id BIGINT PRIMARY KEY,user_id BIGINT,source_user_id LONGTEXT)");
        catalog=new LegacySqlCatalogSearch(mapper,mock(ProductService.class));
    }
    @BeforeEach void clearFixtures() {
        for(String table:Arrays.asList("sys_product_search_code","sys_user_search_history","sys_search_user_lock","sys_product_viewer","sys_product_source_user","sys_product","sys_user","sys_doc","user_follow","order_info","customer_tag_member","customer_tag"))jdbc.update("DELETE FROM "+table);
    }
    private void user(long id,String name) {jdbc.update("INSERT INTO sys_user(id,username,nickname,status,deleted) VALUES(?,?,?,1,0)",id,"user"+id,name);}
    private void product(long id,long owner,String name,String images,String description,String viewer) {
        jdbc.update("INSERT INTO sys_product(id,create_user_id,name,image_list,description,viewer,status,deleted,is_pinned,create_time,update_time,product_code,barcode) VALUES(?,?,?,?,?,?,1,0,0,NOW(),NOW(),?,?)",id,owner,name,images,description,viewer,"SKU-"+id,"BAR-"+id);
    }
    private String reserve(long user){return tx.execute(s->data.reserveCode(user));}
    private void bind(long product,long user,String code){tx.execute(s->{data.bindCode(product,user,code);return null;});}
    @Test void codesAreUniqueOwnedPersistentAndCannotBeStolenOrReused() {
        String code=reserve(7),other=reserve(8);assertNotEquals(code,other);assertTrue(code.matches("S[A-F0-9]{11}"));
        assertThrows(BusinessException.class,()->bind(1,8,code));bind(1,7,code);assertEquals(code,data.codeFor(1L));bind(1,7,code);
        assertThrows(BusinessException.class,()->bind(2,7,code));String replacement=reserve(7);bind(1,7,replacement);
        assertEquals(replacement,data.codeFor(1L));assertThrows(BusinessException.class,()->bind(2,7,code));
    }
    @Test void codeBindingRollsBackWithTheProductWrite() {
        String code=reserve(7);
        assertThrows(IllegalStateException.class,()->tx.execute(s->{data.bindCode(1L,7L,code);throw new IllegalStateException("product save failed");}));
        assertNull(data.codeFor(1L));bind(1,7,code);assertEquals(code,data.codeFor(1L));
    }
    @Test void expiredReservationCannotBeBoundAndConcurrentReservationsRemainDistinct() throws Exception {
        String expired=reserve(7);jdbc.update("UPDATE sys_product_search_code SET reserved_at=DATE_SUB(NOW(),INTERVAL 2 DAY) WHERE code=?",expired);
        assertThrows(BusinessException.class,()->bind(1,7,expired));
        ExecutorService pool=Executors.newFixedThreadPool(4);
        try {List<Future<String>> calls=new ArrayList<>();for(int i=0;i<12;i++)calls.add(pool.submit(()->reserve(7)));Set<String> all=new HashSet<>();for(Future<String> call:calls)all.add(call.get(15,TimeUnit.SECONDS));assertEquals(12,all.size());}
        finally{pool.shutdownNow();}
    }
    @Test void historyDeduplicatesBoundsAndDeletesOnlyTheCurrentAccount() {
        for(int i=0;i<24;i++){final int n=i;tx.execute(s->data.remember(7L,"词"+n));}
        assertEquals(20,data.history(7L).size());assertFalse(data.history(7L).contains("词0"));tx.execute(s->data.remember(7L," 词10 "));
        assertEquals("词10",data.history(7L).get(0));tx.execute(s->data.remember(8L,"词10"));
        tx.execute(s->data.removeHistory(7L,"词10",false));assertFalse(data.history(7L).contains("词10"));assertEquals(Collections.singletonList("词10"),data.history(8L));
        tx.execute(s->data.removeHistory(7L,null,true));assertTrue(data.history(7L).isEmpty());assertEquals(1,data.history(8L).size());
    }
    @Test void concurrentHistoryMutationsKeepTheLimit() throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(4);
        try {List<Future<?>> calls=new ArrayList<>();for(int i=0;i<28;i++){final int n=i;calls.add(pool.submit(()->tx.execute(s->data.remember(7L,"并发"+n))));}for(Future<?> call:calls)call.get(20,TimeUnit.SECONDS);assertEquals(20,data.history(7L).size());}
        finally{pool.shutdownNow();}
    }
    @Test void mediaFunctionHandlesLegacyUrlsObjectsMimeMetadataAndEmptyItems() {
        jdbc.update("INSERT INTO sys_doc(id,mime_type) VALUES(91,'video/mp4'),(92,'image/png')");
        String raw="[\"a.jpg\",\"b.MP4?token=x\",{\"fileUrl\":\"opaque\",\"type\":\"video\"},\"\",null]";
        assertEquals(1,jdbc.queryForObject("SELECT feedback_media_count(?,NULL,0)",Integer.class,raw));
        assertEquals(2,jdbc.queryForObject("SELECT feedback_media_count(?,NULL,1)",Integer.class,raw));
        assertEquals(1,jdbc.queryForObject("SELECT feedback_media_count('[\"opaque\",\"opaque2\"]','[91,92]',1)",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT feedback_media_count('[]',NULL,0)",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT feedback_media_count('old.jpg',NULL,0)",Integer.class));
    }
    @Test void combinedMediaFiltersAndPermissionsApplyBeforeCountingAndPagination() {
        for(int i=1;i<=5;i++)product(i,7,"商品","[\"a.jpg\",\"b.mp4\"]","售价￥25","0");
        product(6,7,"私密","[\"a.jpg\",\"b.mp4\"]","￥25","1");product(7,8,"越店","[\"a.jpg\",\"b.mp4\"]","￥25","0");
        Map<String,String> query=new HashMap<>();query.put("hasVideo","true");query.put("minImages","1");query.put("maxImages","1");query.put("hasPriceText","true");query.put("size","2");
        ProductPageResult first=catalog.search(query,7L,9L,false);assertEquals(5,first.getTotal());assertEquals(2,first.getProducts().size());
        query.put("page","3");ProductPageResult last=catalog.search(query,7L,9L,false);assertEquals(5,last.getTotal());assertEquals(1,last.getProducts().size());
    }
    @Test void codeSkuBarcodeCategoryAndDateWorkInShopAndFollowedScopes() {
        product(1,7,"无标题命中","[]","描述","2");product(2,8,"另一店","[]","描述","0");jdbc.update("INSERT INTO sys_product_viewer(product_id,user_id) VALUES(1,9)");
        jdbc.update("INSERT INTO user_follow(follower_id,following_id,status) VALUES(9,7,1)");
        jdbc.update("UPDATE sys_product SET category_list='[{\"id\":\"15\"}]' WHERE id=1");
        String code=reserve(7);bind(1,7,code);
        assertEquals(1,catalog.search(Collections.singletonMap("keyword",code),7L,9L,false).getTotal());
        assertEquals(0,catalog.search(Collections.singletonMap("keyword",code),7L,null,false).getTotal());
        Map<String,String> query=new HashMap<>();query.put("keyword","BAR-1");query.put("categoryList","15");query.put("startTime",java.time.LocalDate.now().toString());
        assertEquals(1,catalog.search(query,null,9L,true).getTotal());query.put("keyword","SKU-2");assertEquals(0,catalog.search(query,null,9L,true).getTotal());
        jdbc.update("DELETE FROM sys_product_viewer WHERE product_id=1");query.put("keyword",code);assertEquals(0,catalog.search(query,null,9L,true).getTotal());
    }
    @Test void pureTextAndNoVideoAreDistinctAndZeroImageBoundIsSupported() {
        product(1,7,"文案","[]","文字","0");product(2,7,"空","[]","","0");product(3,7,"视频","[\"x.mp4\"]","文字","0");
        assertEquals(1,catalog.search(Collections.singletonMap("textOnly","true"),7L,null,false).getTotal());
        assertEquals(3,catalog.search(Collections.singletonMap("maxImages","0"),7L,null,false).getTotal());
        assertEquals(2,catalog.search(Collections.singletonMap("hasVideo","false"),7L,null,false).getTotal());
    }
    @Test void pureTextExcludesDetailImagesAndLegacyCoverOnlyProducts() {
        product(1,7,"纯文案","[]","文字","0");product(2,7,"详情图","[]","文字","0");product(3,7,"历史封面","[]","文字","0");
        jdbc.update("UPDATE sys_product SET detail_list='[\"detail.jpg\"]' WHERE id=2");jdbc.update("UPDATE sys_product SET main_image='cover.jpg' WHERE id=3");
        assertEquals(1,catalog.search(Collections.singletonMap("textOnly","true"),7L,null,false).getTotal());
        assertEquals(1,catalog.search(Collections.singletonMap("minImages","1"),7L,null,false).getTotal());
    }
    @Test void textPriceFilteringRecognizesCurrencyAndExplicitPriceLabels() {
        product(1,7,"货号","[]","型号123 尺码40","0");product(2,7,"价格","[]","批发价：80","0");product(3,7,"币符","[]","￥99.5","0");
        assertEquals(2,catalog.search(Collections.singletonMap("hasPriceText","true"),7L,null,false).getTotal());
        assertEquals(1,catalog.search(Collections.singletonMap("hasPriceText","false"),7L,null,false).getTotal());
    }
    @Test void sourceUserAndLiteralWildcardConditionsDoNotGetLost() {
        product(1,7,"100%棉","[]","文字","0");product(2,7,"100棉","[]","文字","0");
        jdbc.update("INSERT INTO sys_product_source_user(product_id,user_id,source_user_id) VALUES(1,7,'[{\"id\":8}]')");
        Map<String,String> query=new HashMap<>();query.put("keyword","%");query.put("sourceUserId","[8]");
        assertEquals(1,catalog.search(query,7L,null,false).getTotal());query.put("sourceUserId","9");assertEquals(0,catalog.search(query,7L,null,false).getTotal());
    }
    @Test void pinnedHttpAdapterKeepsAllConditionsAndCannotLeakRegularProducts() {
        product(1,7,"普通","[\"a.jpg\"]","文字","0");product(2,7,"置顶","[\"a.jpg\"]","文字","0");jdbc.update("UPDATE sys_product SET is_pinned=1 WHERE id=2");
        org.springframework.mock.web.MockHttpServletRequest request=new org.springframework.mock.web.MockHttpServletRequest("GET","/product/user/7/pinned");
        request.addParameter("minImages","1");request.addParameter("excludePinned","true");
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(new org.springframework.web.context.request.ServletRequestAttributes(request));
        try {ProductPageResult page=catalog.requested(7L,9L,false);assertEquals(1,page.getTotal());assertEquals(2,page.getProducts().get(0).getId());}
        finally {org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();}
    }
    @Test void relatedSearchCannotReadUnrelatedPeopleOrOtherPeoplesOrders() {
        user(7,"店主");user(8,"买家");user(9,"相同用户");user(10,"相同用户");
        jdbc.update("INSERT INTO user_follow(follower_id,following_id,status,remark) VALUES(7,9,1,'相同备注')");
        jdbc.update("INSERT INTO order_info(user_id,seller_id,order_no,product_name) VALUES(8,7,'ORDER-A','相同商品'),(9,10,'ORDER-B','相同商品')");
        assertEquals(1L,data.related(7L,"friends","相同",1,20).get("total"));
        assertEquals(0L,data.related(8L,"friends","相同",1,20).get("total"));
        assertEquals(1L,data.related(7L,"orders","相同",1,20).get("total"));
        assertEquals(1L,data.related(7L,"customers","买家",1,20).get("total"));
        assertEquals(0L,data.related(7L,"customers","相同用户",1,20).get("total"));
        assertThrows(BusinessException.class,()->data.related(7L,"admin","相同",1,20));
        assertThrows(BusinessException.class,()->data.related(null,"orders","相同",1,20));
    }
}
