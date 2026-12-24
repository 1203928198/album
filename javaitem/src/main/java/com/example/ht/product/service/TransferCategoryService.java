package com.example.ht.product.service;
import cn.hutool.json.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.*;
@Service
@RequiredArgsConstructor
public class TransferCategoryService {
 private final JdbcTemplate jdbc;
 public boolean wouldChange(String currentJson,String sourceJson,Long sourceUser,Long targetUser,String strategy,String customJson) {
  try {return !Objects.equals(currentJson,copy(sourceJson,sourceUser,targetUser,strategy,customJson,false));}
  catch(MissingCategory needed) {return true;}
 }
 private static final class MissingCategory extends RuntimeException { }
 public String copy(String sourceJson,Long sourceUser,Long targetUser,String strategy,String customJson) {
  return copy(sourceJson,sourceUser,targetUser,strategy,customJson,true);
 }
 public static String normalizeCategoryStrategy(String raw) {
  String strategy=raw==null?"":raw.trim();
  if(Arrays.asList("custom","自定义分类","自定义标签").contains(strategy)) return "custom";
  if(Arrays.asList("copyFriendLevel","copy_friend_level","复制好友一二级分类","复制好友1-2级分类","复制好友1–2级分类").contains(strategy)) return "copyFriendLevel";
  // 历史组合规则继续按原含义执行，前端不再提供此选项。
  if(Arrays.asList("merge","复制好友分类和自定义分类","复制好友标签和自定义标签","copyAndCustom","copyFriendAndCustom","copy_and_custom").contains(strategy)) return "merge";
  if("clear".equals(strategy)) return "clear";
  return "copy";
 }
 private String copy(String sourceJson,Long sourceUser,Long targetUser,String strategy,String customJson,boolean createMissing) {
  strategy=normalizeCategoryStrategy(strategy);
  if ("clear".equals(strategy)) return "[]";
  boolean custom="custom".equals(strategy)||"自定义分类".equals(strategy);
  boolean merge="merge".equals(strategy);
  boolean hierarchy="copyFriendLevel".equals(strategy)||merge;
  LinkedHashMap<Long,JSONObject> result=new LinkedHashMap<>();
  if(!custom && sourceJson!=null && !sourceJson.trim().isEmpty()) {
   for(Object raw:JSONUtil.parseArray(sourceJson)) {
    Long id=raw instanceof Number?((Number)raw).longValue():JSONUtil.parseObj(raw).getLong("id");
    if(id==null) throw new IllegalArgumentException("来源分类缺少ID");
    List<Map<String,Object>> rows=jdbc.queryForList("SELECT id,parent_id,category_name,category_icon,level FROM product_category WHERE id=? AND user_id=?",id,sourceUser);
    if(rows.isEmpty()) throw new IllegalStateException("来源分类不存在: "+id);
    Map<String,Object> row=rows.get(0);Long parent=0L;
    Object parentId=row.get("parent_id");
    if(hierarchy && parentId instanceof Number && ((Number)parentId).longValue()>0) {
     List<Map<String,Object>> parents=jdbc.queryForList("SELECT id,parent_id,category_name,category_icon,level FROM product_category WHERE id=? AND user_id=?",((Number)parentId).longValue(),sourceUser);
     if(parents.isEmpty()) throw new IllegalStateException("来源一级分类不存在");
     parent=ensureCategory(targetUser,0L,parents.get(0),1,createMissing);
     JSONObject item=new JSONObject();item.set("id",parent);result.put(parent,item);
    }
    if(!hierarchy && row.get("level") instanceof Number && ((Number)row.get("level")).intValue()==1
       && !(parentId instanceof Number && ((Number)parentId).longValue()>0)) {
     Integer children=jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM product_category WHERE user_id=? AND parent_id=?)",Integer.class,sourceUser,id);
     if(children!=null && children>0) continue;
    }
    // 普通复制的叶子分类平铺为二级；完整复制保留一级分组和二级分类。
    int level=hierarchy && parent==0L
            ? (row.get("level") instanceof Number?((Number)row.get("level")).intValue():1):2;
    Long targetId=ensureCategory(targetUser,parent,row,level,createMissing);JSONObject item=new JSONObject();item.set("id",targetId);result.put(targetId,item);
   }
  }
  if((custom||merge) && customJson!=null && !customJson.trim().isEmpty()) {
   for(Object raw:JSONUtil.parseArray(customJson)) {
    JSONObject item=raw instanceof Number?new JSONObject().set("id",((Number)raw).longValue()):JSONUtil.parseObj(raw);
    Long id=item.getLong("id");if(id==null) throw new IllegalArgumentException("自定义分类缺少ID");result.put(id,item);
   }
  }
  return JSONUtil.toJsonStr(result.values());
 }
 private Long ensureCategory(Long user,Long parent,Map<String,Object> source,int level,boolean createMissing) {
  String name=String.valueOf(source.get("category_name"));
  List<Long> existing=jdbc.queryForList("SELECT id FROM product_category WHERE user_id=? AND parent_id=? AND category_name=? AND level=? ORDER BY id LIMIT 1",Long.class,user,parent,name,level);
  if(!existing.isEmpty()) return existing.get(0);
  if(!createMissing) throw new MissingCategory();
  GeneratedKeyHolder key=new GeneratedKeyHolder();
  jdbc.update(connection->{PreparedStatement statement=connection.prepareStatement("INSERT INTO product_category(user_id,parent_id,category_name,category_icon,sort_order,level,status,create_time,update_time) VALUES(?,?,?,?,0,?,1,NOW(),NOW())",Statement.RETURN_GENERATED_KEYS);
   statement.setLong(1,user);statement.setLong(2,parent);statement.setString(3,name);statement.setObject(4,source.get("category_icon"));statement.setInt(5,level);return statement;},key);
  if(key.getKey()==null) throw new IllegalStateException("复制分类失败");return key.getKey().longValue();
 }
}
