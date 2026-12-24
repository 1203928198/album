package com.example.ht.ocres;

import com.example.ht.ocrstats.OcrTaskEsClient;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

/** Reconciliation is shared by live deliveries, retries and bounded backfills. */
@Service
public class OcrTaskSynchronizer {
    private final JdbcTemplate db;
    private final OcrTaskEsClient es;
    private final Map<Long,TaskLock> locks=new HashMap<>();
    private static class TaskLock {final ReentrantLock lock=new ReentrantLock();int users;}
    public OcrTaskSynchronizer(JdbcTemplate db,OcrTaskEsClient es){this.db=db;this.es=es;}
    public Set<Long> reconcile(Collection<Long> taskIds) {
        List<Long> ids=new ArrayList<>(new TreeSet<>(taskIds));if(ids.isEmpty())return Collections.emptySet();
        if(ids.size()>500)throw new IllegalArgumentException("OCR同步每批最多500个任务");
        List<TaskLock> acquired=new ArrayList<>();
        for(Long id:ids){TaskLock lock;synchronized(locks){lock=locks.computeIfAbsent(id,key->new TaskLock());lock.users++;}lock.lock.lock();acquired.add(lock);}
        try {
            // Read ES CAS tokens BEFORE SQL. A concurrent later write makes this bulk fail, never overwrite.
            Map<Long,JsonNode> versions=es.versions(ids);
            String columns="id,user_id,product_id,product_old_id,product_name,product_description,product_cover_image,product_link,product_type,ocr_type,ocr_status,fail_reason,create_time,update_time";
            List<Map<String,Object>> rows=db.queryForList("SELECT "+columns+" FROM ocr_task WHERE id IN ("+String.join(",",Collections.nCopies(ids.size(),"?"))+")",ids.toArray());
            Set<Long> removed=new LinkedHashSet<>(ids);List<Map<String,Object>> documents=new ArrayList<>();
            for(Map<String,Object> row:rows){
                long id=((Number)row.get("id")).longValue();String type=Objects.toString(row.get("product_type"),"");
                if(!OcrTaskQueues.TYPES.contains(type))continue;
                Map<String,Object> document=new LinkedHashMap<>(row);removed.remove(id);
                if(document.get("ocr_status")==null)document.put("ocr_status","pending");
                for(String field:Arrays.asList("create_time","update_time"))document.put(field,OcrTaskEsClient.epoch(document.get(field)));
                for(String field:Arrays.asList("product_name","product_description"))document.put(field+"_search",row.get(field)==null?null:OcrTaskEsClient.fold(row.get(field).toString()));
                documents.add(document);
            }
            return es.bulk(documents,removed,versions);
        } finally {
            for(int i=ids.size()-1;i>=0;i--){TaskLock lock=acquired.get(i);lock.lock.unlock();synchronized(locks){if(--lock.users==0)locks.remove(ids.get(i));}}
        }
    }
}
