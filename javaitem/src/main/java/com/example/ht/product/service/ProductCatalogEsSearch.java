package com.example.ht.product.service;

import com.example.ht.config.ElasticsearchConfig;
import com.example.ht.exception.BusinessException;
import com.example.ht.feedback.FeedbackSearchData;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.user.mapper.UserFollowMapper;
import lombok.RequiredArgsConstructor;
import org.elasticsearch.index.query.*;
import org.springframework.data.domain.*;
import org.springframework.data.elasticsearch.core.*;
import org.springframework.data.elasticsearch.core.query.*;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** ES owns filtering, visibility, exact total and pagination. Never falls back to SQL. */
@Service
@RequiredArgsConstructor
public class ProductCatalogEsSearch {
    private final ElasticsearchOperations operations;
    private final ElasticsearchConfig config;
    private final ProductEsService products;
    private final UserFollowMapper follows;

    public ProductPageResult search(Map<String,String> params,Long shop,Long viewer,boolean followed) {
        int page=number(params,"page",1,1,100000),size=number(params,"size",20,1,500);
        List<Long> owners=null;
        if(shop!=null)owners=Collections.singletonList(shop);
        else if(followed) {
            if(viewer==null)throw new BusinessException(401,"请先登录");
            owners=new ArrayList<>(follows.selectFollowingIdsByFollowerId(viewer));
            if(!owners.contains(viewer))owners.add(viewer);
        }
        BoolQueryBuilder criteria=criteria(params,owners,viewer);
        if(!config.isEnabled()||!config.isProductEnabled())throw new BusinessException(503,"商品搜索服务未启用");
        try {
            NativeSearchQuery query=new NativeSearchQueryBuilder().withQuery(criteria).withTrackTotalHits(true)
                    .withPageable(PageRequest.of(page-1,size,sort(params))).build();
            SearchHits<ProductDocument> hits=operations.search(query,ProductDocument.class);
            return new ProductPageResult(page,size,hits.getTotalHits(),hits.getSearchHits().stream()
                    .map(hit->products.convertToProduct(hit.getContent())).collect(Collectors.toList()));
        } catch(BusinessException expected){throw expected;}
        catch(RuntimeException failure){throw new BusinessException(503,"商品搜索服务暂不可用，请稍后重试");}
    }

