package com.example.ht.ocr.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import java.util.*;

/** Resolves the existing document references without registering or re-uploading media. */
@Service
@RequiredArgsConstructor
public class TransferDocumentUrlResolver {
    private final JdbcTemplate jdbc;
    @Value("${sys.file-base-url:}") private String fileBaseUrl;
    @Value("${sys.base-domain:}") private String baseDomain;
    @Value("${cos.bucket-name:${COS_BUCKET_NAME:}}") private String cosBucket;
    @Value("${cos.region:${COS_REGION:}}") private String cosRegion;

    public Map<Long, String> resolve(Collection<Long> ids) {
        if (ids.isEmpty()) return Collections.emptyMap();
        Set<Long> unique = new LinkedHashSet<>(ids);
        for (Long id : unique) {
            if (id == null || id <= 0) throw new IllegalStateException("转存图片文档ID无效");
        }
        String placeholders = String.join(",", Collections.nCopies(unique.size(), "?"));
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id,storage_type,local_key,cos_key,oss_key FROM sys_doc WHERE id IN (" + placeholders + ") "
                        + "AND (status=1 OR status IS NULL) AND (deleted=0 OR deleted IS NULL)", unique.toArray());
        Map<Long, String> urls = new HashMap<>();
        for (Map<String, Object> row : rows) {
            Long id = ((Number) row.get("id")).longValue();
            Object storage = row.get("storage_type");
            int type = storage instanceof Number ? ((Number) storage).intValue() : 0;
            String url = null;
            if (type == 1 && StringUtils.hasText(value(row, "local_key"))) {
                url = localBaseUrl() + "/" + normalizeKey(value(row, "local_key"));
            } else if (type == 2) {
                String key = value(row, "cos_key");
                if (StringUtils.hasText(key)) url = cosUrl(key);
                else {
                    key = value(row, "oss_key");
                    if (StringUtils.hasText(key)) url = absolute(key) ? key : cosUrl(key);
                }
            } else if (type == 3) {
                url = value(row, "oss_key");
            }
            if (StringUtils.hasText(url)) urls.put(id, url);
        }
        for (Long id : unique) {
            if (!StringUtils.hasText(urls.get(id))) {
                throw new IllegalStateException("转存图片文档不存在、失效或无法解析，docId=" + id);
            }
        }
        return urls;
    }

    private String localBaseUrl() {
        if (StringUtils.hasText(fileBaseUrl)) return stripSlash(fileBaseUrl.trim());
        String domain = baseDomain;
        if (!StringUtils.hasText(domain)) {
            List<String> values = jdbc.queryForList("SELECT config_value FROM system_config WHERE config_key='base_domain'", String.class);
            domain = values.isEmpty() ? null : values.get(0);
        }
        if (!StringUtils.hasText(domain)) throw new IllegalStateException("转存图片文件访问域名未配置");
        return stripSlash(domain.trim()) + "/api/files";
    }

    private String cosUrl(String key) {
        if (!StringUtils.hasText(cosBucket) || !StringUtils.hasText(cosRegion)) {
            throw new IllegalStateException("转存COS文档缺少cos.bucket-name/cos.region访问配置");
        }
        return "https://" + cosBucket + ".cos." + cosRegion + ".myqcloud.com/" + normalizeKey(key);
    }
    private static String value(Map<String, Object> row, String key) {
        Object value = row.get(key); return value == null ? null : value.toString();
    }
    private static String normalizeKey(String key) { return key.trim().replace('\\', '/').replaceAll("^/+", ""); }
    private static String stripSlash(String value) { return value.replaceAll("/+$", ""); }
    private static boolean absolute(String value) {
        return value.regionMatches(true, 0, "https://", 0, 8) || value.regionMatches(true, 0, "http://", 0, 7) || value.startsWith("//");
    }
}
