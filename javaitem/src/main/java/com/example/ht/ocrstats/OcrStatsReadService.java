package com.example.ht.ocrstats;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.*;
import java.util.*;
import static com.example.ht.ocrstats.OcrTaskEsClient.*;

/** ES is the task read model; SQL is limited to current user profiles. */
@Service
public class OcrStatsReadService {
    private static final boolean TRANSFER=true;
    private static final String[] TYPES=TRANSFER?new String[]{"single_transfer","batch_transfer","auto_transfer"}:new String[]{"single_move","one_click_move","auto_move"};
    private static final String[] TYPE_KEYS=TRANSFER?new String[]{"singleTransfer","batchTransfer","autoTransfer"}:new String[]{"singleMove","oneClickMove","autoMove"};
    private static final String[] OCR_TYPES={"contact_product","desc_price_mask","desc_price_extract","desc_contact_mask","image_contact_mask"};
    private static final String[] OCR_KEYS={"contactProduct","descPriceMask","descPriceExtract","descContactMask","imageContactMask"};
    private static final String[] STATES={"pending","recognized","failed"};
    private final JdbcTemplate db;
    private final OcrTaskEsClient es;
    public OcrStatsReadService(JdbcTemplate db,OcrTaskEsClient es){this.db=db;this.es=es;}
    public static String normalizeFilter(String value){return value==null||value.trim().isEmpty()?null:value.trim();}
    public static String normalizeUserId(String value){String v=normalizeFilter(value);return v!=null&&v.matches("[+-]?[0-9]+")?new java.math.BigInteger(v).toString():v;}
    private List<Object> domain(){return new ArrayList<>(Collections.singletonList(map("terms",map("product_type",TYPES))));}
    private Object states(){Map<String,Object> filters=map();for(String state:STATES)filters.put(state,term("ocr_status",state));return map("filters",map("filters",filters));}
    private long count(JsonNode buckets,String key){return buckets.path(key).path("doc_count").asLong();}
    private long total(JsonNode response){
        JsonNode total=response.path("hits").path("total");
        if(!total.isObject()||!"eq".equals(total.path("relation").asText()))throw new IllegalStateException("OCR ES未返回精确总数");
        return total.path("value").asLong();
    }
    public Map<String,Object> overview(){
        Map<String,Object> types=map(),ocr=map();
        for(int i=0;i<TYPES.length;i++)types.put(TYPE_KEYS[i],bool(Arrays.asList(term("product_type",TYPES[i]),term("ocr_status","pending"))));
        for(int i=0;i<OCR_TYPES.length;i++)ocr.put(OCR_KEYS[i],bool(Arrays.asList(term("ocr_type",OCR_TYPES[i]),term("ocr_status","pending"))));
        JsonNode response=es.search(map("size",0,"track_total_hits",true,"query",bool(domain()),"aggs",map("states",states(),"types",map("filters",map("filters",types)),"ocr",map("filters",map("filters",ocr)))));
        JsonNode aggs=response.path("aggregations");Map<String,Object> result=map("taskCount",total(response));
        for(String state:STATES)result.put(state,count(aggs.path("states").path("buckets"),state));
        types=map();ocr=map();for(String key:TYPE_KEYS)types.put(key,count(aggs.path("types").path("buckets"),key));
        for(String key:OCR_KEYS)ocr.put(key,count(aggs.path("ocr").path("buckets"),key));
        result.put("typeStats",types);result.put("ocrTypeStats",ocr);if(!TRANSFER)result.put("esAvailable",true);return result;
    }
    private void closePit(String pit){try{es.closePit(pit);}catch(RuntimeException error){org.slf4j.LoggerFactory.getLogger(getClass()).warn("关闭OCR查询快照失败，将由ES到期释放",error);}}
    private List<Map<String,Object>> profiles(Collection<Long> ids){
        List<Long> all=new ArrayList<>(ids);List<Map<String,Object>> result=new ArrayList<>();
        for(int start=0;start<all.size();start+=500){List<Long> part=all.subList(start,Math.min(start+500,all.size()));
            result.addAll(db.queryForList("SELECT id,username,nickname,avatar_url avatar,phone FROM sys_user WHERE id IN ("+String.join(",",Collections.nCopies(part.size(),"?"))+")"+(TRANSFER?" AND deleted=0":""),part.toArray()));
        }return result;
    }
    public Map<String,Object> users(String keyword,String start,String end,String status,int page,int size){
        List<Object> filters=domain();Long from=normalizeFilter(start)==null?null:epoch(start),to=normalizeFilter(end)==null?null:epoch(end);
        if(from!=null&&to!=null&&from>to)throw new IllegalArgumentException("开始时间不能晚于结束时间");
        if(from!=null||to!=null)filters.add(range("update_time",from,to));
        List<Map<String,Object>> matched=null;
        if(normalizeFilter(keyword)!=null){
            matched=db.queryForList("SELECT id,username,nickname,avatar_url avatar,phone FROM sys_user WHERE "+(TRANSFER?"deleted=0 AND ":"")+"(username LIKE ? OR nickname LIKE ? OR CAST(id AS CHAR) LIKE ?"+(TRANSFER?" OR phone LIKE ?":"")+")",Collections.nCopies(TRANSFER?4:3,"%"+keyword+"%").toArray());
            if(matched.isEmpty())return map("total",0,"records",Collections.emptyList());
            // Bounded terms clauses avoid the per-query max_terms_count limit.
            List<Object> ids=new ArrayList<>();for(Map<String,Object> p:matched)ids.add(p.get("id"));
            List<Object> chunks=new ArrayList<>();for(int i=0;i<ids.size();i+=10000)chunks.add(map("terms",map("user_id",ids.subList(i,Math.min(i+10000,ids.size())))));
            filters.add(map("bool",map("should",chunks,"minimum_should_match",1)));
        }
        Map<Long,Map<String,Object>> users=new HashMap<>();String pit=es.openPit();JsonNode after=null;
        try {
            while(true){Map<String,Object> composite=map("size",500,"sources",Collections.singletonList(map("user",map("terms",map("field","user_id")))));
                if(after!=null)composite.put("after",after);
                JsonNode response=es.search(map("size",0,"query",bool(filters),"aggs",map("users",map("composite",composite,"aggs",map("states",states(),"last",map("max",map("field","update_time")))))),pit);
                pit=response.path("pit_id").asText(pit);JsonNode aggregate=response.path("aggregations").path("users");
                if(!aggregate.path("buckets").isArray())throw new IllegalStateException("OCR ES用户聚合响应不完整");
                for(JsonNode bucket:aggregate.path("buckets")){
                    long id=bucket.path("key").path("user").asLong();JsonNode counts=bucket.path("states").path("buckets");
                    users.put(id,map("pendingProducts",count(counts,"pending"),"recognizedProducts",count(counts,"recognized"),"failedProducts",count(counts,"failed"),"lastRecognizeTime",time(bucket.path("last").get("value"))));
                }
                if(aggregate.path("buckets").isEmpty()||!aggregate.hasNonNull("after_key"))break;after=aggregate.get("after_key");
            }
        }finally{closePit(pit);}
        List<Map<String,Object>> rows=new ArrayList<>();
        for(Map<String,Object> profile:matched==null?profiles(users.keySet()):matched){
            long id=Long.parseLong(profile.get("id").toString());Map<String,Object> counts=users.get(id);if(counts==null)continue;
            long pending=(Long)counts.get("pendingProducts"),recognized=(Long)counts.get("recognizedProducts"),failed=(Long)counts.get("failedProducts");
            String state=pending==0&&failed==0?"all_recognized":failed>0?"has_failed":pending>0&&recognized==0?"has_pending":recognized>0?"partial":"has_pending";
            boolean match=normalizeFilter(status)==null||"all".equals(status)||("has_failed".equals(status)&&failed>0)||("has_pending".equals(status)&&pending>0&&recognized==0)||("partial".equals(status)&&recognized>0&&(pending>0||failed>0))||("all_recognized".equals(status)&&pending==0&&failed==0);
            if(!match)continue;Map<String,Object> row=new LinkedHashMap<>(profile);row.remove("id");row.put("userId",id);row.putAll(counts);row.put("status",state);
            if(TRANSFER&&row.get("phone")!=null){String phone=row.get("phone").toString();if(phone.length()>=7)row.put("phone",phone.substring(0,3)+"****"+phone.substring(phone.length()-4));}rows.add(row);
        }
        rows.sort(Comparator.<Map<String,Object>,String>comparing(r->Objects.toString(r.get("lastRecognizeTime"),""),Comparator.reverseOrder()).thenComparing(r->(Long)r.get("userId"),Comparator.reverseOrder()));
        int safeSize=Math.max(1,Math.min(TRANSFER?200:100,size));int offset=(int)Math.min(rows.size(),(long)Math.max(0,page-1)*safeSize);
        return map("total",rows.size(),"records",new ArrayList<>(rows.subList(offset,Math.min(offset+safeSize,rows.size()))));
    }
    private List<Object> productFilters(ProductSearchFilter search){
        List<Object> filters=domain();
        if(search.getProductId()!=null)filters.add(term("product_id",Long.parseLong(search.getProductId())));
        if(search.getUserId()!=null)filters.add(term("user_id",search.getUserId()));
        if(search.getProductType()!=null)filters.add(term("product_type",search.getProductType()));
        if(search.getOcrType()!=null)filters.add(term("ocr_type",search.getOcrType()));
        if(search.getProductName()!=null)filters.add(map("wildcard",map("product_name_search",map("value",literalWildcard(search.getProductName())))));
        if(search.getDescription()!=null)filters.add(map("wildcard",map("product_description_search",map("value",literalWildcard(search.getDescription())))));
        return filters;
    }
    public Map<String,Object> products(ProductSearchFilter search,int page,int size){
        int safeSize=Math.max(1,Math.min(TRANSFER?200:100,size));long offset=(long)Math.max(0,page-1)*safeSize;
        List<JsonNode> hits=new ArrayList<>();long total=0;String pit=es.openPit();
        try {
            Map<String,Object> body=map("query",bool(productFilters(search)),"track_total_hits",true,"sort",Arrays.asList(map("update_time",map("order","desc","missing","_last")),map("id","desc")));
            if(offset+safeSize<=10000){body.put("from",offset);body.put("size",safeSize);JsonNode response=es.search(body,pit);pit=response.path("pit_id").asText(pit);total=total(response);response.path("hits").path("hits").forEach(hits::add);}
            else {
                // Preserve page/size API beyond max_result_window using a consistent search_after snapshot.
                long skipped=0;
                while(true){body.put("size",skipped<offset?(int)Math.min(1000,offset-skipped):safeSize);
                    JsonNode response=es.search(body,pit);pit=response.path("pit_id").asText(pit);total=total(response);JsonNode batch=response.path("hits").path("hits");
                    if(batch.isEmpty())break;if(skipped==offset){batch.forEach(hits::add);break;}
                    skipped+=batch.size();body.put("search_after",batch.get(batch.size()-1).get("sort"));
                }
            }
        } finally {closePit(pit);}
        Set<Long> ids=new HashSet<>();for(JsonNode hit:hits)if(hit.path("_source").hasNonNull("user_id"))ids.add(hit.path("_source").path("user_id").asLong());
        Map<Long,Map<String,Object>> profiles=new HashMap<>();for(Map<String,Object> profile:profiles(ids))profiles.put(Long.parseLong(profile.get("id").toString()),profile);
        List<Map<String,Object>> rows=new ArrayList<>();
        String[] fields={"id","product_id","product_old_id","product_name","product_description","product_cover_image","product_link","user_id","product_type","ocr_type","ocr_status","fail_reason"};
        String[] keys={"ocrTaskId","productId","sourceProductId","productName","description","coverImage","productLink","userId","productType","ocrType","ocrStatus","failReason"};
        for(JsonNode hit:hits){JsonNode source=hit.path("_source");Map<String,Object> row=map();for(int i=0;i<fields.length;i++){JsonNode v=source.get(fields[i]);row.put(keys[i],v==null||v.isNull()?null:v.isIntegralNumber()?v.longValue():v.isNumber()?v.numberValue():v.asText());}
            Map<String,Object> profile=profiles.get(source.path("user_id").asLong());row.put("username",profile==null?null:profile.get("username"));row.put("userAvatar",profile==null?null:profile.get("avatar"));
            row.put("resultRecords",Collections.emptyList());row.put("updateTime",time(source.get("update_time")));rows.add(row);
        }
        completeProductLinks(rows);return map("records",rows,"total",total);
    }
    @org.springframework.beans.factory.annotation.Autowired(required=false)
    private com.example.ht.shop.service.ShopLinkDomainConfigService linkDomains;
    protected void completeProductLinks(List<Map<String,Object>> rows) {
        List<Map<String,Object>> missing=new ArrayList<>();
        for(Map<String,Object> row:rows) {
            Object source=row.get("sourceProductId");
            if(!httpUrl(row.get("productLink"))&&source!=null&&source.toString().matches("[1-9][0-9]{0,18}")) {
                try{if(Long.parseLong(source.toString())>0)missing.add(row);}catch(NumberFormatException ignored){}
            }
        }
        if(missing.isEmpty())return;
        if(linkDomains==null)throw new IllegalStateException("OCR source link domain service is not configured");
        String base=linkDomains.getDefaultBaseUrl();if(!httpUrl(base))return;
        java.net.URI uri=java.net.URI.create(base.trim());
        if(uri.getRawQuery()!=null||uri.getRawFragment()!=null||uri.getRawUserInfo()!=null)return;
        String prefix=base.trim().replaceAll("/+$","")+"/#/subpages/shop/productDetail/productDetail?id=";
        for(Map<String,Object> row:missing)row.put("productLink",prefix+row.get("sourceProductId"));
    }
    private static boolean httpUrl(Object value) {
        if(value==null)return false;
        try {java.net.URI uri=java.net.URI.create(value.toString().trim());return ("http".equalsIgnoreCase(uri.getScheme())||"https".equalsIgnoreCase(uri.getScheme()))&&uri.getHost()!=null;}
        catch(IllegalArgumentException invalid){return false;}
    }
    public Map<String,Object> trend(String startDay,String endDay,String granularity){
        String mode="hour".equals(granularity)?"hour":"day";LocalDate today=LocalDate.now(ZONE);
        LocalDate start=normalizeFilter(startDay)==null?today.minusDays(TRANSFER?29:6):LocalDate.parse(startDay),end=normalizeFilter(endDay)==null?today:LocalDate.parse(endDay);
        if(start.isAfter(end))throw new IllegalArgumentException("开始日期不能晚于结束日期");
        List<Object> filters=domain();filters.add(range("create_time",epoch(start.atStartOfDay()),epoch(end.plusDays(1).atStartOfDay())-1));
        Object histogram=map("field","create_time","calendar_interval",mode,"time_zone","Asia/Shanghai","min_doc_count",(!TRANSFER&&"day".equals(mode))?0:1,"extended_bounds",map("min",epoch(start.atStartOfDay()),"max",epoch(end.atTime(23,59,59))));
        JsonNode response=es.search(map("size",0,"query",bool(filters),"aggs",map("trend",map("date_histogram",histogram,"aggs",map("states",states())))));
        JsonNode buckets=response.path("aggregations").path("trend").path("buckets");if(!buckets.isArray())throw new IllegalStateException("OCR ES趋势响应不完整");
        List<Map<String,Object>> rows=new ArrayList<>();long total=0,hit=0,fail=0;
        for(JsonNode bucket:buckets){String time=OcrTaskEsClient.time(bucket.get("key"));String label="hour".equals(mode)?time.substring(0,13)+":00":time.substring(0,10);
            long n=bucket.path("doc_count").asLong(),h=count(bucket.path("states").path("buckets"),"recognized"),f=count(bucket.path("states").path("buckets"),"failed");
            rows.add(map("timeLabel",label,"time",label,"date",label,"label",label,"total",n,"hit",h,"fail",f,"callCount",n,"hitCount",h,"failCount",f));total+=n;hit+=h;fail+=f;
        }
        return map("rows",rows,"points",rows,"granularity",mode,"totals",map("taskCount",total,"imageCount",total,"contactImageCount",hit,"failedTaskCount",fail),"startDay",start.toString(),"endDay",end.toString());
    }
}
