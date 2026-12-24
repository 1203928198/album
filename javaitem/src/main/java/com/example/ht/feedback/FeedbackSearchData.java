package com.example.ht.feedback;

import com.example.ht.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** Account-scoped history and globally unique, server-reserved product search codes. */
@Service
@RequiredArgsConstructor
public class FeedbackSearchData {
    private final JdbcTemplate jdbc;
    /** Only server-generated ASCII codes may be compared with the ascii_bin code column. */
    public static String normalizedSearchCode(String value) {
        String code = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        return code.matches("S[A-F0-9]{11}") ? code : null;
    }
    private void lock(Long user) {
        if (user == null || user <= 0) throw new BusinessException(401, "请先登录");
        // Duplicate-key UPDATE takes an exclusive lock immediately. INSERT IGNORE
        // followed by FOR UPDATE would upgrade shared locks and can deadlock.
        jdbc.update("INSERT INTO sys_search_user_lock(user_id) VALUES (?) ON DUPLICATE KEY UPDATE user_id=VALUES(user_id)",user);
        jdbc.queryForObject("SELECT user_id FROM sys_search_user_lock WHERE user_id=? FOR UPDATE",Long.class,user);
    }
    @Transactional
    public String reserveCode(Long user) {
        lock(user);
        jdbc.update("DELETE FROM sys_product_search_code WHERE owner_id=? AND state=0 AND reserved_at<DATE_SUB(NOW(),INTERVAL 1 DAY)",user);
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM sys_product_search_code WHERE owner_id=? AND state=0",Integer.class,user);
        if (count != null && count>=20) throw new BusinessException(429,"未使用的搜索码过多，请稍后再试");
        for(int i=0;i<8;i++) {
            String code="S"+UUID.randomUUID().toString().replace("-","").substring(0,11).toUpperCase(Locale.ROOT);
            if(jdbc.update("INSERT IGNORE INTO sys_product_search_code(code,owner_id) VALUES (?,?)",code,user)==1)return code;
        }
        throw new BusinessException(409,"生成失败，请重试");
    }
    /** Must run inside the same transaction as the product insert/update. Null preserves old codes. */
    @Transactional
    public void bindCode(Long product,Long user,String requested) {
        if(requested==null)return;
        lock(user);
        String code=requested.trim().toUpperCase(Locale.ROOT);
        if(!code.matches("S[A-F0-9]{11}"))throw new BusinessException(400,"请使用生成按钮获取有效搜索码");
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT owner_id,product_id,state,reserved_at>=DATE_SUB(NOW(),INTERVAL 1 DAY) AS fresh FROM sys_product_search_code WHERE code=? FOR UPDATE",code);
        if(rows.isEmpty())throw new BusinessException(400,"搜索码不存在，请重新生成");
        Map<String,Object> row=rows.get(0);
        Long owner=((Number)row.get("owner_id")).longValue();
        Object bound=row.get("product_id");int state=((Number)row.get("state")).intValue();
        if(!owner.equals(user) || state==2 || bound!=null && ((Number)bound).longValue()!=product
                || state==0 && ((Number)row.get("fresh")).intValue()!=1)throw new BusinessException(409,"搜索码已占用或过期，请重新生成");
        jdbc.update("UPDATE sys_product_search_code SET product_id=NULL,state=2 WHERE product_id=? AND code<>?",product,code);
        jdbc.update("UPDATE sys_product_search_code SET product_id=?,state=1 WHERE code=?",product,code);
    }
    public Map<Long,String> codesFor(List<Long> products) {
        Map<Long,String> result=new HashMap<>();if(products==null||products.isEmpty())return result;
        for(int i=0;i<products.size();i+=500){
            List<Long> batch=products.subList(i,Math.min(i+500,products.size()));
            String marks=String.join(",",Collections.nCopies(batch.size(),"?"));
            for(Map<String,Object> row:jdbc.queryForList("SELECT product_id,code FROM sys_product_search_code WHERE state=1 AND product_id IN ("+marks+")",batch.toArray()))result.put(((Number)row.get("product_id")).longValue(),String.valueOf(row.get("code")));
        }return result;
    }
    public String codeFor(Long product) {
        List<String> codes=jdbc.queryForList("SELECT code FROM sys_product_search_code WHERE product_id=? AND state=1",String.class,product);
        return codes.isEmpty()?null:codes.get(0);
    }
    public List<String> history(Long user) {
        if(user==null)throw new BusinessException(401,"请先登录");
        return jdbc.queryForList("SELECT keyword FROM sys_user_search_history WHERE user_id=? ORDER BY updated_at DESC,keyword LIMIT 20",String.class,user);
    }
    public static String keyword(String value) {
        String word=value==null?"":value.trim();
        if(word.isEmpty() || word.codePointCount(0,word.length())>100)throw new BusinessException(400,"请输入1至100字的关键词");
        return word;
    }
    @Transactional
    public List<String> remember(Long user,String value) {
        String word=keyword(value);lock(user);
        jdbc.update("INSERT INTO sys_user_search_history(user_id,keyword,updated_at) VALUES (?,?,NOW(6)) ON DUPLICATE KEY UPDATE updated_at=NOW(6)",user,word);
        List<String> keep=history(user);
        String slots=String.join(",",Collections.nCopies(keep.size(),"?"));
        List<Object> args=new ArrayList<>();args.add(user);args.addAll(keep);
        jdbc.update("DELETE FROM sys_user_search_history WHERE user_id=? AND keyword NOT IN ("+slots+")",args.toArray());
        return keep;
    }
    @Transactional
    public List<String> removeHistory(Long user,String value,boolean all) {
        lock(user);
        if(all)jdbc.update("DELETE FROM sys_user_search_history WHERE user_id=?",user);
        else jdbc.update("DELETE FROM sys_user_search_history WHERE user_id=? AND keyword=?",user,keyword(value));
        return history(user);
    }
    public Map<String,Object> related(Long user,String kind,String value,int page,int size) {
        if(user==null)throw new BusinessException(401,"请先登录");
        String word=keyword(value);page=Math.max(1,page);size=Math.max(1,Math.min(50,size));
        List<Object> args=new ArrayList<>();String from,columns;
        if("orders".equals(kind)) {
            columns="o.order_no AS orderNo,o.product_name AS name";
            from=" FROM order_info o WHERE o.deleted=0 AND (o.user_id=? OR o.seller_id=?) AND (o.order_no LIKE ? OR o.product_name LIKE ?)";
            Collections.addAll(args,user,user,"%"+escapeLike(word)+"%","%"+escapeLike(word)+"%");
        } else if("friends".equals(kind) || "customers".equals(kind)) {
            columns="u.id,COALESCE(NULLIF(u.nickname,''),u.username) AS name";
            from=" FROM sys_user u WHERE u.deleted=0 AND u.status=1 AND (";
            if("friends".equals(kind)) {
                from+="EXISTS(SELECT 1 FROM user_follow f WHERE f.follower_id=? AND f.following_id=u.id AND f.status=1)";args.add(user);
            } else {
                from+="EXISTS(SELECT 1 FROM user_follow f WHERE f.following_id=? AND f.follower_id=u.id AND f.status=1) OR EXISTS(SELECT 1 FROM order_info o WHERE o.seller_id=? AND o.user_id=u.id AND o.deleted=0) OR EXISTS(SELECT 1 FROM customer_tag_member m JOIN customer_tag t ON t.id=m.tag_id WHERE t.user_id=? AND m.customer_id=u.id AND m.deleted=0 AND t.deleted=0)";
                Collections.addAll(args,user,user,user);
            }
            from+=") AND (u.nickname LIKE ? OR u.username LIKE ? OR u.phone=? OR EXISTS(SELECT 1 FROM user_follow r WHERE r.follower_id=? AND r.following_id=u.id AND r.status=1 AND r.remark LIKE ?))";
            Collections.addAll(args,"%"+escapeLike(word)+"%","%"+escapeLike(word)+"%",word,user,"%"+escapeLike(word)+"%");
        } else throw new BusinessException(400,"无效的搜索类型");
        Long total=jdbc.queryForObject("SELECT COUNT(*)"+from,Long.class,args.toArray());
        List<Object> paged=new ArrayList<>(args);paged.add(size);paged.add((long)(page-1)*size);
        List<Map<String,Object>> list=jdbc.queryForList("SELECT "+columns+from+" ORDER BY "+("orders".equals(kind)?"o.id":"u.id")+" DESC LIMIT ? OFFSET ?",paged.toArray());
        Map<String,Object> result=new LinkedHashMap<>();result.put("list",list);result.put("total",total);result.put("page",page);result.put("size",size);return result;
    }
    public static String escapeLike(String word) {return word.replace("\\","\\\\").replace("%","\\%").replace("_","\\_");}
}
