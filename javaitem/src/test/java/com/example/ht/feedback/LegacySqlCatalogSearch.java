package com.example.ht.feedback;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.Product;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductService;
import com.example.ht.product.service.ProductVisibilityAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import javax.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;

/** Test-only reference for the previously deployed SQL and migration function. Never a Spring bean. */
@RequiredArgsConstructor
public class LegacySqlCatalogSearch {
    private final ProductMapper mapper;
    private final ProductService products;
    public ProductPageResult requested(Long shop,Long visitor,boolean followed) {
        if(!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes))return null;
        HttpServletRequest request=((ServletRequestAttributes)RequestContextHolder.getRequestAttributes()).getRequest();
        Map<String,String> params=new HashMap<>();request.getParameterMap().forEach((key,values)->{if(values.length>0)params.put(key,values[0]);});
        if(!active(params))return null;
        if(request.getRequestURI().endsWith("/pinned")){params.put("pinnedOnly","true");params.remove("excludePinned");params.putIfAbsent("sortType","updated");}
        return search(params,shop,visitor,followed);
    }
    public static boolean active(Map<String,String> p) {
        return !p.getOrDefault("keyword","").trim().isEmpty() || Arrays.asList("hasVideo","minImages","maxImages","hasPriceText","textOnly").stream().anyMatch(k->p.containsKey(k)&&!p.get(k).isEmpty());
    }
    public ProductPageResult search(Map<String,String> p,Long shop,Long viewer,boolean followed) {
        LambdaQueryWrapper<Product> q=criteria(p,shop,viewer,followed);
        int page=number(p,"page",1,1,100000),size=number(p,"size",20,1,500);
        Page<Product> rows=mapper.selectPage(new Page<>(page,size),q);
        products.prepareFeedbackSearchResults(rows.getRecords(),viewer);
        return new ProductPageResult(page,size,rows.getTotal(),rows.getRecords());
    }
    public static LambdaQueryWrapper<Product> criteria(Map<String,String> p,Long shop,Long viewer,boolean followed) {
        LambdaQueryWrapper<Product> q=new LambdaQueryWrapper<>();q.eq(Product::getStatus,1);
        ProductVisibilityAccess.restrictQuery(q,viewer);
        if(shop!=null)q.eq(Product::getCreateUserId,shop);
        if(followed) {
            if(viewer==null)throw new BusinessException(401,"请先登录");
            q.and(w->w.eq(Product::getCreateUserId,viewer).or().apply("EXISTS(SELECT 1 FROM user_follow f WHERE f.follower_id={0} AND f.following_id=sys_product.create_user_id AND f.status=1)",viewer));
        }
        String keyword=p.getOrDefault("keyword","").trim();
        if(keyword.length()>100)throw new BusinessException(400,"关键词最多100字");
        String searchCode=FeedbackSearchData.normalizedSearchCode(keyword);
        if(searchCode!=null)q.apply("id=(SELECT c.product_id FROM sys_product_search_code c WHERE c.code={0} AND c.state=1)",searchCode);
        else if(!keyword.isEmpty())q.and(w->w.like(Product::getName,FeedbackSearchData.escapeLike(keyword)).or().like(Product::getDescription,FeedbackSearchData.escapeLike(keyword))
                .or().like(Product::getProductCode,FeedbackSearchData.escapeLike(keyword)).or().like(Product::getBarcode,FeedbackSearchData.escapeLike(keyword)));
        for(String key:Arrays.asList("categoryList","sourceList")) {
            String value=p.getOrDefault(key,"");if(value.isEmpty())continue;
            List<String> ids=Arrays.asList(value.split(","));if(ids.size()>100)throw new BusinessException(400,"筛选项过多");
            q.and(w->{for(String id:ids) {
                if(!id.trim().matches("[0-9]+"))throw new BusinessException(400,"分类或来源参数错误");
                String field=key.equals("categoryList")?"category_list":"source_list";
                w.or().apply("(JSON_CONTAINS(IF(JSON_VALID("+field+"),"+field+",'[]'), JSON_OBJECT('id',CAST({0} AS UNSIGNED))) OR JSON_CONTAINS(IF(JSON_VALID("+field+"),"+field+",'[]'), JSON_OBJECT('id',{0})))",id.trim());
            }});
        }
        String origins=p.getOrDefault("sourceUserId","");
        if(!origins.isEmpty()) {
            List<String> ids=new ArrayList<>();
            try {
                if(origins.matches("[0-9]+(,[0-9]+)*"))ids.addAll(Arrays.asList(origins.split(",")));
                else {
                Object parsed=cn.hutool.json.JSONUtil.parse(origins);
                if(parsed instanceof cn.hutool.json.JSONArray) for(Object entry:(cn.hutool.json.JSONArray)parsed) {
                    if(entry instanceof cn.hutool.json.JSONObject) ids.add(((cn.hutool.json.JSONObject)entry).getStr("id"));
                    else ids.add(String.valueOf(entry));
                }
                }
            } catch(RuntimeException ignored) {ids.addAll(Arrays.asList(origins.split(",")));}
            if(ids.isEmpty()||ids.size()>100)throw new BusinessException(400,"来源用户参数错误");
            q.and(w->{for(String id:ids){
                if(id==null||!id.matches("[0-9]+"))throw new BusinessException(400,"来源用户参数错误");
                w.or().apply("EXISTS(SELECT 1 FROM sys_product_source_user su WHERE su.product_id=sys_product.id AND (TRIM(su.source_user_id)={0} OR JSON_CONTAINS(IF(JSON_VALID(su.source_user_id),su.source_user_id,'[]'),JSON_OBJECT('id',CAST({0} AS UNSIGNED))) OR JSON_CONTAINS(IF(JSON_VALID(su.source_user_id),su.source_user_id,'[]'),JSON_OBJECT('id',{0})) OR JSON_CONTAINS(IF(JSON_VALID(su.source_user_id),su.source_user_id,'[]'),CAST({0} AS JSON))))",id);
            }});
        }
        String sort=p.getOrDefault("sortType","comprehensive");
        if("new".equals(sort) && p.getOrDefault("startTime","").isEmpty())q.ge(Product::getCreateTime,LocalDate.now().atStartOfDay());
        boolean updated="updated".equals(sort)||"update".equals(p.get("sortScope"));
        try {
            if(!p.getOrDefault("startTime","").isEmpty()) {LocalDateTime from=LocalDate.parse(p.get("startTime").substring(0,10)).atStartOfDay();if(updated)q.ge(Product::getUpdateTime,from);else q.ge(Product::getCreateTime,from);}
            if(!p.getOrDefault("endTime","").isEmpty()) {LocalDateTime until=LocalDate.parse(p.get("endTime").substring(0,10)).plusDays(1).atStartOfDay();if(updated)q.lt(Product::getUpdateTime,until);else q.lt(Product::getCreateTime,until);}
        } catch(RuntimeException invalid) {throw new BusinessException(400,"日期格式不正确");}
        if("true".equals(p.get("excludePinned")))q.and(w->w.isNull(Product::getIsPinned).or().ne(Product::getIsPinned,1));
        if("true".equals(p.get("pinnedOnly")))q.eq(Product::getIsPinned,1);
        String brand=p.getOrDefault("brand","");if(!brand.isEmpty())q.like(Product::getName,FeedbackSearchData.escapeLike(brand));
        applyContent(q,p);
        q.orderByDesc(Product::getIsPinned);
        if("price".equals(sort))q.orderBy(true,!"false".equals(p.get("priceAscending")),Product::getPriceNum);
        else if(updated)q.orderByDesc(Product::getUpdateTime);
        else q.orderByDesc(Product::getCreateTime);
        return q.orderByDesc(Product::getId);
    }
    public static void applyContent(LambdaQueryWrapper<Product> q,Map<String,String> p) {
        String emptyList="(image_list IS NULL OR TRIM(image_list) IN ('','[]','null'))";
        String emptyIds="(image_doc_ids IS NULL OR TRIM(image_doc_ids) IN ('','[]','null'))";
        String media="IF("+emptyList+" AND "+emptyIds+",IF(COALESCE(main_image,'')='','[]',JSON_ARRAY(main_image)),image_list)";
        String ids="IF("+emptyIds+" AND "+emptyList+" AND main_image_doc_id IS NOT NULL,JSON_ARRAY(main_image_doc_id),image_doc_ids)";
        String images="feedback_media_count("+media+","+ids+",0)",videos="feedback_media_count("+media+","+ids+",1)";
        if(p.containsKey("hasVideo")&&!p.get("hasVideo").isEmpty())q.apply(videos+(bool(p,"hasVideo")?">0":"=0"));
        if(p.containsKey("minImages")&&!p.get("minImages").isEmpty())q.apply(images+">={0}",number(p,"minImages",0,0,1000));
        if(p.containsKey("maxImages")&&!p.get("maxImages").isEmpty())q.apply(images+"<={0}",number(p,"maxImages",0,0,1000));
        if(p.containsKey("minImages")&&p.containsKey("maxImages")&&!p.get("minImages").isEmpty()&&!p.get("maxImages").isEmpty() && Integer.parseInt(p.get("minImages"))>Integer.parseInt(p.get("maxImages")))throw new BusinessException(400,"最少图片数不能超过最多图片数");
        if(p.containsKey("hasPriceText")&&!p.get("hasPriceText").isEmpty())q.apply("COALESCE(description,'') "+(bool(p,"hasPriceText")?"":"NOT ")+"REGEXP {0}","([¥￥][[:space:]]*[0-9]+|[0-9]+([.][0-9]+)?[[:space:]]*元|(售价|拿货价|批发价|价格|单价|代发价|打包价)[[:space:]:：]*[0-9]+)");
        if(p.containsKey("textOnly")&&!p.get("textOnly").isEmpty()&&bool(p,"textOnly"))q.apply(images+"=0 AND "+videos+"=0 AND feedback_media_count(detail_list,detail_doc_ids,0)=0 AND feedback_media_count(detail_list,detail_doc_ids,1)=0 AND TRIM(COALESCE(description,''))<>''");
    }
    public static boolean bool(Map<String,String> p,String key) {
        if("true".equals(p.get(key))||"1".equals(p.get(key)))return true;
        if("false".equals(p.get(key))||"0".equals(p.get(key)))return false;
        throw new BusinessException(400,"无效的筛选条件");
    }
    private static int number(Map<String,String> p,String key,int fallback,int min,int max) {
        try {int n=Integer.parseInt(p.getOrDefault(key,String.valueOf(fallback)));if(n<min||n>max)throw new NumberFormatException();return n;}
        catch(NumberFormatException bad){throw new BusinessException(400,"分页或图片数量参数错误");}
    }
}
