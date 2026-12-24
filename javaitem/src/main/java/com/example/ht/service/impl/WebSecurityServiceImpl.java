package com.example.ht.service.impl;

import com.example.ht.service.WebSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Web 安全增强服务实现类
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
public class WebSecurityServiceImpl implements WebSecurityService {

    @Value("${file.upload.path:./uploads}")
    private String uploadPath;

    @Value("${web.security.allowed-domains:localhost,127.0.0.1}")
    private String allowedDomains;

    @Value("${web.security.enable-referer-check:true}")
    private boolean enableRefererCheck;

    // 可安全内联预览的文件类型
    private static final Set<String> SAFE_INLINE_TYPES = new HashSet<>(Arrays.asList(
        "image/jpeg", "image/png", "image/gif", "image/webp", "image/bmp",
        "text/plain", "application/pdf"
    ));

    // 危险的 Content-Type，强制下载
    private static final Set<String> DANGEROUS_CONTENT_TYPES = new HashSet<>(Arrays.asList(
        "text/html", "application/javascript", "text/javascript",
        "application/x-javascript", "text/vbscript", "application/x-shockwave-flash",
        "application/x-msdownload", "application/x-executable"
    ));

    // 安全的扩展名与 Content-Type 映射
    private static final Map<String, String> SAFE_CONTENT_TYPE_MAPPING = new HashMap<>();
    static {
        // 图片类型
        SAFE_CONTENT_TYPE_MAPPING.put(".jpg", "image/jpeg");
        SAFE_CONTENT_TYPE_MAPPING.put(".jpeg", "image/jpeg");
        SAFE_CONTENT_TYPE_MAPPING.put(".png", "image/png");
        SAFE_CONTENT_TYPE_MAPPING.put(".gif", "image/gif");
        SAFE_CONTENT_TYPE_MAPPING.put(".webp", "image/webp");
        SAFE_CONTENT_TYPE_MAPPING.put(".bmp", "image/bmp");

        // 文档类型
        SAFE_CONTENT_TYPE_MAPPING.put(".pdf", "application/pdf");
        SAFE_CONTENT_TYPE_MAPPING.put(".txt", "text/plain");
        SAFE_CONTENT_TYPE_MAPPING.put(".md", "text/plain");

        // 音视频类型
        SAFE_CONTENT_TYPE_MAPPING.put(".mp4", "video/mp4");
        SAFE_CONTENT_TYPE_MAPPING.put(".mp3", "audio/mpeg");
        SAFE_CONTENT_TYPE_MAPPING.put(".wav", "audio/wav");

        // 压缩文件（强制下载）
        SAFE_CONTENT_TYPE_MAPPING.put(".zip", "application/octet-stream");
        SAFE_CONTENT_TYPE_MAPPING.put(".rar", "application/octet-stream");
        SAFE_CONTENT_TYPE_MAPPING.put(".7z", "application/octet-stream");
    }

    // 文件名危险字符模式
    private static final Pattern UNSAFE_FILENAME_PATTERN = Pattern.compile(
        "[\\\\/:*?\"<>|\\x00-\\x1f\\x7f]"
    );

