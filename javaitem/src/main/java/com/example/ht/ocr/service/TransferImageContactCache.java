package com.example.ht.ocr.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.util.DigestUtils;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Successful image decisions use a shared versioned hash for the unified contact rules. */
@Service
@Slf4j
@RequiredArgsConstructor
public class TransferImageContactCache {
 private final JdbcTemplate jdbc;
 private final StringRedisTemplate redis;
 private String hash(String value) {return DigestUtils.md5DigestAsHex(value.getBytes(StandardCharsets.UTF_8));}
 @Transactional(propagation=Propagation.NOT_SUPPORTED)
 public TransferImageTextReader.ImageResult find(String url) {return find(url,ImageContactRules.defaults().getCachePrefix());}
 @Transactional(propagation=Propagation.NOT_SUPPORTED)
 public TransferImageTextReader.ImageResult find(String url,String policy) {
  return findHash(hash(policy+url));
 }
 private TransferImageTextReader.ImageResult findHash(String hash) {
  try {
   String value=redis.opsForValue().get("ocr:contact:"+hash);
   if("1".equals(value)) return cached(true,null);
   if("0".equals(value)) return cached(false,null);
  } catch(RuntimeException error) {log.warn("转存OCR缓存读取失败 redis hash={}, type={}",hash,error.getClass().getSimpleName());}
  try {
   List<Map<String,Object>> rows=jdbc.queryForList("SELECT is_contact,qr_data FROM image_contact_result WHERE url_hash=?",hash);
   if(!rows.isEmpty()) {
    Map<String,Object> row=rows.get(0);Object value=row.get("is_contact");
    boolean contact=Boolean.TRUE.equals(value)||(value instanceof Number&&((Number)value).intValue()==1);
    boolean negative=Boolean.FALSE.equals(value)||(value instanceof Number&&((Number)value).intValue()==0);
    if(!contact&&!negative) return null;
    String qr=row.get("qr_data")==null?null:String.valueOf(row.get("qr_data"));
    populateRedis(hash,contact);return cached(contact,qr);
   }
  } catch(RuntimeException error) {log.warn("转存OCR缓存读取失败 database hash={}, type={}",hash,error.getClass().getSimpleName());}
  return null;
 }
 @Transactional(propagation=Propagation.NOT_SUPPORTED)
 public void put(String url,TransferImageTextReader.ImageResult result) {put(url,result,ImageContactRules.defaults().getCachePrefix());}
 @Transactional(propagation=Propagation.NOT_SUPPORTED)
 public void put(String url,TransferImageTextReader.ImageResult result,String policy) {
  String hash=hash(policy+url);
  try {
   jdbc.update("INSERT INTO image_contact_result(url_hash,image_url,is_contact,qr_data) VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE is_contact=VALUES(is_contact),qr_data=VALUES(qr_data)",
     hash,url,result.isHitContact(),result.getQrData().isEmpty()?null:String.join(";",result.getQrData()));
  } catch(RuntimeException error) {log.warn("转存OCR缓存写入失败 database hash={}, type={}",hash,error.getClass().getSimpleName());}
  populateRedis(hash,result.isHitContact());
 }
 private void populateRedis(String hash,boolean contact) {
  try {redis.opsForValue().set("ocr:contact:"+hash,contact?"1":"0",3,TimeUnit.DAYS);}
  catch(RuntimeException error) {log.warn("转存OCR缓存写入失败 redis hash={}, type={}",hash,error.getClass().getSimpleName());}
 }
 private TransferImageTextReader.ImageResult cached(boolean contact,String qr) {
  return new TransferImageTextReader.ImageResult("",contact,qr==null||qr.isEmpty()?Collections.emptyList():Arrays.asList(qr.split(";")),true);
 }
}
