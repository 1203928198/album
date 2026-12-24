package com.example.ht.shop.dto;

import java.nio.file.Path;

/**
 * 店铺背景图资源解析结果。
 *
 * 本地文件存在时直接返回二进制；开发环境未同步 uploads 时，
 * 可以通过 fallbackUrl 回退到配置的公网文件域名。
 */
public class ShopBackgroundResource {
    private final Path filePath;
    private final String contentType;
    private final String fallbackUrl;
    private final String version;

    public ShopBackgroundResource(Path filePath, String contentType, String fallbackUrl, String version) {
        this.filePath = filePath;
        this.contentType = contentType;
        this.fallbackUrl = fallbackUrl;
        this.version = version;
    }

    public Path getFilePath() {
        return filePath;
    }

    public String getContentType() {
        return contentType;
    }

    public String getFallbackUrl() {
        return fallbackUrl;
    }

    public String getVersion() {
        return version;
    }

    public boolean hasLocalFile() {
        return filePath != null;
    }
}
