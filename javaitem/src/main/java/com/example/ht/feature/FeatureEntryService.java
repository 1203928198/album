package com.example.ht.feature;

import com.example.ht.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;

/** 全局入口开关；只控制新操作，不停止已有任务、不替代会员/属主权限。 */
@Service
public class FeatureEntryService {
    public static final String CONFIG_KEY = "feature_entry_switches";
    public static final List<String> KEYS = Collections.unmodifiableList(Arrays.asList("materialSync", "oneClickTransfer", "autoTransfer"));
    private final JdbcTemplate db;
    private final ObjectMapper json = new ObjectMapper();
    private volatile Map<String, Boolean> cached;
    private volatile long expiresAt;
    public FeatureEntryService(JdbcTemplate db) { this.db = db; }

    public synchronized Map<String, Boolean> read() {
        if (cached != null && System.currentTimeMillis() < expiresAt) return new LinkedHashMap<>(cached);
        List<String> rows = db.queryForList("SELECT config_value FROM system_config WHERE config_key=?", String.class, CONFIG_KEY);
        Map<String, Boolean> values = new LinkedHashMap<>();
        for (String key : KEYS) values.put(key, true);
        if (!rows.isEmpty()) {
            try {
                JsonNode node = json.readTree(rows.get(0));
                if (node == null || !node.isObject()) throw new IllegalArgumentException("入口配置格式错误");
                for (String key : KEYS) {
                    if (!node.has(key) || !node.get(key).isBoolean()) throw new IllegalArgumentException("入口配置不完整");
                    values.put(key, node.get(key).asBoolean());
                }
            } catch (Exception e) { throw new BusinessException(503, "功能配置暂不可用，请稍后重试"); }
        }
        cached = Collections.unmodifiableMap(values);
        expiresAt = System.currentTimeMillis() + 30000;
        return new LinkedHashMap<>(values);
    }

    public synchronized Map<String, Boolean> save(Map<String, Boolean> values) {
        if (values == null || !values.keySet().equals(new HashSet<>(KEYS)) || values.values().contains(null))
            throw new BusinessException(400, "请完整提交三项入口开关");
        final String raw;
        try { raw = json.writeValueAsString(values); } catch (Exception e) { throw new IllegalArgumentException(e); }
        db.update("INSERT INTO system_config (group_data,name,config_key,config_value,config_desc,create_time,update_time) "
                        + "VALUES (18,?,?,?,?,NOW(),NOW()) ON DUPLICATE KEY UPDATE config_value=VALUES(config_value),update_time=NOW()",
                "功能入口开关", CONFIG_KEY, raw, "素材同步、一键转存、自动转存全局入口控制");
        cached = Collections.unmodifiableMap(new LinkedHashMap<>(values));
        expiresAt = System.currentTimeMillis() + 30000;
        return new LinkedHashMap<>(cached);
    }

    public void requireEnabled(String key) {
        if (!KEYS.contains(key)) throw new IllegalArgumentException("未知入口");
        if (!Boolean.TRUE.equals(read().get(key))) throw new BusinessException(403, "该功能暂未开放");
    }
}
