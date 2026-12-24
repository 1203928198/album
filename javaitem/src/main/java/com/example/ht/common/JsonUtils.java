package com.example.ht.common;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.util.*;

@Slf4j
public class JsonUtils {

    /**
     * 安全地将JSON字符串转换为List<Map<String, Object>>
     * 避免泛型类型擦除问题
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> safeParseToListMap(String jsonStr) {
        if (!StringUtils.hasText(jsonStr) || "[]".equals(jsonStr.trim())) {
            return new ArrayList<>();
        }

        try {
            // 使用原生解析，然后手动转换
            JSONArray jsonArray = JSONUtil.parseArray(jsonStr);
            List<Map<String, Object>> result = new ArrayList<>();

            for (int i = 0; i < jsonArray.size(); i++) {
                JSONObject jsonObject = jsonArray.getJSONObject(i);
                Map<String, Object> map = new HashMap<>();

                // 遍历所有key
                for (String key : jsonObject.keySet()) {
                    Object value = jsonObject.get(key);
                    map.put(key, value);
                }

                result.add(map);
            }

            return result;
        } catch (Exception e) {
            log.warn("解析JSON数组失败: {}", jsonStr, e);
            return new ArrayList<>();
        }
    }

    /**
     * 安全地将JSON字符串转换为Map<String, Object>
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> safeParseToMap(String jsonStr) {
        if (!StringUtils.hasText(jsonStr) || "{}".equals(jsonStr.trim())) {
            return new HashMap<>();
        }

        try {
            // 使用原生解析，然后手动转换
            JSONObject jsonObject = JSONUtil.parseObj(jsonStr);
            Map<String, Object> result = new HashMap<>();

            // 遍历所有key
            for (String key : jsonObject.keySet()) {
                Object value = jsonObject.get(key);
                result.put(key, value);
            }

            return result;
        } catch (Exception e) {
            log.warn("解析JSON对象失败: {}", jsonStr, e);
            return new HashMap<>();
        }
    }

    /**
     * 将对象转换为JSON字符串
     */
    public static String toJsonStr(Object obj) {
        if (obj == null) {
            return "null";
        }
        try {
            return JSONUtil.toJsonStr(obj);
        } catch (Exception e) {
            log.warn("对象转换为JSON失败", e);
            return "{}";
        }
    }
}