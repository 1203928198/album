package com.example.ht.ocrstats;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Historical task aggregates are immutable after their daily archive is published. */
@Deprecated
public class OcrDailySnapshotStore {
    private static final Logger log = LoggerFactory.getLogger(OcrDailySnapshotStore.class);
    private static final DefaultRedisScript<Long> PUBLISH = new DefaultRedisScript<>(
            "if redis.call('get',KEYS[1]) == ARGV[1] then redis.call('set',KEYS[2],ARGV[2]); redis.call('del',KEYS[1]); return 1 else return 0 end", Long.class);
    private static final DefaultRedisScript<Long> UNLOCK = new DefaultRedisScript<>(
            "if redis.call('get',KEYS[1]) == ARGV[1] then return redis.call('del',KEYS[1]) else return 0 end", Long.class);
    private final JdbcTemplate db;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final Map<String, Map<String,Object>> lastGood = new ConcurrentHashMap<>();

    public OcrDailySnapshotStore(JdbcTemplate db, StringRedisTemplate redis, ObjectMapper json) {
        this.db=db; this.redis=redis; this.json=json;
    }

    @SuppressWarnings("unchecked")
    public List<Map<String,Object>> rows(String domain, LocalDate today) {
        Map<String,Object> snapshot=load(key(domain));
        if(snapshot==null) throw new IllegalStateException("OCR历史快照尚未就绪，等待每日00:01或服务启动时生成");
        return (List<Map<String,Object>>)snapshot.get("rows");
    }

    /** One initial baseline; subsequent runs only read unarchived creation dates. */
    public synchronized Map<String,Object> archive(String domain, LocalDate today) {
        String key=key(domain), lock=key+":lock", token=UUID.randomUUID().toString();
        Map<String,Object> before=load(key);
        LocalDate through=today.minusDays(1);
        if(before!=null && !LocalDate.parse(before.get("through").toString()).isBefore(through)) return before;
        boolean acquired=Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(lock,token,Duration.ofMinutes(10)));
        if(!acquired) {
            if(before!=null) return before;
            throw new IllegalStateException("OCR每日历史基线正在生成，请稍后重试");
        }
        try {
            // Recheck after taking the distributed lock: another instance may have just published.
            before=load(key);
            if(before!=null && !LocalDate.parse(before.get("through").toString()).isBefore(through)) return before;
            List<Map<String,Object>> rows=new ArrayList<>();
            if(before==null) {
                rows.addAll(aggregate(domain,null,today));
            } else {
                @SuppressWarnings("unchecked") List<Map<String,Object>> previous=(List<Map<String,Object>>)before.get("rows");
                rows.addAll(previous);
                for(LocalDate day=LocalDate.parse(before.get("through").toString()).plusDays(1);day.isBefore(today);day=day.plusDays(1)) {
                    rows.addAll(aggregate(domain,day,day.plusDays(1)));
                }
            }
            Map<String,Object> snapshot=new LinkedHashMap<>();
            snapshot.put("through",through.toString());snapshot.put("rows",rows);
            Long result=redis.execute(PUBLISH,Arrays.asList(lock,key),token,json.writeValueAsString(snapshot));
            if(!Long.valueOf(1).equals(result)) throw new IllegalStateException("OCR每日快照发布未确认，锁可能已过期");
            lastGood.put(key,snapshot);
            log.info("[OCR每日快照] 归档完成: domain={}, through={}, aggregateRows={}",domain,through,rows.size());
            return snapshot;
        } catch(RuntimeException error) {
            throw error;
        } catch(Exception error) {
            throw new IllegalStateException("OCR每日快照归档失败",error);
        } finally {
            try {redis.execute(UNLOCK,Collections.singletonList(lock),token);}
            catch(Exception error) {log.warn("[OCR每日快照] 释放归档锁失败: domain={}",domain,error);}
        }
    }

    private String key(String domain) {
        if(!"move".equals(domain) && !"transfer".equals(domain)) throw new IllegalArgumentException("OCR统计类型无效");
        return "ocr:admin:daily:v1:"+domain;
    }

    private Map<String,Object> load(String key) {
        try {
            String raw=redis.opsForValue().get(key);
            if(raw!=null) {
                Map<String,Object> value=json.readValue(raw,new TypeReference<Map<String,Object>>(){});
                if(value.get("through")==null || !(value.get("rows") instanceof List)) throw new IllegalStateException("OCR每日快照结构无效");
                LocalDate.parse(value.get("through").toString());
                lastGood.put(key,value);return value;
            }
        } catch(Exception error) {
            Map<String,Object> previous=lastGood.get(key);
            if(previous==null) throw new IllegalStateException("OCR每日快照读取失败",error);
            log.warn("[OCR每日快照] 读取Redis失败，保留本机最近快照: key={}",key,error);
            return previous;
        }
        return lastGood.get(key);
    }

    private List<Map<String,Object>> aggregate(String domain, LocalDate start, LocalDate end) {
        String types="transfer".equals(domain)?"'single_transfer','batch_transfer','auto_transfer'":"'single_move','one_click_move','auto_move'";
        List<Object> params=new ArrayList<>();
        String predicate;
        if(start==null) {predicate="(create_time < ? OR create_time IS NULL)";params.add(end.atStartOfDay());}
        else {predicate="create_time >= ? AND create_time < ?";params.add(start.atStartOfDay());params.add(end.atStartOfDay());}
        String sql="SELECT user_id,product_type,ocr_type,ocr_status,DATE_FORMAT(create_time,'%Y-%m-%d') created_day,"
                +"DATE_FORMAT(create_time,'%Y-%m-%d %H:00') created_hour,DATE_FORMAT(update_time,'%Y-%m-%d') updated_day,"
                +"COUNT(*) n,MAX(update_time) last_at FROM ocr_task FORCE INDEX(idx_ocr_task_type_created) WHERE product_type IN ("+types+") AND "+predicate
                +" GROUP BY user_id,product_type,ocr_type,ocr_status,created_day,created_hour,updated_day";
        List<Map<String,Object>> rows=db.queryForList(sql,params.toArray());
        for(Map<String,Object> row:rows) row.replaceAll((k,v)->v instanceof java.sql.Timestamp?v.toString():v);
        return rows;
    }
}
