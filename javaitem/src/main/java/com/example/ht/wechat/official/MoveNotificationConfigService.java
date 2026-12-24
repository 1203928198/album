package com.example.ht.wechat.official;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.mapper.SystemConfigMapper;
import com.example.ht.newdata.service.SystemConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.util.StringUtils;
import java.util.Collections;
@Service
@RequiredArgsConstructor
public class MoveNotificationConfigService {
 public static final String KEY="move_official_notify_config";
 private final SystemConfigMapper mapper;
 private final SystemConfigService configs;
 private final ObjectMapper json;
 public MoveNotificationConfig load(){
  SystemConfig row=mapper.findByConfigKey(KEY);
  if(row==null || !StringUtils.hasText(row.getConfigValue()))return new MoveNotificationConfig();
  try{return json.readValue(row.getConfigValue(),MoveNotificationConfig.class);}catch(Exception e){throw new IllegalStateException("搬家通知配置格式无效",e);}
 }
 public MoveNotificationConfig get(){
  MoveNotificationConfig c=load();c.setAppSecret(mask(c.getAppSecret()));c.setCallbackToken(mask(c.getCallbackToken()));c.setEncodingAesKey(mask(c.getEncodingAesKey()));c.setInternalToken(mask(c.getInternalToken()));return c;
 }
 private String mask(String s){return StringUtils.hasText(s)?"****":"";}
 private String secret(String s,String old){return "****".equals(s)?old:s;}
 @Transactional(rollbackFor=Exception.class)
 public void save(MoveNotificationConfig c){
  if(c==null)bad("搬家通知配置不能为空");
  MoveNotificationConfig old=load();c.setAppSecret(secret(c.getAppSecret(),old.getAppSecret()));c.setCallbackToken(secret(c.getCallbackToken(),old.getCallbackToken()));c.setEncodingAesKey(secret(c.getEncodingAesKey(),old.getEncodingAesKey()));c.setInternalToken(secret(c.getInternalToken(),old.getInternalToken()));
  if(c.isEnabled() && (!StringUtils.hasText(c.getAppId()) || !StringUtils.hasText(c.getAppSecret()) || !StringUtils.hasText(c.getInternalToken()) || !StringUtils.hasText(c.getTemplateId()) || c.getFields()==null || c.getFields().isEmpty()))bad("请填写AppID、AppSecret、内部调用令牌、模板ID及模板字段");
  if(c.getFields()!=null)for(java.util.Map.Entry<String,String> e:c.getFields().entrySet()){
   if(!StringUtils.hasText(e.getKey()) || !StringUtils.hasText(e.getValue()))bad("模板字段名和内容不能为空");
   java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\{([a-zA-Z][a-zA-Z0-9]*)\\}").matcher(e.getValue());
   while(m.find())if(!java.util.Arrays.asList("taskId","totalCount","successCount","extraMsg","resourceUrl").contains(m.group(1)))bad("模板内容包含未知占位符");
  }
  if(StringUtils.hasText(c.getMiniProgramAppId()) != StringUtils.hasText(c.getMiniProgramPagePath()))bad("小程序AppID和页面路径需同时填写");
  try{java.net.URI uri=java.net.URI.create(c.getJavaitemBaseUrl());if(!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost()==null)bad("Javaitem服务地址无效");}catch(IllegalArgumentException e){bad("Javaitem服务地址无效");}
  SystemConfig row=new SystemConfig();row.setConfigKey(KEY);row.setName("搬家通知配置");row.setGroupData(40);
  try{row.setConfigValue(json.writeValueAsString(c));}catch(Exception e){throw new IllegalStateException("搬家通知配置序列化失败",e);}
  if(!configs.updateSystemConfigBatch(Collections.singletonList(row)))throw new IllegalStateException("搬家通知配置保存失败");
 }
 private void bad(String message){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
}