    public static BoolQueryBuilder criteria(Map<String,String> p,List<Long> owners,Long viewer) {
        BoolQueryBuilder q=QueryBuilders.boolQuery().filter(QueryBuilders.termQuery("deleted",0))
                .filter(QueryBuilders.termQuery("status",1)).filter(QueryBuilders.termQuery("catalogVersion",ProductCatalogProjection.VERSION));
        if(owners!=null)q.filter(QueryBuilders.termsQuery("createUserId",owners));
        BoolQueryBuilder access=QueryBuilders.boolQuery().should(QueryBuilders.termQuery("viewer","0")).minimumShouldMatch(1);
        if(viewer!=null)access.should(QueryBuilders.termQuery("createUserId",viewer)).should(QueryBuilders.boolQuery()
                .filter(QueryBuilders.termQuery("viewer","2")).filter(QueryBuilders.termQuery("viewerUserIds",viewer)));
        q.filter(access);
        String keyword=p.getOrDefault("keyword","").trim();
        if(keyword.codePointCount(0,keyword.length())>100)throw new BusinessException(400,"关键词最多100字");
        String code=FeedbackSearchData.normalizedSearchCode(keyword);
        if(code!=null)q.filter(QueryBuilders.termQuery("searchCode",code));
        else if(!keyword.isEmpty())q.must(QueryBuilders.boolQuery().minimumShouldMatch(1)
                .should(QueryBuilders.wildcardQuery("catalogName","*"+escape(keyword)+"*").caseInsensitive(true))
                .should(QueryBuilders.wildcardQuery("catalogDescription","*"+escape(keyword)+"*").caseInsensitive(true))
                .should(QueryBuilders.wildcardQuery("catalogProductCode","*"+escape(keyword)+"*").caseInsensitive(true))
                .should(QueryBuilders.wildcardQuery("catalogBarcode","*"+escape(keyword)+"*").caseInsensitive(true)));
        for(String[] filter:new String[][]{{"categoryList","catalogCategoryIds"},{"sourceList","catalogSourceIds"},{"sourceUserId","catalogSourceUserIds"}}) {
            String raw=p.getOrDefault(filter[0],"");if(raw.isEmpty())continue;
            List<String> ids=queryIds(raw);
            q.filter(QueryBuilders.termsQuery(filter[1],ids));
        }
        if(!p.getOrDefault("brand","").isEmpty())q.must(QueryBuilders.matchPhraseQuery("name",p.get("brand")));
        if(present(p,"categoryName"))q.filter(QueryBuilders.wildcardQuery("categoryList","*"+escape(p.get("categoryName"))+"*"));
        boolean updated="updated".equals(p.get("sortType"))||"update".equals(p.get("sortScope"));
        try {
            String start=p.getOrDefault("startTime",""),end=p.getOrDefault("endTime","");
            if("new".equals(p.get("sortType"))&&start.isEmpty())start=LocalDate.now().toString();
            if(!start.isEmpty())q.filter(QueryBuilders.rangeQuery(updated?"updateTime":"createTime").gte(LocalDate.parse(start.substring(0,10))+"T00:00:00.000"));
            if(!end.isEmpty())q.filter(QueryBuilders.rangeQuery(updated?"updateTime":"createTime").lt(LocalDate.parse(end.substring(0,10)).plusDays(1)+"T00:00:00.000"));
        }catch(RuntimeException invalid){throw new BusinessException(400,"日期格式不正确");}
        if("true".equals(p.get("excludePinned")))q.mustNot(QueryBuilders.termQuery("isPinned",1));
        if("true".equals(p.get("pinnedOnly")))q.filter(QueryBuilders.termQuery("isPinned",1));
        if(present(p,"hasVideo"))q.filter(bool(p,"hasVideo")?QueryBuilders.rangeQuery("galleryVideoCount").gt(0):QueryBuilders.termQuery("galleryVideoCount",0));
        if(present(p,"minImages"))q.filter(QueryBuilders.rangeQuery("galleryImageCount").gte(number(p,"minImages",0,0,1000)));
        if(present(p,"maxImages"))q.filter(QueryBuilders.rangeQuery("galleryImageCount").lte(number(p,"maxImages",0,0,1000)));
        if(present(p,"minImages")&&present(p,"maxImages")&&Integer.parseInt(p.get("minImages"))>Integer.parseInt(p.get("maxImages")))throw new BusinessException(400,"最少图片数不能超过最多图片数");
        if(present(p,"hasPriceText"))q.filter(QueryBuilders.termQuery("hasPriceText",bool(p,"hasPriceText")));
        if(present(p,"textOnly")&&bool(p,"textOnly")) {
            for(String field:Arrays.asList("galleryImageCount","galleryVideoCount","detailImageCount","detailVideoCount"))q.filter(QueryBuilders.termQuery(field,0));
            q.filter(QueryBuilders.termQuery("hasDescription",true));
        }
        try {
            if(present(p,"minPrice"))q.filter(QueryBuilders.rangeQuery("priceNum").gte(new BigDecimal(p.get("minPrice"))));
            if(present(p,"maxPrice"))q.filter(QueryBuilders.rangeQuery("priceNum").lte(new BigDecimal(p.get("maxPrice"))));
        }catch(NumberFormatException invalid){throw new BusinessException(400,"价格参数不正确");}
        if("true".equals(p.get("onlyInStock")))q.filter(QueryBuilders.rangeQuery("inventory").gt(0));
        return q;
    }
    private static String escape(String s){return s.replace("\\","\\\\").replace("*","\\*").replace("?","\\?");}
    private static List<String> queryIds(String raw) {
        try {
            List<?> values=raw.trim().startsWith("[")?cn.hutool.json.JSONUtil.parseArray(raw):Arrays.asList(raw.split(",",-1));
            if(values.isEmpty()||values.size()>100)throw new IllegalArgumentException();
            List<String> ids=new ArrayList<>();
            for(Object value:values) {
                Object id=value instanceof cn.hutool.json.JSONObject?((cn.hutool.json.JSONObject)value).get("id"):value;
                if(id==null||!String.valueOf(id).trim().matches("[0-9]+"))throw new IllegalArgumentException();
                ids.add(String.valueOf(Long.parseLong(String.valueOf(id).trim())));
            }
            return ids;
        }catch(RuntimeException invalid){throw new BusinessException(400,"分类或来源参数错误");}
    }
    public static Sort sort(Map<String,String> p) {
        // Preserve the advanced search endpoint's existing explicit sort options.
        String field=p.get("sortField");
        if(Arrays.asList("price","name","update_time").contains(field)) {
            String esField="price".equals(field)?"priceNum":"name".equals(field)?"catalogSortName":"updateTime";
            return Sort.by(new Sort.Order("asc".equals(p.get("sortDirection"))?Sort.Direction.ASC:Sort.Direction.DESC,esField),Sort.Order.desc("id"));
        }
        if("advanced".equals(p.get("searchMode")))return Sort.by(Sort.Order.desc("createTime"),Sort.Order.desc("id"));
        List<Sort.Order> orders=new ArrayList<>();orders.add(Sort.Order.desc("isPinned"));
        if("price".equals(p.get("sortType")))orders.add(new Sort.Order("false".equals(p.get("priceAscending"))?Sort.Direction.DESC:Sort.Direction.ASC,"priceNum"));
        else if("updated".equals(p.get("sortType"))||"update".equals(p.get("sortScope")))orders.add(Sort.Order.desc("updateTime"));
        orders.add(Sort.Order.desc("createTime"));orders.add(Sort.Order.desc("id"));return Sort.by(orders);
    }
    public static boolean present(Map<String,String> p,String key){return p.containsKey(key)&&p.get(key)!=null&&!p.get(key).isEmpty();}
    public static boolean bool(Map<String,String> p,String key){if("true".equals(p.get(key))||"1".equals(p.get(key)))return true;if("false".equals(p.get(key))||"0".equals(p.get(key)))return false;throw new BusinessException(400,"无效的筛选条件");}
    private static int number(Map<String,String> p,String key,int fallback,int min,int max){try{int n=Integer.parseInt(p.getOrDefault(key,String.valueOf(fallback)));if(n<min||n>max)throw new NumberFormatException();return n;}catch(NumberFormatException invalid){throw new BusinessException(400,"分页或图片数量参数错误");}}
}
