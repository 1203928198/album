package com.example.ht.textregex;

import com.example.ht.ocr.service.ImageContactRules;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Shared settings; unconfigured groups retain the caller's original code rules. */
@Service
public class TextRegexConfigService {
    public static final String CONFIG_KEY = "text_regex_rules";
    public static final List<String> GROUPS = Collections.unmodifiableList(Arrays.asList(
            "contactMask", "priceMask", "priceExtract", "imageContact", "barcodeExtract", "productCodeExtract"));
    private static final ObjectMapper JSON = new ObjectMapper();
    private final JdbcTemplate db;
    private final LongSupplier clock;
    private volatile Snapshot snapshot;

    private static class Snapshot {
        final Map<String,List<String>> rules;
        final Map<String,List<Pattern>> compiled;
        final long expires;
        final ImageContactRules.Rules imageRules;
        Snapshot(Map<String,List<String>> rules, Map<String,List<Pattern>> compiled, long expires) {
            this.rules=rules; this.compiled=compiled; this.expires=expires;
            List<Pattern> image=compiled.get("imageContact");
            this.imageRules=image==null?ImageContactRules.defaults():new ImageContactRules.Rules(image);
        }
    }
    @Autowired public TextRegexConfigService(JdbcTemplate db) { this(db, System::currentTimeMillis); }
    TextRegexConfigService(JdbcTemplate db, LongSupplier clock) { this.db=db; this.clock=clock; }

    public List<Pattern> patterns(String group, List<Pattern> defaults) {
        if (!GROUPS.contains(group)) throw new IllegalArgumentException("未知正则分组: "+group);
        List<Pattern> configured=current().compiled.get(group);
        return configured==null ? defaults : configured;
    }
    public ImageContactRules.Rules imageContactRules() { return current().imageRules; }
    public Map<String,List<String>> readRules() { return current().rules; }
    public synchronized void invalidate() { snapshot=null; }

    private Snapshot current() {
        Snapshot value=snapshot;
        if (value!=null && clock.getAsLong()<value.expires) return value;
        synchronized(this) {
            value=snapshot;
            if (value!=null && clock.getAsLong()<value.expires) return value;
            List<String> values=db.queryForList("SELECT config_value FROM system_config WHERE config_key=?",String.class,CONFIG_KEY);
            Map<String,List<String>> rules=values.isEmpty() ? defaultRules() : decode(values.get(0));
            value=new Snapshot(rules,compile(rules),clock.getAsLong()+300000);
            snapshot=value;
            return value;
        }
    }
    public static Map<String,List<String>> defaultRules() {
        Map<String,List<String>> rules=new LinkedHashMap<>();
        for (String group:GROUPS) rules.put(group,null);
        return Collections.unmodifiableMap(rules);
    }
    public static String encode(Map<String,List<String>> rules) {
        compile(rules);
        try {
            String raw=JSON.writeValueAsString(rules);
            if (raw.getBytes(StandardCharsets.UTF_8).length>60000) throw new IllegalArgumentException("正则配置总长度超过限制");
            return raw;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("正则配置格式错误",e);
        }
    }
    private static Map<String,List<String>> decode(String raw) {
        try {
            JsonNode node=JSON.readTree(raw);
            if (node==null || !node.isObject()) throw new IllegalArgumentException("正则配置分组不完整");
            Iterator<String> names=node.fieldNames();
            while(names.hasNext()) if(!GROUPS.contains(names.next())) throw new IllegalArgumentException("未知正则分组");
            Map<String,List<String>> rules=new LinkedHashMap<>();
            for (String group:GROUPS) {
                JsonNode value=node.get(group);
                // 兼容历史三/四组配置；新增提取规则缺失时保留代码默认值。
                if (value==null && Arrays.asList("imageContact", "barcodeExtract", "productCodeExtract").contains(group)) { rules.put(group,null); continue; }
                if (value==null) throw new IllegalArgumentException("缺少正则分组: "+group);
                if (value.isNull()) { rules.put(group,null); continue; }
                if (!value.isArray()) throw new IllegalArgumentException(label(group)+"必须为规则列表");
                List<String> list=new ArrayList<>();
                for (JsonNode item:value) {
                    if (!item.isTextual()) throw new IllegalArgumentException(label(group)+"规则必须为字符串");
                    list.add(item.textValue());
                }
                rules.put(group,Collections.unmodifiableList(list));
            }
            return Collections.unmodifiableMap(rules);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("已保存的正则配置格式错误",e);
        }
    }
    private static Map<String,List<Pattern>> compile(Map<String,List<String>> rules) {
        if (rules==null || !rules.keySet().equals(new HashSet<>(GROUPS))) throw new IllegalArgumentException("请完整提交全部六组正则配置，请刷新设置页后重试");
        Map<String,List<Pattern>> compiled=new LinkedHashMap<>();
        for (String group:GROUPS) {
            List<String> list=rules.get(group);
            if (list==null) { compiled.put(group,null); continue; }
            if (list.isEmpty() || list.size()>32) throw new IllegalArgumentException(label(group)+"需配置1至32条规则");
            List<Pattern> patterns=new ArrayList<>();
            for (int i=0;i<list.size();i++) {
                String regex=list.get(i), location=label(group)+"第"+(i+1)+"条";
                if (regex==null || regex.trim().isEmpty() || regex.length()>2048) throw new IllegalArgumentException(location+"不能为空且长度不能超过2048");
                try {
                    Pattern pattern=Pattern.compile(regex);
                    if (Arrays.asList("priceExtract", "barcodeExtract", "productCodeExtract").contains(group)
                            && pattern.matcher("").groupCount()<1) throw new IllegalArgumentException(location+"必须包含捕获组，提取第1组内容");
                    patterns.add(pattern);
                } catch (PatternSyntaxException e) { throw new IllegalArgumentException(location+"正则错误: "+e.getDescription()); }
            }
            compiled.put(group,Collections.unmodifiableList(patterns));
        }
        return Collections.unmodifiableMap(compiled);
    }
    private static String label(String group) {
        if ("barcodeExtract".equals(group)) return "条形码识别";
        if ("productCodeExtract".equals(group)) return "货号识别";
        return "imageContact".equals(group)?"图片联系方式匹配": "contactMask".equals(group)?"文案联系方式屏蔽": "priceMask".equals(group)?"描述价格屏蔽":"描述价格提取";
    }
}
