package com.example.ht.syncstats;

import com.fasterxml.jackson.databind.*;
import org.apache.http.util.EntityUtils;
import org.elasticsearch.client.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.example.ht.ocrstats.OcrTaskEsClient.map;

/** 专用查询索引；不回退数据库扫描。 */
@Component
public class AutoSyncEsClient {
    public static final Map<String,String> TABLES;
    static {
        Map<String,String> tables=new LinkedHashMap<>();
        tables.put("shop_sync_item","item");
        tables.put("shop_sync_rule","rule");tables.put("sys_user","shop");
        TABLES=Collections.unmodifiableMap(tables);
    }
    private final RestClient rest;
    private final String prefix;
    private final ObjectMapper json=new ObjectMapper();
    @Autowired public AutoSyncEsClient(RestHighLevelClient client,@Value("${sync.stats.es.prefix:auto_sync_v1_}") String prefix) {
        this(client.getLowLevelClient(),prefix);
    }
    public AutoSyncEsClient(RestClient rest,String prefix) {
        if(prefix==null||!prefix.matches("[a-z][a-z0-9_-]*"))throw new IllegalArgumentException("自动转存索引前缀无效");
        this.rest=rest;this.prefix=prefix;
    }
    public String index(String table) {
        String name=TABLES.get(table);if(name==null)throw new IllegalArgumentException("自动转存表无效");return prefix+name;
    }
    public JsonNode request(String method,String path,Object body) {
        try {
            Request request=new Request(method,path);if(body!=null)request.setJsonEntity(json.writeValueAsString(body));
            return json.readTree(EntityUtils.toString(rest.performRequest(request).getEntity(),StandardCharsets.UTF_8));
        }catch(IOException e){throw new IllegalStateException("自动转存 ES 请求失败: "+method+" "+path,e);}
    }
    public JsonNode search(String table,Map<String,Object> body) {
        Map<String,Object> query=new LinkedHashMap<>(body);query.put("timeout","20s");
        JsonNode result=request("POST","/"+index(table)+"/_search?allow_partial_search_results=false",query);
        if(result.path("timed_out").asBoolean()||result.path("_shards").path("failed").asInt()>0)
            throw new IllegalStateException("自动转存 ES 查询不完整");
        if(!result.path("hits").path("hits").isArray()
                || (body.containsKey("aggs")&&!result.path("aggregations").isObject())
                || (Boolean.TRUE.equals(body.get("track_total_hits"))&&!result.path("hits").path("total").path("value").isNumber()))
            throw new IllegalStateException("自动转存 ES 查询响应格式不完整");
        return result;
    }
    public Map<Long,JsonNode> get(String table,Collection<Long> ids) {
        Map<Long,JsonNode> out=new HashMap<>();if(ids.isEmpty())return out;
        JsonNode result=request("POST","/"+index(table)+"/_mget",map("ids",ids));
        if(!result.path("docs").isArray()||result.path("docs").size()!=ids.size())throw new IllegalStateException("自动转存 ES 批量读取不完整");
        for(JsonNode doc:result.path("docs")) {
            if(doc.has("error"))throw new IllegalStateException("自动转存 ES 文档读取失败: table="+table+", id="+doc.path("_id").asText()+", type="+doc.path("error").path("type").asText());
            if(doc.path("found").asBoolean()) {
                if(!doc.has("_seq_no")||!doc.has("_primary_term"))throw new IllegalStateException("自动转存 ES 版本信息缺失: "+table);
                out.put(Long.parseLong(doc.path("_id").asText()),doc);
            }
        }return out;
    }
    public void ensureIndices() {
        for(String table:TABLES.keySet()) {
            try {
                int status=rest.performRequest(new Request("HEAD","/"+index(table))).getStatusLine().getStatusCode();
                if(status==200)continue;
                // HEAD 的 404 会以正常响应返回，必须显式进入创建分支。
                if(status!=404)throw new IllegalStateException("自动转存索引检查HTTP状态异常: "+status);
            }
            catch(ResponseException e){if(e.getResponse().getStatusLine().getStatusCode()!=404)throw new IllegalStateException("自动转存索引检查失败",e);}
            catch(IOException e){throw new IllegalStateException("自动转存索引检查失败",e);}
            Map<String,Object> fields=map();
            for(String f:Arrays.asList("id","rule_id","source_shop_id","target_shop_id","source_product_id","target_product_id","sync_log_id","user_id","avatar_doc_id","main_image_doc_id"))fields.put(f,map("type","long"));
            for(String f:Arrays.asList("event_key","source_version"))fields.put(f,map("type","keyword"));
            for(String f:Arrays.asList("status","sync_type","sync_status","deleted"))fields.put(f,map("type","integer"));
            for(String f:Arrays.asList("_deleted"))fields.put(f,map("type","boolean"));
            for(String f:Arrays.asList("create_time","update_time","process_time","complete_time","last_sync_time"))fields.put(f,map("type","date","format","strict_date_optional_time||yyyy-MM-dd HH:mm:ss.SSS||yyyy-MM-dd HH:mm:ss"));
            for(String f:Arrays.asList("nickname","username","source_shop_name","description","error_msg","id_text","user_id_text","source_shop_id_text","nickname_search","username_search","source_shop_name_search","description_search"))fields.put(f,map("type","wildcard"));
            try {request("PUT","/"+index(table),map("settings",map("number_of_shards",1),"mappings",map("dynamic",false,"properties",fields)));}
            catch(IllegalStateException e){if(e.getCause()==null||!e.getCause().getMessage().contains("resource_already_exists_exception"))throw e;}
        }
    }
    /** CAS tokens are read before SQL; conflicts are retried by the caller from fresh data. */
    public Set<Long> bulk(String table,List<Map<String,Object>> docs,Map<Long,JsonNode> versions) {
        if(docs.isEmpty())return Collections.emptySet();StringBuilder body=new StringBuilder();List<Long> ids=new ArrayList<>();
        try {
            for(Map<String,Object> doc:docs) {
                Long id=((Number)doc.get("id")).longValue();ids.add(id);
                Map<String,Object> meta=map("_index",index(table),"_id",id.toString());JsonNode version=versions.get(id);
                if(version!=null){meta.put("if_seq_no",version.path("_seq_no").asLong());meta.put("if_primary_term",version.path("_primary_term").asLong());}
                body.append(json.writeValueAsString(map(version==null?"create":"index",meta))).append('\n');
                body.append(json.writeValueAsString(doc)).append('\n');
            }
            Request request=new Request("POST","/_bulk");request.setJsonEntity(body.toString());
            JsonNode result=json.readTree(EntityUtils.toString(rest.performRequest(request).getEntity(),StandardCharsets.UTF_8));
            if(!result.path("items").isArray()||result.path("items").size()!=ids.size())throw new IllegalStateException("自动转存 ES 写入响应不完整");
            Set<Long> failed=new LinkedHashSet<>();int i=0;
            for(JsonNode item:result.path("items")){JsonNode action=item.elements().next();int status=action.path("status").asInt();if(status<200||status>=300){
                    failed.add(ids.get(i));
                    if(status!=409)org.slf4j.LoggerFactory.getLogger(getClass()).error("自动转存 ES 写入失败: table={}, id={}, status={}, errorType={}, causeType={}",table,ids.get(i),status,action.path("error").path("type").asText(),action.path("error").path("caused_by").path("type").asText());
                }i++;}
            return failed;
        }catch(IOException e){throw new IllegalStateException("自动转存 ES 批量写入失败",e);}
    }
}
