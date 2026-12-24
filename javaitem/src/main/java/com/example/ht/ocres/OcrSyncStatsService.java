package com.example.ht.ocres;
import com.example.ht.ocrstats.OcrTaskEsClient;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.concurrent.*;
import static com.example.ht.ocrstats.OcrTaskEsClient.*;
@Service
public class OcrSyncStatsService {
    private final JdbcTemplate db; private final OcrTaskEsClient es;
    private static final String[] TYPES={"single_move","one_click_move","auto_move","batch_transfer","auto_transfer"};
    private static final String[] NAMES={"单次搬家","一键搬家","自动转图搬家","批量转存","自动转存"};
    private static final long ACTIVE_INTERVAL=60_000L, IDLE_INTERVAL=600_000L, ACTIVE_WINDOW=600_000L;
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(OcrSyncStatsService.class);
    private final Object snapshotLock=new Object();
    private final ExecutorService snapshotExecutor=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"ocr-sync-stats-snapshot");t.setDaemon(true);return t;});
    private Map<String,Object> snapshot;
    private long snapshotSeq,pendingTargetSeq,lastAttemptAt,lastQueryAt;
    private boolean snapshotComputing;
    private String refreshError;
    public OcrSyncStatsService(JdbcTemplate db,OcrTaskEsClient es){this.db=db;this.es=es;}
    public Map<String,Object> overview(){
        synchronized(snapshotLock){
            long now=System.currentTimeMillis();lastQueryAt=now;
            refreshIfDueLocked(now,ACTIVE_INTERVAL);
            return snapshotStateLocked();
        }
    }
    public Map<String,Object> refreshSnapshot(){
        synchronized(snapshotLock){
            long now=System.currentTimeMillis();lastQueryAt=now;
            submitSnapshotLocked(now);
            Map<String,Object> receipt=snapshotStateLocked();receipt.put("accepted",snapshotComputing);return receipt;
        }
    }
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void warmUp(){synchronized(snapshotLock){submitSnapshotLocked(System.currentTimeMillis());}}
    /** 这里只检查时间；真正的统计仅在活跃60秒/空闲10分钟到期时提交后台执行。 */
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=1000L,initialDelay=60_000L)
    public void scheduledRefresh(){
        synchronized(snapshotLock){
            long now=System.currentTimeMillis();
            long interval=lastQueryAt>0 && now-lastQueryAt<ACTIVE_WINDOW?ACTIVE_INTERVAL:IDLE_INTERVAL;
            refreshIfDueLocked(now,interval);
        }
    }
    private void refreshIfDueLocked(long now,long interval){if(lastAttemptAt==0 || now-lastAttemptAt>=interval)submitSnapshotLocked(now);}
    private Map<String,Object> snapshotStateLocked(){
        Map<String,Object> result=snapshot==null?map("items",Collections.emptyList(),"snapshotAt",null):new LinkedHashMap<>(snapshot);
        result.put("computing",snapshotComputing);result.put("snapshotSeq",snapshotSeq);result.put("pendingTargetSeq",pendingTargetSeq);
        result.put("refreshError",refreshError);return result;
    }
    private void submitSnapshotLocked(long now){
        if(snapshotComputing)return;
        long target=snapshotSeq+1;pendingTargetSeq=target;snapshotComputing=true;lastAttemptAt=now;refreshError=null;
        try {snapshotExecutor.execute(()->rebuildSnapshot(target));}
        catch(RuntimeException error){snapshotComputing=false;pendingTargetSeq=0;refreshError=error.getMessage();log.error("OCR同步统计后台任务提交失败",error);}
    }
    private void rebuildSnapshot(long target){
        long started=System.currentTimeMillis();
        try {
            Map<String,Object> fresh=buildSnapshot();
            synchronized(snapshotLock){snapshot=fresh;snapshotSeq=target;refreshError=null;}
            log.info("OCR同步统计后台重算完成 cost={}ms snapshotSeq={}",System.currentTimeMillis()-started,target);
        } catch(Exception error){
            synchronized(snapshotLock){refreshError=error.getMessage()==null?error.getClass().getSimpleName():error.getMessage();}
            log.error("OCR同步统计后台重算失败，保留上次快照",error);
        } finally {synchronized(snapshotLock){snapshotComputing=false;pendingTargetSeq=0;}}
    }
    @javax.annotation.PreDestroy
    public void shutdown(){snapshotExecutor.shutdownNow();}
    private Map<String,Object> buildSnapshot(){
        List<Map<String,Object>> items=new ArrayList<>();
        JsonNode buckets=es.search(map("size",0,"aggs",map("types",map("terms",map("field","product_type","size",20))))).path("aggregations").path("types").path("buckets");
        Map<String,Long> counts=new HashMap<>();for(JsonNode b:buckets)counts.put(b.path("key").asText(),b.path("doc_count").asLong());
        for(int i=0;i<TYPES.length;i++){
            String type=TYPES[i];long total=db.queryForObject("SELECT COUNT(*) FROM ocr_task WHERE product_type=?",Long.class,type);
            List<Map<String,Object>> failures=db.queryForList("SELECT f.task_id FROM ocr_es_sync_failure f JOIN ocr_task t ON t.id=f.task_id WHERE t.product_type=? LIMIT 5001",type);
            long failed=0;for(int n=0;n<failures.size();n+=500){List<Long> ids=new ArrayList<>();for(Map<String,Object> f:failures.subList(n,Math.min(n+500,failures.size())))ids.add(((Number)f.get("task_id")).longValue());Map<Long,JsonNode> found=es.versions(ids);for(Long id:ids)if(!found.containsKey(id)||"_deleted".equals(found.get(id).path("_source").path("product_type").asText()))failed++;}
            long synced=Math.min(total,counts.getOrDefault(type,0L));
            items.add(map("key",type,"name",NAMES[i],"total",total,"synced",synced,"failed",failed,"pending",Math.max(0,total-synced-failed),"failedTruncated",failures.size()>5000));
        }
        return map("items",items,"snapshotAt",java.time.LocalDateTime.now().format(TIME));
    }
    public Map<String,Object> tasks(String type,int page,int size){
        if(type!=null&&!Arrays.asList(TYPES).contains(type))throw new IllegalArgumentException("未知任务类型");
        synchronized(snapshotLock){lastQueryAt=System.currentTimeMillis();}
        int limit=Math.max(1,Math.min(100,size));long skip=(long)(Math.max(1,page)-1)*limit;
        Object query=type==null?map("terms",map("product_type",TYPES)):term("product_type",type);
        Map<String,Object> body=map("query",query,"track_total_hits",true,"size",limit,
                "sort",Collections.singletonList(map("id","desc")),
                "_source",Arrays.asList("id","product_id","product_type","update_time"));
        if(skip+limit<=10000)body.put("from",skip);
        else {
            // 与现有同步统计列表一致：深页使用 search_after，不提高 ES result window。
            while(skip>0){
                int batch=(int)Math.min(500,skip);body.put("size",batch);
                JsonNode response=es.search(body);JsonNode hits=response.path("hits").path("hits");
                if(hits.size()<batch)return map("records",Collections.emptyList(),"total",taskTotal(response));
                body.put("search_after",hits.get(hits.size()-1).get("sort"));skip-=batch;
            }
            body.put("size",limit);
        }
        JsonNode response=es.search(body);long total=taskTotal(response);
        List<Map<String,Object>> rows=new ArrayList<>();
        for(JsonNode hit:response.path("hits").path("hits")){
            JsonNode source=hit.path("_source");
            rows.add(map("id",source.path("id").asLong(),"product_id",source.path("product_id").asLong(),
                    "product_type",source.path("product_type").asText(),"update_time",time(source.get("update_time")),"syncStatus","已同步"));
        }
        return map("records",rows,"total",total);
    }
    private long taskTotal(JsonNode response){
        JsonNode total=response.path("hits").path("total");
        if(!total.isObject()||!"eq".equals(total.path("relation").asText()))throw new IllegalStateException("OCR ES未返回精确总数");
        return total.path("value").asLong();
    }
}
