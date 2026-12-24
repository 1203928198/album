package com.example.ht.ocrstats;

import com.fasterxml.jackson.databind.*;
import org.apache.http.util.EntityUtils;
import org.apache.http.client.config.RequestConfig;
import org.elasticsearch.client.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.util.concurrent.CancellationException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** OCR uses its own index and never falls back to task-table scans. */
@Component
public class OcrTaskEsClient {
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final RestClient rest;
    private final String index;
    private final ObjectMapper json = new ObjectMapper();
    @Autowired
    public OcrTaskEsClient(RestHighLevelClient client, @Value("${ocr.stats.es.index:ocr_task_v1}") String index) {
        this(client.getLowLevelClient(), index);
    }
    public OcrTaskEsClient(RestClient rest, String index) {
        if (index == null || !index.matches("[a-z0-9][a-z0-9_-]*")) throw new IllegalArgumentException("Invalid OCR ES index");
        this.rest=rest; this.index=index;
    }
    public static Map<String,Object> map(Object... pairs) {
        Map<String,Object> out=new LinkedHashMap<>();
        for(int i=0;i<pairs.length;i+=2) out.put((String)pairs[i],pairs[i+1]);
        return out;
    }
    public JsonNode request(String method,String path,Object body) {
        try {
            Request request=new Request(method,path);
            if(body!=null) request.setJsonEntity(json.writeValueAsString(body));
            return json.readTree(EntityUtils.toString(rest.performRequest(request).getEntity(),StandardCharsets.UTF_8));
        } catch(IOException e) { throw new IllegalStateException("OCR ES请求失败: "+method+" "+path,e); }
    }
    public JsonNode search(Map<String,Object> body) { return search(body,null); }
    public JsonNode search(Map<String,Object> body,String pit) {
        Map<String,Object> query=new LinkedHashMap<>(body);query.put("timeout","20s");
        if(pit!=null) query.put("pit",map("id",pit,"keep_alive","1m"));
        JsonNode response=request("POST",pit==null?"/"+index+"/_search?allow_partial_search_results=false":"/_search?allow_partial_search_results=false",query);
        if(response.path("timed_out").asBoolean() || response.path("_shards").path("failed").asInt()>0)
            throw new IllegalStateException("OCR ES查询超时或分片失败，拒绝返回不完整统计");
        return response;
    }
    public String openPit() {
        String id=request("POST","/"+index+"/_pit?keep_alive=1m",null).path("id").asText();
        if(id.isEmpty()) throw new IllegalStateException("OCR ES未返回查询快照");return id;
    }
    public void closePit(String pit) { request("DELETE","/_pit",map("id",pit)); }
    public static String fold(String text) {
        return Normalizer.normalize(text,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);
    }
    public static String literalWildcard(String text) {
        return "*"+fold(text).replace("\\","\\\\").replace("*","\\*").replace("?","\\?")+"*";
    }
    public static Object term(String field,Object value) {return map("term",map(field,value));}
    public static Object bool(List<Object> filters) {return map("bool",map("filter",filters));}
    public static Object range(String field,Object from,Object to) {
        Map<String,Object> bounds=map();if(from!=null)bounds.put("gte",from);if(to!=null)bounds.put("lte",to);
        return map("range",map(field,bounds));
    }
    public static Long epoch(Object value) {
        if(value==null)return null;
        if(value instanceof Number)return ((Number)value).longValue();
        if(value instanceof java.sql.Timestamp)return ((java.sql.Timestamp)value).toLocalDateTime().atZone(ZONE).toInstant().toEpochMilli();
        if(value instanceof LocalDateTime)return ((LocalDateTime)value).atZone(ZONE).toInstant().toEpochMilli();
        return LocalDateTime.parse(value.toString().replace(' ','T')).atZone(ZONE).toInstant().toEpochMilli();
    }
    public static String time(JsonNode value) {
        return value==null||value.isNull()?null:TIME.format(Instant.ofEpochMilli(value.asLong()).atZone(ZONE));
    }
    public void refresh() {request("POST","/"+index+"/_refresh",null);}
    public void ensureIndex() {
        try {
            Request head=new Request("HEAD","/"+index);
            head.setOptions(RequestOptions.DEFAULT.toBuilder()
                    .setRequestConfig(RequestConfig.custom().setConnectTimeout(5000).setSocketTimeout(10000).build())
                    .build());
            int status=rest.performRequest(head).getStatusLine().getStatusCode();
            if(status==200)return;
            if(status!=404)throw new IllegalStateException("OCR ES索引检查HTTP状态异常: "+status);
        }
        catch(ResponseException e) {if(e.getResponse().getStatusLine().getStatusCode()!=404)throw new IllegalStateException("OCR ES索引检查失败",e);}
        catch(IOException e){throw new IllegalStateException("OCR ES索引检查失败",e);}
        catch(RuntimeException e){
            if(isCancelled(e))throw new IllegalStateException("OCR ES索引检查已取消",e);
            throw e;
        }
        Map<String,Object> properties=map();
        for(String field:Arrays.asList("id","user_id","product_id"))properties.put(field,map("type","long"));
        for(String field:Arrays.asList("product_type","ocr_type","ocr_status"))properties.put(field,map("type","keyword"));
        for(String field:Arrays.asList("create_time","update_time"))properties.put(field,map("type","date","format","epoch_millis"));
        for(String field:Arrays.asList("product_name_search","product_description_search"))properties.put(field,map("type","wildcard"));
        for(String field:Arrays.asList("product_old_id","product_name","product_description","product_cover_image","product_link","fail_reason"))
            properties.put(field,map("type","text","index",false));
        try {request("PUT","/"+index,map("settings",map("number_of_shards",1),"mappings",map("dynamic","strict","properties",properties)));}
        catch(IllegalStateException e) {
            Throwable cause=e.getCause();
            if(!(cause instanceof ResponseException)||((ResponseException)cause).getResponse().getStatusLine().getStatusCode()!=400||!cause.getMessage().contains("resource_already_exists_exception"))throw e;
        }
    }
    /** Each returned ID failed; successful items may be acknowledged independently. */
    public Map<Long,JsonNode> versions(Collection<Long> ids) {
        JsonNode response=request("POST","/"+index+"/_mget",map("ids",ids));
        if(!response.path("docs").isArray()||response.path("docs").size()!=ids.size())throw new IllegalStateException("OCR ES版本响应不完整");
        Map<Long,JsonNode> result=new HashMap<>();
        for(JsonNode doc:response.path("docs")) {
            if(doc.has("error"))throw new IllegalStateException("OCR ES版本读取失败: "+doc.path("error").path("type").asText()+": "+doc.path("error").path("reason").asText());
            if(doc.path("found").asBoolean()) {
                if(!doc.has("_seq_no")||!doc.has("_primary_term"))throw new IllegalStateException("OCR ES版本信息缺失");
                result.put(Long.parseLong(doc.path("_id").asText()),doc);
            }
        }return result;
    }
    public Set<Long> bulk(List<Map<String,Object>> documents,Collection<Long> deleted) {
        return bulk(documents,deleted,null);
    }
    public Set<Long> bulk(List<Map<String,Object>> documents,Collection<Long> deleted,Map<Long,JsonNode> versions) {
        StringBuilder lines=new StringBuilder();List<Long> ids=new ArrayList<>();
        try {
            for(Map<String,Object> document:documents) {
                Long id=((Number)document.get("id")).longValue();ids.add(id);
                Map<String,Object> meta=metadata(id,versions);
                lines.append(json.writeValueAsString(map(versions!=null&&!versions.containsKey(id)?"create":"index",meta))).append('\n');
                lines.append(json.writeValueAsString(document)).append('\n');
            }
            for(Long id:deleted){
                // Persist a tiny tombstone, including absent documents: an older concurrent create must fail CAS.
                ids.add(id);lines.append(json.writeValueAsString(map(versions!=null&&!versions.containsKey(id)?"create":"index",metadata(id,versions)))).append('\n');
                lines.append(json.writeValueAsString(map("id",id,"product_type","_deleted"))).append('\n');
            }
            if(ids.isEmpty())return Collections.emptySet();
            Request request=new Request("POST","/_bulk");request.setJsonEntity(lines.toString());
            JsonNode response=json.readTree(EntityUtils.toString(rest.performRequest(request).getEntity(),StandardCharsets.UTF_8));
            if(!response.path("items").isArray()||response.path("items").size()!=ids.size())throw new IllegalStateException("OCR ES bulk响应数量不符");
            Set<Long> failed=new HashSet<>();int i=0;
            for(JsonNode item:response.path("items")) {
                JsonNode operation=item.elements().next();int status=operation.path("status").asInt();
                if(status<200||status>=300) {
                    failed.add(ids.get(i));
                    if(status!=409)org.slf4j.LoggerFactory.getLogger(getClass()).warn("OCR ES单项写入失败: taskId={}, status={}, errorType={}",ids.get(i),status,operation.path("error").path("type").asText());
                }i++;
            }return failed;
        }catch(IOException e){throw new IllegalStateException("OCR ES批量写入失败",e);}
    }
    private Map<String,Object> metadata(Long id,Map<Long,JsonNode> versions) {
        Map<String,Object> meta=map("_index",index,"_id",id.toString());
        if(versions!=null&&versions.containsKey(id)) {
            meta.put("if_seq_no",versions.get(id).path("_seq_no").asLong());
            meta.put("if_primary_term",versions.get(id).path("_primary_term").asLong());
        }return meta;
    }
    private static boolean isCancelled(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof CancellationException) return true;
            if (t instanceof RuntimeException && "Request execution cancelled".equals(t.getMessage())) return true;
        }
        return false;
    }

}
