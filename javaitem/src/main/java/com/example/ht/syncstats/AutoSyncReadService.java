package com.example.ht.syncstats;

import com.example.ht.common.PageResult;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.dto.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.Collectors;
import static com.example.ht.ocrstats.OcrTaskEsClient.*;

/** 管理端查询仅使用 ES 业务数据，图片地址仍通过原文档服务解析。 */
@Service
public class AutoSyncReadService {
    private static final String ITEM="shop_sync_item",RULE="shop_sync_rule",SHOP="sys_user";
    private final AutoSyncEsClient es;private final SysDocService docs;
    private final ObjectMapper mapper=new ObjectMapper().registerModule(new JavaTimeModule())
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,false);
    public AutoSyncReadService(AutoSyncEsClient es,SysDocService docs){this.es=es;this.docs=docs;}
    private Object live(){return term("_deleted",false);}
    private List<Object> filters(){return new ArrayList<>(Collections.singletonList(live()));}
    private Object any(List<Object> clauses){return map("bool",map("should",clauses,"minimum_should_match",1));}
    private Object terms(String field,Collection<Long> ids){
        if(ids.isEmpty())return map("match_none",map());
        List<Object> chunks=new ArrayList<>();List<Long> all=new ArrayList<>(ids);
        for(int i=0;i<all.size();i+=1000)chunks.add(map("terms",map(field,all.subList(i,Math.min(i+1000,all.size())))));
        return any(chunks);
    }
    private Object wildcard(String field,String value){return map("wildcard",map(field.endsWith("_text")?field:field+"_search",map("value",sqlLikePattern(value),"case_insensitive",true)));}
    static String sqlLikePattern(String input){
        String pattern="%"+fold(input)+"%";StringBuilder out=new StringBuilder();
        for(int i=0;i<pattern.length();i++){
            char c=pattern.charAt(i);boolean literal=false;
            if(c=='\\' && i+1<pattern.length()){c=pattern.charAt(++i);literal=true;}
            if(!literal && c=='%')out.append('*');
            else if(!literal && c=='_')out.append('?');
            else {if(c=='*'||c=='?'||c=='\\')out.append('\\');out.append(c);}
        }return out.toString();
    }
    private boolean text(String s){return s!=null&&!s.trim().isEmpty();}
    private List<JsonNode> hits(JsonNode result){List<JsonNode> out=new ArrayList<>();result.path("hits").path("hits").forEach(hit->out.add(hit.path("_source")));return out;}
    private List<JsonNode> all(String table,List<Object> filters){
        List<JsonNode> out=new ArrayList<>();Map<String,Object> body=map("size",500,"query",bool(filters),"sort",Collections.singletonList(map("id","asc")));
        while(true){JsonNode response=es.search(table,body);JsonNode rows=response.path("hits").path("hits");out.addAll(hits(response));
            if(rows.size()<500)return out;body.put("search_after",rows.get(rows.size()-1).get("sort"));}
    }
    private JsonNode page(String table,List<Object> filters,int page,int size,List<Object> sort){
        int safePage=Math.max(1,page),safeSize=Math.max(1,Math.min(100,size));long skip=(long)(safePage-1)*safeSize;
        Map<String,Object> body=map("query",bool(filters),"track_total_hits",true,"sort",sort,"size",safeSize);
        if(skip+safeSize<=10000){body.put("from",skip);return es.search(table,body);}
        // 保留页码接口，深页使用 search_after 避免提高 ES result window。
        while(skip>0){int batch=(int)Math.min(500,skip);body.put("size",batch);JsonNode response=es.search(table,body);JsonNode rows=response.path("hits").path("hits");
            if(rows.size()<batch)return emptyPage(response.path("hits").path("total").path("value").asLong());
            body.put("search_after",rows.get(rows.size()-1).get("sort"));skip-=batch;}
        body.put("size",safeSize);return es.search(table,body);
    }
    private JsonNode emptyPage(long total){return mapper.valueToTree(map("hits",map("total",map("value",total),"hits",Collections.emptyList())));}
    private Map<Long,JsonNode> sources(String table,Collection<Long> ids){
        Map<Long,JsonNode> out=new HashMap<>();List<Long> values=new ArrayList<>(new LinkedHashSet<>(ids));values.removeIf(Objects::isNull);
        for(int i=0;i<values.size();i+=500)es.get(table,values.subList(i,Math.min(i+500,values.size()))).forEach((id,doc)->{
            if(!doc.path("_source").path("_deleted").asBoolean())out.put(id,doc.get("_source"));});return out;
    }
    private Map<Long,JsonNode> displayShops(Collection<Long> ids){
        Map<Long,JsonNode> shops=sources(SHOP,ids);
        shops.values().removeIf(shop->shop.path("deleted").asInt()!=0||shop.path("deleted").asBoolean());
        return shops;
    }
    private JsonNode source(String table,Long id){return sources(table,Collections.singletonList(id)).get(id);}
    private Collection<Long> shopIds(String keyword,boolean username){
        List<Object> f=filters();List<Object> choices=new ArrayList<>();choices.add(wildcard("nickname",keyword));
        if(username)choices.add(wildcard("username",keyword));
        try{long parsed=Long.parseLong(keyword);if(Long.toString(parsed).equals(keyword))choices.add(term("id",parsed));}catch(NumberFormatException ignored){}
        f.add(any(choices));Set<Long> ids=new LinkedHashSet<>(all(SHOP,f).stream().map(row->row.path("id").asLong()).collect(Collectors.toList()));
        // 原 SQL 直接比较店铺 ID，不要求用户资料仍然存在。
        try{long parsed=Long.parseLong(keyword);if(Long.toString(parsed).equals(keyword))ids.add(parsed);}catch(NumberFormatException ignored){}
        return ids;
    }
    public AdminSyncRuleStatsVO stats(Long ruleId){
        List<Object> f=filters();if(ruleId!=null)f.add(term("rule_id",ruleId));
        return readStats(es.search(ITEM,map("size",0,"query",bool(f),"aggs",aggregations())).path("aggregations"));
    }
    private Map<String,Object> aggregations(){
        return map("pending",map("filter",map("terms",map("status",Arrays.asList(0,1)))),
                "success",map("filter",term("status",2)),"failed",map("filter",term("status",3)));
    }
    private AdminSyncRuleStatsVO readStats(JsonNode aggs){
        for(String key:Arrays.asList("pending","success","failed"))
            if(!aggs.path(key).path("doc_count").isNumber())throw new IllegalStateException("自动转存 ES 缺少统计结果");
        return new AdminSyncRuleStatsVO(aggs.path("pending").path("doc_count").asLong(),
                aggs.path("success").path("doc_count").asLong(),aggs.path("failed").path("doc_count").asLong());
    }
    public AdminSyncRuleStatsVO ruleStats(Long id){return source(RULE,id)==null?null:stats(id);}
    private Map<Long,AdminSyncRuleStatsVO> ruleTotals(Collection<Long> ids){
        if(ids.isEmpty())return Collections.emptyMap();List<Object> f=filters();f.add(terms("rule_id",ids));
        JsonNode result=es.search(ITEM,map("size",0,"query",bool(f),"aggs",map("rules",map("terms",map("field","rule_id","size",ids.size()),"aggs",aggregations()))));
        if(!result.path("aggregations").path("rules").path("buckets").isArray())throw new IllegalStateException("自动转存 ES 缺少规则统计结果");
        Map<Long,AdminSyncRuleStatsVO> out=new HashMap<>();for(JsonNode bucket:result.path("aggregations").path("rules").path("buckets"))out.put(bucket.path("key").asLong(),readStats(bucket));return out;
    }
    public PageResult<AdminSyncRuleVO> rules(AdminSyncRuleQueryDTO query){
        List<Object> f=filters();if(query.getSyncStatus()!=null)f.add(term("sync_status",query.getSyncStatus()));
        if(text(query.getKeyword())){String k=query.getKeyword().trim();f.add(any(Arrays.asList(terms("user_id",shopIds(k,false)),wildcard("source_shop_name",k),wildcard("id_text",k),wildcard("user_id_text",k),wildcard("source_shop_id_text",k))));}
        JsonNode result=page(RULE,f,query.getPage(),query.getSize(),Arrays.asList(map("create_time","desc"),map("id","desc")));
        List<JsonNode> rows=hits(result);Map<Long,AdminSyncRuleStatsVO> totals=ruleTotals(rows.stream().map(r->r.path("id").asLong()).collect(Collectors.toList()));
        List<Long> ids=new ArrayList<>();for(JsonNode r:rows){ids.add(r.path("user_id").asLong());ids.add(r.path("source_shop_id").asLong());}
        Map<Long,JsonNode> shops=displayShops(ids);Map<Long,String> urls=avatars(shops.values());List<AdminSyncRuleVO> items=new ArrayList<>();
        for(JsonNode row:rows){AdminSyncRuleVO item=ruleVo(row,shops,urls);AdminSyncRuleStatsVO stats=totals.getOrDefault(item.getId(),new AdminSyncRuleStatsVO(0L,0L,0L));
            item.setPendingSyncCount(stats.getPendingSyncCount());item.setSuccessSyncCount(stats.getSuccessSyncCount());item.setFailedSyncCount(stats.getFailedSyncCount());items.add(item);}
        return new PageResult<>(items,result.path("hits").path("total").path("value").asLong(),Math.max(1,query.getPage()),Math.max(1,Math.min(100,query.getSize())));
    }
    public AdminSyncRuleVO rule(Long id){JsonNode row=source(RULE,id);if(row==null)return null;Map<Long,JsonNode> shops=displayShops(Arrays.asList(row.path("user_id").asLong(),row.path("source_shop_id").asLong()));return ruleVo(row,shops,avatars(shops.values()));}
    private String value(JsonNode node,String field){return node==null||node.path(field).isNull()||node.path(field).isMissingNode()?null:node.path(field).asText();}
    private Long id(JsonNode row,String field){return row==null||row.path(field).isNull()||row.path(field).isMissingNode()?null:row.path(field).asLong();}
    private Map<Long,String> avatars(Collection<JsonNode> shops){List<Long> ids=shops.stream().map(s->id(s,"avatar_doc_id")).filter(Objects::nonNull).distinct().collect(Collectors.toList());return ids.isEmpty()?Collections.emptyMap():docs.resolveAccessUrlByIds(ids);}
    private String avatar(JsonNode shop,Map<Long,String> urls){if(shop==null)return null;String url=urls.get(id(shop,"avatar_doc_id"));return text(url)?url:value(shop,"avatar_url");}
    private int flag(JsonNode row,String field){return row.path(field).asBoolean()||row.path(field).asInt()==1?1:0;}
    private AdminSyncRuleVO ruleVo(JsonNode row,Map<Long,JsonNode> shops,Map<Long,String> urls){
        AdminSyncRuleVO item=new AdminSyncRuleVO();item.setId(id(row,"id"));item.setUserId(id(row,"user_id"));item.setSourceShopId(id(row,"source_shop_id"));
        item.setUserNickname(value(shops.get(item.getUserId()),"nickname"));item.setUserAvatarUrl(avatar(shops.get(item.getUserId()),urls));item.setSourceShopAvatarUrl(avatar(shops.get(item.getSourceShopId()),urls));item.setSourceShopName(value(row,"source_shop_name"));
        item.setEnableNewProductSync(flag(row,"enable_new_product_sync"));item.setEnableDeleteSync(flag(row,"enable_delete_sync"));item.setEnableAutoUpdate(flag(row,"enable_auto_update"));item.setSyncStatus(row.path("sync_status").asInt());
        item.setLastSyncTime(timeValue(row,"last_sync_time"));item.setCreateTime(timeValue(row,"create_time"));return item;
    }
    private String timeValue(JsonNode row,String field){String text=value(row,field);return text==null?null:java.time.LocalDateTime.parse(text.replace(' ','T')).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));}
    public Map<String,Object> items(int page,int size,String shopA,String shopB,Long ruleId,Integer status,String description){
        List<Object> f=filters();if(text(shopA))f.add(terms("source_shop_id",shopIds(shopA.trim(),false)));if(text(shopB))f.add(terms("target_shop_id",shopIds(shopB.trim(),false)));if(ruleId!=null)f.add(term("rule_id",ruleId));if(text(description))f.add(wildcard("description",description.trim()));
        if(status!=null)f.add(term("status",status));
        JsonNode result=page(ITEM,f,page,size,Arrays.asList(map("create_time","desc"),map("id","desc")));List<JsonNode> rows=hits(result);List<Long> ids=new ArrayList<>();for(JsonNode r:rows){ids.add(id(r,"source_shop_id"));ids.add(id(r,"target_shop_id"));}
        Map<Long,JsonNode> shops=sources(SHOP,ids);List<AdminSyncItemVO> items=new ArrayList<>();
        for(JsonNode row:rows){AdminSyncItemVO item=mapper.convertValue(row,AdminSyncItemVO.class);JsonNode a=shops.get(item.getSourceShopId()),b=shops.get(item.getTargetShopId());
            item.setSourceShopName(value(a,"nickname"));item.setTargetShopName(value(b,"nickname"));item.setSourceShopAvatarUrl(value(a,"avatar_url"));item.setTargetShopAvatarUrl(value(b,"avatar_url"));item.setSourceAvatarDocId(id(a,"avatar_doc_id"));item.setTargetAvatarDocId(id(b,"avatar_doc_id"));items.add(item);}
        return map("items",items,"total",result.path("hits").path("total").path("value").asLong());
    }
}
