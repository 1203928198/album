package com.example.ht.ocrstats;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import java.time.*;import java.util.*;import java.util.concurrent.*;import java.util.function.Supplier;
import org.springframework.util.DigestUtils;

/** Filtered detail-count cache. Page reads reuse existing values without periodic refresh. */
@Deprecated
public class StatsSnapshotCache {
 private static final Logger log=LoggerFactory.getLogger(StatsSnapshotCache.class);
 private static final DefaultRedisScript<Long> PUBLISH=new DefaultRedisScript<>("if redis.call('get',KEYS[1]) == ARGV[1] then redis.call('set',KEYS[2],ARGV[2],'EX',172800); redis.call('del',KEYS[1]); return 1 else return 0 end",Long.class);
 private static final DefaultRedisScript<Long> UNLOCK=new DefaultRedisScript<>("if redis.call('get',KEYS[1]) == ARGV[1] then return redis.call('del',KEYS[1]) else return 0 end",Long.class);
 private final StringRedisTemplate redis;private final ObjectMapper json;private final Executor executor;
 private final Clock clock;
 private final Map<String,Entry> entries=new ConcurrentHashMap<>();
 private static class Entry { volatile Map<String,Object> value;volatile Supplier<Map<String,Object>> loader;String day;volatile long touched,generatedAt;volatile boolean pinned;final java.util.concurrent.atomic.AtomicBoolean refreshing=new java.util.concurrent.atomic.AtomicBoolean(); }
 @Autowired public StatsSnapshotCache(StringRedisTemplate redis,ObjectMapper json,@Qualifier("ocrStatsQueryExecutor") Executor executor){this(redis,json,executor,Clock.systemUTC());}
 StatsSnapshotCache(StringRedisTemplate redis,ObjectMapper json,Executor executor,Clock clock){this.redis=redis;this.json=json;this.executor=executor;this.clock=clock;}
 private String day(){return LocalDate.now(clock.withZone(ZoneId.of("Asia/Shanghai"))).toString();}
 public Map<String,Object> historical(String scope,List<?> parameters,Supplier<Map<String,Object>> loader,boolean force) {
  try {
   String today=day();String key="ocr:admin:history:v3:"+scope+":"+today+":"+DigestUtils.md5DigestAsHex(json.writeValueAsBytes(parameters));
   Entry e;
   synchronized(entries){
    e=entries.get(key);
    if(e==null){
     if(entries.size()>=128){String oldest=entries.entrySet().stream().filter(x->!x.getValue().pinned).min(Comparator.comparingLong(x->x.getValue().touched)).map(Map.Entry::getKey).orElse(null);if(oldest!=null)entries.remove(oldest);}
     e=new Entry();e.day=today;entries.put(key,e);
    }
    e.loader=loader;e.touched=clock.millis();if(force)e.pinned=true;
   }
   Map<String,Object> existing=load(key,e);
   if(!force && existing!=null)return existing;
   return calculate(key,e,force);
  }catch(RuntimeException error){throw error;}catch(Exception error){throw new IllegalStateException("Cannot read OCR historical statistics",error);}
 }
 @SuppressWarnings("unchecked") private Map<String,Object> load(String key,Entry e) {
  try{String raw=redis.opsForValue().get(key);if(raw!=null){Map<String,Object> env=json.readValue(raw,new TypeReference<Map<String,Object>>(){});if(env.get("data") instanceof Map){e.value=(Map<String,Object>)env.get("data");e.generatedAt=env.get("generatedAt")==null?0:Instant.parse(env.get("generatedAt").toString()).toEpochMilli();}}}
  catch(Exception error){log.warn("[OCR历史统计] Redis读取失败，使用本进程历史结果: key={}",key,error);}
  return e.value;
 }
 private Map<String,Object> calculate(String key,Entry e,boolean force) {
  synchronized(e){
   if(!force && e.value!=null)return e.value;
   String token=UUID.randomUUID().toString(),lock=key+":lock";boolean acquired=false;
   try {
    acquired=Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(lock,token,Duration.ofMinutes(10)));
    if(!acquired){
     if(e.value!=null)return e.value;
     for(int i=0;i<300;i++){Thread.sleep(100);Map<String,Object> value=load(key,e);if(value!=null)return value;}
     throw new IllegalStateException("OCR historical statistics warmup did not finish");
    }
    Map<String,Object> value=e.loader.get();if(value==null)throw new IllegalStateException("Historical aggregate returned null");
    Map<String,Object> env=new LinkedHashMap<>();env.put("data",value);long generatedAt=clock.millis();env.put("generatedAt",Instant.ofEpochMilli(generatedAt).toString());
    Long published=redis.execute(PUBLISH,Arrays.asList(lock,key),token,json.writeValueAsString(env));
    if(!Long.valueOf(1).equals(published))throw new IllegalStateException("Historical statistics lock expired");
    e.generatedAt=generatedAt;e.value=value;return value;
   }catch(Exception error){
    if(error instanceof InterruptedException)Thread.currentThread().interrupt();
    log.error("[OCR历史统计] 刷新失败，保留原历史结果: key={}",key,error);
    if(e.value!=null)return e.value;
    throw new IllegalStateException("Cannot generate OCR historical statistics",error);
   }finally{if(acquired)try{redis.execute(UNLOCK,Collections.singletonList(lock),token);}catch(Exception error){log.warn("[OCR历史统计] 释放锁失败",error);}}
  }
 }
 private void refresh(String key,Entry e){
  if(!e.refreshing.compareAndSet(false,true))return;
  try{executor.execute(()->{try{calculate(key,e,true);}catch(RuntimeException error){log.warn("[OCR历史统计] 后台刷新未完成: key={}",key,error);}finally{e.refreshing.set(false);}});}
  catch(RuntimeException error){e.refreshing.set(false);log.warn("[OCR历史统计] 无法提交刷新: key={}",key,error);}
 }
 public void refreshRegistered() {
  String today=day();
  entries.forEach((key,e)->{
   if(!today.equals(e.day)||(!e.pinned&&clock.millis()-e.touched>3600000L))entries.remove(key,e);
   else refresh(key,e);
  });
 }
}
