package com.example.ht.syncstats;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import static com.example.ht.ocrstats.OcrTaskEsClient.map;

/** Canal 与离线维护使用相同表白名单、主键覆盖及删除标记。 */
@Service
public class AutoSyncProjection {
    public static final Map<String,String> COLUMNS;
    static {
        Map<String,String> columns=new LinkedHashMap<>();
        columns.put("shop_sync_item","id,event_key,source_version,target_product_id,rule_id,source_shop_id,target_shop_id,source_product_id,sync_type,sync_log_id,product_name,description,main_image,main_image_doc_id,status,create_time,process_time,complete_time,error_msg");
        columns.put("shop_sync_rule","id,user_id,source_shop_id,source_shop_name,enable_new_product_sync,enable_delete_sync,enable_auto_update,sync_status,last_sync_time,create_time");
        columns.put("sys_user","id,username,nickname,avatar_url,avatar_doc_id,deleted");
        COLUMNS=Collections.unmodifiableMap(columns);
    }
    private final JdbcTemplate db;private final AutoSyncEsClient es;
    public AutoSyncProjection(JdbcTemplate db,AutoSyncEsClient es){this.db=db;this.es=es;}
    public void reconcile(String table,Collection<Long> input) {
        es.index(table);Set<Long> remaining=new LinkedHashSet<>(input);
        if(remaining.size()>500)throw new IllegalArgumentException("自动转存维护每批最多500条");
        for(int attempt=0;attempt<3&&!remaining.isEmpty();attempt++) {
            Map<Long,JsonNode> versions=es.get(table,remaining);
            String columns=COLUMNS.get(table);
            List<Map<String,Object>> rows=db.queryForList("SELECT "+columns+" FROM "+table+" WHERE id IN ("+String.join(",",Collections.nCopies(remaining.size(),"?"))+")",remaining.toArray());
            List<Map<String,Object>> documents=new ArrayList<>();Set<Long> removed=new LinkedHashSet<>(remaining);
            for(Map<String,Object> row:rows) {
                Long id=((Number)row.get("id")).longValue();removed.remove(id);
                Map<String,Object> document=new LinkedHashMap<>();
                for(Map.Entry<String,Object> field:row.entrySet()) {
                    Object value=field.getValue();
                    if(value instanceof Timestamp)value=((Timestamp)value).toLocalDateTime().toString();
                    else if(value instanceof LocalDateTime)value=value.toString();
                    if(Arrays.asList("sync_status","status","sync_type","deleted").contains(field.getKey()) && value instanceof Boolean)
                        value=((Boolean)value)?1:0;
                    document.put(field.getKey(),value);
                }
                for(String field:Arrays.asList("nickname","username","source_shop_name","description"))if(row.get(field)!=null)document.put(field+"_search",com.example.ht.ocrstats.OcrTaskEsClient.fold(row.get(field).toString()));
                for(String field:Arrays.asList("id","user_id","source_shop_id"))if(row.get(field)!=null)document.put(field+"_text",row.get(field).toString());
                document.put("_deleted",false);documents.add(document);
            }
            for(Long id:removed)documents.add(map("id",id,"_deleted",true));
            remaining=es.bulk(table,documents,versions);
        }
        if(!remaining.isEmpty())throw new IllegalStateException("自动转存 ES 记录写入未完成: "+table+" count="+remaining.size());
    }
}
