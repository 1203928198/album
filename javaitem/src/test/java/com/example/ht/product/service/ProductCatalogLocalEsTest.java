package com.example.ht.product.service;

import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductCatalogProjectionMapper;
import com.example.ht.product.service.impl.ProductEsServiceImpl;
import com.example.ht.user.mapper.UserFollowMapper;
import org.apache.http.HttpHost;
import org.elasticsearch.client.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.data.elasticsearch.core.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Starts no Spring context and can only connect to the disposable loopback ES used for this test. */
@EnabledIfSystemProperty(named="catalog.local.es",matches="http://127\\.0\\.0\\.1:19217")
class ProductCatalogLocalEsTest {
    static RestHighLevelClient client;static ElasticsearchOperations operations;
    ProductCatalogEsSearch catalog;ProductCatalogProjection projection;
    @org.springframework.data.convert.WritingConverter
    enum DecimalWrite implements org.springframework.core.convert.converter.Converter<java.math.BigDecimal,Double> {INSTANCE;public Double convert(java.math.BigDecimal n){return n.doubleValue();}}
    @org.springframework.data.convert.ReadingConverter
    enum DecimalRead implements org.springframework.core.convert.converter.Converter<Double,java.math.BigDecimal> {INSTANCE;public java.math.BigDecimal convert(Double n){return java.math.BigDecimal.valueOf(n);}}
    @BeforeAll static void connect(){
        client=new RestHighLevelClient(RestClient.builder(new HttpHost("127.0.0.1",19217,"http")));
        org.springframework.data.elasticsearch.core.convert.ElasticsearchCustomConversions conversions=new org.springframework.data.elasticsearch.core.convert.ElasticsearchCustomConversions(Arrays.asList(DecimalWrite.INSTANCE,DecimalRead.INSTANCE));
        org.springframework.data.elasticsearch.core.mapping.SimpleElasticsearchMappingContext context=new org.springframework.data.elasticsearch.core.mapping.SimpleElasticsearchMappingContext();context.setSimpleTypeHolder(conversions.getSimpleTypeHolder());
        org.springframework.data.elasticsearch.core.convert.MappingElasticsearchConverter converter=new org.springframework.data.elasticsearch.core.convert.MappingElasticsearchConverter(context);converter.setConversions(conversions);converter.afterPropertiesSet();
        operations=new ElasticsearchRestTemplate(client,converter);
    }
    @AfterAll static void close() throws Exception {if(client!=null)client.close();}
    @BeforeEach void fixtures() {
        IndexOperations index=operations.indexOps(ProductDocument.class);if(index.exists())index.delete();assertTrue(index.create());assertTrue(index.putMapping(index.createMapping()));
        ProductCatalogProjectionMapper mapper=mock(ProductCatalogProjectionMapper.class);
        Map<String,Object> code=new HashMap<>();code.put("productId",1L);code.put("code","S0123456789A");when(mapper.codes(anyList())).thenReturn(Collections.singletonList(code));
        Map<String,Object> acl=new HashMap<>();acl.put("productId",5L);acl.put("userId",9L);when(mapper.viewers(anyList())).thenReturn(Collections.singletonList(acl));projection=new ProductCatalogProjection(mapper);
        ElasticsearchConfig config=new ElasticsearchConfig();ProductEsService products=new ProductEsServiceImpl(null,null,config,null,null,null,null,projection);
        UserFollowMapper follows=mock(UserFollowMapper.class);when(follows.selectFollowingIdsByFollowerId(9L)).thenReturn(Collections.singletonList(7L));catalog=new ProductCatalogEsSearch(operations,config,products,follows);
        List<Product> rows=new ArrayList<>();List<ProductDocument> docs=new ArrayList<>();
        for(long id=1;id<=11;id++) {
            Product p=new Product();p.setId(id);p.setCreateUserId(id==4?8L:7L);p.setName(id==2?"鞋子100%棉":id<=5?"鞋子"+id:"其他"+id);p.setDescription(id==1?"售价￥25":"普通文案");p.setViewer(id==3?"1":id==5?"2":"0");p.setImageList(id==6||id==7||id==8?"[]":id==1?"[\"a.jpg\",\"v.mp4\"]":id==9?"[\"v.MP4?x=1\"]":"[\"a.jpg\"]");
            p.setProductCode("SKU-"+id);p.setBarcode("BAR-"+id);
            if(id==7)p.setDetailList("[\"detail.jpg\"]");if(id==8)p.setMainImage("cover.jpg");rows.add(p);
            docs.add(ProductDocument.builder().id(id).createUserId(p.getCreateUserId()).name(p.getName()).description(p.getDescription()).imageList(p.getImageList()).mainImage(p.getMainImage())
                    .status(id==10?0:1).deleted(id==11?1:0).isPinned(id==1?1:0).priceNum(java.math.BigDecimal.valueOf(id)).createTime(LocalDateTime.now().minusMinutes(id)).updateTime(LocalDateTime.now().minusMinutes(id)).build());
        }
        projection.apply(rows,docs,Collections.emptyMap());for(ProductDocument doc:docs)operations.save(doc);index.refresh();
    }
    @Test void chineseSearchHasExactTotalsAcrossPagesAndRespectsAllScopes() {
        Map<String,String> query=new HashMap<>();query.put("keyword","鞋子");query.put("size","2");
        ProductPageResult first=catalog.search(query,null,9L,true);assertEquals(3,first.getTotal());assertEquals(2,first.getProducts().size());
        query.put("page","2");ProductPageResult second=catalog.search(query,null,9L,true);assertEquals(3,second.getTotal());assertEquals(1,second.getProducts().size());
        Set<Long> ids=new HashSet<>();first.getProducts().forEach(p->ids.add(p.getId()));second.getProducts().forEach(p->ids.add(p.getId()));assertEquals(new HashSet<>(Arrays.asList(1L,2L,5L)),ids);
        assertEquals(2,catalog.search(Collections.singletonMap("keyword","鞋子"),7L,null,false).getTotal());
        assertEquals(4,catalog.search(Collections.singletonMap("keyword","鞋子"),7L,7L,false).getTotal());
    }
    @Test void galleryVideoImageBoundsAndTextOnlyUseTheCorrectMediaScope() {
        Map<String,String> query=new HashMap<>();query.put("hasVideo","true");query.put("minImages","1");query.put("maxImages","1");
        ProductPageResult videos=catalog.search(query,7L,9L,false);assertEquals(1,videos.getTotal());assertEquals(1L,videos.getProducts().get(0).getId());
        assertEquals(Collections.singletonList(6L),catalog.search(Collections.singletonMap("textOnly","true"),7L,9L,false).getProducts().stream().map(Product::getId).collect(Collectors.toList()));
        assertEquals(1,catalog.search(Collections.singletonMap("hasPriceText","true"),7L,9L,false).getTotal());
        assertEquals(2,catalog.search(Collections.singletonMap("maxImages","0"),7L,9L,false).getProducts().stream().filter(p->p.getId()==6L||p.getId()==7L).count());
    }
    @Test void exactCodeLiteralWildcardPriceSortAndPinnedFiltersWorkInEs() {
        assertEquals(1,catalog.search(Collections.singletonMap("keyword","s0123456789a"),7L,9L,false).getTotal());
        assertEquals(1,catalog.search(Collections.singletonMap("keyword","sku-2"),7L,9L,false).getTotal());
        assertEquals(1,catalog.search(Collections.singletonMap("keyword","BAR-5"),7L,9L,false).getTotal());
        assertEquals(1,catalog.search(Collections.singletonMap("keyword","%"),7L,9L,false).getTotal());
        Map<String,String> query=new HashMap<>();query.put("keyword","鞋子");query.put("excludePinned","true");query.put("sortType","price");query.put("priceAscending","false");
        assertEquals(Arrays.asList(5L,2L),catalog.search(query,7L,9L,false).getProducts().stream().map(Product::getId).collect(Collectors.toList()));
        query.remove("excludePinned");query.put("pinnedOnly","true");assertEquals(1,catalog.search(query,7L,9L,false).getTotal());
    }
    @Test void oldDocumentsAreNotTreatedAsZeroMediaAndDoNotBlockReadyProducts() {
        operations.save(ProductDocument.builder().id(99L).createUserId(7L).deleted(0).status(1).name("旧商品").build());operations.indexOps(ProductDocument.class).refresh();
        assertEquals(3,catalog.search(Collections.singletonMap("keyword","鞋子"),7L,9L,false).getTotal());
        assertEquals(0,catalog.search(Collections.singletonMap("keyword","旧商品"),7L,9L,false).getTotal());
    }
}