    @Override
    public ResponseEntity<byte[]> secureFileResponse(String filePath, HttpServletRequest request) {
        try {
            // 检查是否是视频快照请求（x-oss-process=video/snapshot）
            String queryString = request.getQueryString();
            boolean isVideoSnapshot = (queryString != null && queryString.contains("x-oss-process=video/snapshot"));

            // 1. 验证 Referer（如果启用）
            if (enableRefererCheck && !validateReferer(request)) {
                log.warn("Referer validation failed for file: {}", filePath);
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }

            // 2. 验证文件路径安全性
            Path requestedPath = Paths.get(uploadPath, filePath).normalize();
            Path uploadBasePath = Paths.get(uploadPath).normalize();

            if (!requestedPath.startsWith(uploadBasePath)) {
                log.warn("Path traversal attack detected: {}", filePath);
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }

            // 3. 检查文件是否存在
            if (!Files.exists(requestedPath)) {
                return ResponseEntity.notFound().build();
            }

            // 4. 如果是视频快照请求，返回静态封面图片
            if (isVideoSnapshot) {
                String fileName = requestedPath.getFileName().toString();
                String extension = getFileExtension(fileName).toLowerCase();

                // 检查是否是视频文件
                if (Arrays.asList(".mp4", ".mov", ".avi", ".wmv", ".flv").contains(extension)) {
                    log.info("视频快照请求：{}, 返回静态封面", filePath);
                    return generateVideoPosterImage(fileName);
                }
            }

            // 5. 读取文件内容
            byte[] fileContent = Files.readAllBytes(requestedPath);
            String fileName = requestedPath.getFileName().toString();

            // 6. 确定安全的 Content-Type
            String originalContentType = Files.probeContentType(requestedPath);
            String secureContentType = getSecureContentType(fileName, originalContentType);

            // 7. 确定是否可以内联预览
            boolean canInline = isInlinePreviewSafe(fileName, secureContentType);

            // 8. 构建安全的响应头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(secureContentType));
            headers.setContentLength(fileContent.length);

            // 设置 Content-Disposition
            String contentDisposition = getSecureContentDisposition(fileName, canInline);
            headers.add(HttpHeaders.CONTENT_DISPOSITION, contentDisposition);

            // 9. 添加安全响应头
            Map<String, String> securityHeaders = getSecurityHeaders(fileName, secureContentType);
            securityHeaders.forEach(headers::add);

            return new ResponseEntity<>(fileContent, headers, HttpStatus.OK);

        } catch (IOException e) {
            log.error("Error reading file: {}", filePath, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception e) {
            log.error("Unexpected error serving file: {}", filePath, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * 生成视频封面图片（灰色背景 + 播放图标）
     */
    private ResponseEntity<byte[]> generateVideoPosterImage(String fileName) {
        // SVG 格式的封面图片：灰色背景 + 播放按钮
        String svgContent = "<svg width=\"300\" height=\"300\" xmlns=\"http://www.w3.org/2000/svg\">" +
            "<rect width=\"100%\" height=\"100%\" fill=\"#f5f5f5\"/>" +
            "<circle cx=\"150\" cy=\"150\" r=\"60\" fill=\"rgba(0,0,0,0.5)\"/>" +
            "<polygon points=\"120,135 120,165 165,150\" fill=\"#fff\"/>" +
            "</svg>";

        try {
            byte[] svgBytes = svgContent.getBytes(StandardCharsets.UTF_8);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.valueOf("image/svg+xml"));
            headers.setContentLength(svgBytes.length);
            headers.add("Cache-Control", "public, max-age=86400");

            return new ResponseEntity<>(svgBytes, headers, HttpStatus.OK);
        } catch (Exception e) {
            log.error("生成视频封面失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @Override
    public String getSecureContentType(String fileName, String originalContentType) {
        if (!StringUtils.hasText(fileName)) {
            return MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        String extension = getFileExtension(fileName).toLowerCase();

        // 1. 使用安全的扩展名映射
        String mappedContentType = SAFE_CONTENT_TYPE_MAPPING.get(extension);
        if (mappedContentType != null) {
            return mappedContentType;
        }

        // 2. 检查原始 Content-Type 是否安全
        if (StringUtils.hasText(originalContentType)) {
            String normalizedContentType = originalContentType.toLowerCase();

            // 如果是危险类型，强制为 application/octet-stream
            if (DANGEROUS_CONTENT_TYPES.stream().anyMatch(normalizedContentType::contains)) {
                log.warn("Dangerous content type detected for file {}: {}", fileName, originalContentType);
                return MediaType.APPLICATION_OCTET_STREAM_VALUE;
            }

            // 如果是安全类型，保持原样
            if (SAFE_INLINE_TYPES.contains(normalizedContentType)) {
                return originalContentType;
            }
        }

        // 3. 默认返回二进制流类型
        return MediaType.APPLICATION_OCTET_STREAM_VALUE;
    }

    @Override
    public String getSecureContentDisposition(String fileName, boolean inline) {
        String sanitizedFileName = sanitizeFileName(fileName);

        try {
            // URL 编码文件名以支持中文等特殊字符
            String encodedFileName = URLEncoder.encode(sanitizedFileName, StandardCharsets.UTF_8.toString())
                    .replace("+", "%20");

            String disposition = inline ? "inline" : "attachment";
            return String.format("%s; filename=\"%s\"; filename*=UTF-8''%s",
                    disposition, sanitizedFileName, encodedFileName);

        } catch (Exception e) {
            log.warn("Error encoding filename: {}", fileName, e);
            String disposition = inline ? "inline" : "attachment";
            return String.format("%s; filename=\"%s\"", disposition, sanitizedFileName);
        }
    }

    @Override
    public boolean isInlinePreviewSafe(String fileName, String contentType) {
        if (!StringUtils.hasText(fileName) || !StringUtils.hasText(contentType)) {
            return false;
        }

        // 1. 检查 Content-Type 是否在安全列表中
        String normalizedContentType = contentType.toLowerCase();
        if (!SAFE_INLINE_TYPES.contains(normalizedContentType)) {
            return false;
        }

        // 2. 检查文件扩展名
        String extension = getFileExtension(fileName).toLowerCase();
        Set<String> safeInlineExtensions = new HashSet<>(Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp", ".pdf", ".txt", ".md"));

        return safeInlineExtensions.contains(extension);
    }

    @Override
    public String sanitizeFileName(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return "unnamed";
        }

        // 移除危险字符
        String sanitized = UNSAFE_FILENAME_PATTERN.matcher(fileName).replaceAll("_");

        // 限制长度
        if (sanitized.length() > 255) {
            String extension = getFileExtension(sanitized);
            String nameWithoutExt = sanitized.substring(0, sanitized.lastIndexOf('.'));
            sanitized = nameWithoutExt.substring(0, 255 - extension.length()) + extension;
        }

        // 防止空文件名
        if (sanitized.trim().isEmpty()) {
            sanitized = "unnamed";
        }

        return sanitized;
    }

    @Override
    public boolean validateReferer(HttpServletRequest request) {
        if (!enableRefererCheck) {
            return true;
        }

        String referer = request.getHeader("Referer");

        // 允许空 Referer（直接访问）
        if (!StringUtils.hasText(referer)) {
            return true;
        }

        try {
            // 解析 Referer 中的域名
            java.net.URL refererUrl = new java.net.URL(referer);
            String refererHost = refererUrl.getHost();

            // 检查是否在允许的域名列表中
            String[] allowedDomainArray = allowedDomains.split(",");
            for (String allowedDomain : allowedDomainArray) {
                if (refererHost.equals(allowedDomain.trim())) {
                    return true;
                }
            }

            log.warn("Unauthorized referer: {}", referer);
            return false;

        } catch (Exception e) {
            log.warn("Error parsing referer: {}", referer, e);
            return false;
        }
    }

    @Override
    public Map<String, String> getSecurityHeaders(String fileName, String contentType) {
        Map<String, String> headers = new HashMap<>();

        // 1. 防止 XSS
        headers.put("X-Content-Type-Options", "nosniff");
        headers.put("X-Frame-Options", "SAMEORIGIN");
        headers.put("X-XSS-Protection", "1; mode=block");

        // 2. 内容安全策略
        if (isInlinePreviewSafe(fileName, contentType)) {
            // 对于可预览的内容，设置严格的 CSP
            headers.put("Content-Security-Policy",
                "default-src 'none'; img-src 'self'; object-src 'none'; script-src 'none'; style-src 'unsafe-inline'");
        } else {
            // 对于下载内容，禁止所有脚本执行
            headers.put("Content-Security-Policy", "default-src 'none'");
        }

        // 3. 缓存控制
        headers.put("Cache-Control", "public, max-age=3600");
        headers.put("Pragma", "no-cache");

        return headers;
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return "";
        }

        int lastDotIndex = fileName.lastIndexOf(".");
        if (lastDotIndex > 0 && lastDotIndex < fileName.length() - 1) {
            return fileName.substring(lastDotIndex);
        }
        return "";
    }
}
