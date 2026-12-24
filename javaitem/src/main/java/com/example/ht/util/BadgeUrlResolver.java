package com.example.ht.util;

import com.example.ht.newdata.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** 支付/代理商图标使用可访问地址，禁止把磁盘路径直接下发给客户端。 */
@Component
@RequiredArgsConstructor
public class BadgeUrlResolver {
    private final SystemConfigService config;

    public String resolve(String value) {
        if (!StringUtils.hasText(value)) return null;
        String url = value.trim().replace('\\', '/');
        if (url.startsWith("//")) url = "https:" + url;
        if (url.matches("(?i)^https?://[^/\\s]+(?:/[^\\s]*)?$")) return url;
        if (url.matches("^[A-Za-z]:/.*") || url.contains(":") || url.contains("..")
                || url.startsWith("/home/") || url.startsWith("/var/") || url.matches(".*\\s+.*")) return null;
        String key = url.replaceFirst("^/+", "");
        // 按实际路径只读一次所需配置；绝对URL在上方直接返回，不给列表增加域名查询。
        if (key.startsWith("api/files/")) return join(config.getFileBaseUrl(), key.substring(10));
        if (key.startsWith("files/")) return join(config.getFileBaseUrl(), key.substring(6));
        if (key.startsWith("api/") || key.startsWith("uploads/") || key.startsWith("static/")) return join(config.getBaseDomain(), key);
        return join(config.getFileBaseUrl(), key);
    }

    private String join(String base, String key) {
        if (!StringUtils.hasText(base) || !base.matches("(?i)^https?://[^\\s]+$")) return null;
        return base.replaceAll("/+$", "") + "/" + key;
    }
}
