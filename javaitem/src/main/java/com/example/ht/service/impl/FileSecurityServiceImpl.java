package com.example.ht.service.impl;

import com.example.ht.service.FileSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 文件安全校验服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
public class FileSecurityServiceImpl implements FileSecurityService {

    private final Tika tika = new Tika();

    @Value("${file.upload.allowed-types:jpg,jpeg,png,gif,bmp,webp,pdf,doc,docx,xls,xlsx,ppt,pptx,txt,md,json,xml,mp4,avi,mov,wmv,flv,mp3,wav,flac,aac,zip,rar,7z,tar,gz}")
    private String allowedTypes;

    @Value("${file.upload.max-size:524288000}")
    private long maxFileSize;

    // 黑名单扩展名
    private static final Set<String> BLACKLISTED_EXTENSIONS = new HashSet<>(Arrays.asList(
        ".exe", ".bat", ".cmd", ".com", ".pif", ".scr", ".vbs", ".js", ".jar", 
        ".sh", ".pl", ".py", ".rb", ".php", ".asp", ".aspx", ".jsp", ".class"
    ));

    // 危险MIME类型
    private static final Set<String> DANGEROUS_MIME_TYPES = new HashSet<>(Arrays.asList(
        "application/x-executable", "application/x-msdownload", "application/x-msdos-program",
        "application/x-java-archive", "text/x-shellscript", "application/x-shellscript",
        "text/html", "application/javascript", "text/javascript"
    ));

    // 扩展名与MIME类型映射
    private static final Map<String, Set<String>> EXTENSION_MIME_MAPPING = new HashMap<>();
    
    static {
        EXTENSION_MIME_MAPPING.put(".jpg", new HashSet<>(Arrays.asList("image/jpeg")));
        EXTENSION_MIME_MAPPING.put(".jpeg", new HashSet<>(Arrays.asList("image/jpeg")));
        EXTENSION_MIME_MAPPING.put(".png", new HashSet<>(Arrays.asList("image/png")));
        EXTENSION_MIME_MAPPING.put(".gif", new HashSet<>(Arrays.asList("image/gif")));
        EXTENSION_MIME_MAPPING.put(".bmp", new HashSet<>(Arrays.asList("image/bmp")));
        EXTENSION_MIME_MAPPING.put(".webp", new HashSet<>(Arrays.asList("image/webp")));
        EXTENSION_MIME_MAPPING.put(".pdf", new HashSet<>(Arrays.asList("application/pdf")));
        EXTENSION_MIME_MAPPING.put(".doc", new HashSet<>(Arrays.asList("application/msword")));
        EXTENSION_MIME_MAPPING.put(".docx", new HashSet<>(Arrays.asList("application/vnd.openxmlformats-officedocument.wordprocessingml.document")));
        EXTENSION_MIME_MAPPING.put(".xls", new HashSet<>(Arrays.asList("application/vnd.ms-excel")));
        EXTENSION_MIME_MAPPING.put(".xlsx", new HashSet<>(Arrays.asList("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")));
        EXTENSION_MIME_MAPPING.put(".ppt", new HashSet<>(Arrays.asList("application/vnd.ms-powerpoint")));
        EXTENSION_MIME_MAPPING.put(".pptx", new HashSet<>(Arrays.asList("application/vnd.openxmlformats-officedocument.presentationml.presentation")));
        EXTENSION_MIME_MAPPING.put(".txt", new HashSet<>(Arrays.asList("text/plain")));
        EXTENSION_MIME_MAPPING.put(".md", new HashSet<>(Arrays.asList("text/markdown", "text/plain")));
        EXTENSION_MIME_MAPPING.put(".json", new HashSet<>(Arrays.asList("application/json", "text/plain")));
        EXTENSION_MIME_MAPPING.put(".xml", new HashSet<>(Arrays.asList("application/xml", "text/xml")));
        EXTENSION_MIME_MAPPING.put(".mp4", new HashSet<>(Arrays.asList("video/mp4")));
        EXTENSION_MIME_MAPPING.put(".avi", new HashSet<>(Arrays.asList("video/x-msvideo")));
        EXTENSION_MIME_MAPPING.put(".mov", new HashSet<>(Arrays.asList("video/quicktime")));
        EXTENSION_MIME_MAPPING.put(".wmv", new HashSet<>(Arrays.asList("video/x-ms-wmv")));
        EXTENSION_MIME_MAPPING.put(".flv", new HashSet<>(Arrays.asList("video/x-flv")));
        EXTENSION_MIME_MAPPING.put(".mp3", new HashSet<>(Arrays.asList("audio/mpeg")));
        EXTENSION_MIME_MAPPING.put(".wav", new HashSet<>(Arrays.asList("audio/wav")));
        EXTENSION_MIME_MAPPING.put(".flac", new HashSet<>(Arrays.asList("audio/flac")));
        EXTENSION_MIME_MAPPING.put(".aac", new HashSet<>(Arrays.asList("audio/aac")));
        EXTENSION_MIME_MAPPING.put(".zip", new HashSet<>(Arrays.asList("application/zip")));
        EXTENSION_MIME_MAPPING.put(".rar", new HashSet<>(Arrays.asList("application/x-rar-compressed")));
        EXTENSION_MIME_MAPPING.put(".7z", new HashSet<>(Arrays.asList("application/x-7z-compressed")));
        EXTENSION_MIME_MAPPING.put(".tar", new HashSet<>(Arrays.asList("application/x-tar")));
        EXTENSION_MIME_MAPPING.put(".gz", new HashSet<>(Arrays.asList("application/gzip")));
    }

    // 文件名非法字符模式
    private static final Pattern UNSAFE_FILENAME_PATTERN = Pattern.compile(
        "[\\\\/:*?\"<>|\\x00-\\x1f\\x7f]"
    );

    // 危险文件名模式
    private static final Pattern DANGEROUS_FILENAME_PATTERN = Pattern.compile(
        "(?i)^(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?$"
    );

    @Override
    public FileSecurityResult validateFile(MultipartFile file) {
        try {
            // 1. 基础校验
            if (file == null || file.isEmpty()) {
                return FileSecurityResult.failure("FILE_EMPTY", "上传文件为空");
            }

            // 2. 文件大小校验
            if (file.getSize() > maxFileSize) {
                return FileSecurityResult.failure("FILE_SIZE_EXCEEDED", 
                    String.format("文件大小超出限制，最大允许 %d 字节", maxFileSize));
            }

            String originalFileName = file.getOriginalFilename();
            if (!StringUtils.hasText(originalFileName)) {
                return FileSecurityResult.failure("FILE_NAME_INVALID", "文件名无效");
            }

            // 3. 文件名安全校验
            if (!isSafeFileName(originalFileName)) {
                return FileSecurityResult.failure("FILE_NAME_INVALID", "文件名包含非法字符或为危险文件名");
            }

            // 4. 扩展名校验
            if (!validateFileExtension(originalFileName)) {
                return FileSecurityResult.failure("FILE_EXTENSION_INVALID", "文件扩展名不允许");
            }

            // 5. 内容类型检测
            String detectedMimeType = detectContentType(file);
            
            // 6. MIME类型校验
            if (!validateMimeType(detectedMimeType)) {
                return FileSecurityResult.failure("FILE_MIME_TYPE_INVALID", "文件MIME类型不允许");
            }

            // 7. 内容与扩展名匹配性校验
            if (!isContentTypeMatchingExtension(file)) {
                return FileSecurityResult.failure("FILE_CONTENT_TYPE_MISMATCH", "文件内容与扩展名不匹配");
            }

            // 8. 恶意内容检测
            if (!isSafeContent(file)) {
                return FileSecurityResult.failure("FILE_MALICIOUS_CONTENT", "检测到恶意内容");
            }

            FileSecurityResult result = FileSecurityResult.success();
            result.setDetectedMimeType(detectedMimeType);
            result.setSuggestedFileName(getSafeFileName(originalFileName));
            
            return result;

        } catch (Exception e) {
            log.error("文件安全校验失败", e);
            return FileSecurityResult.failure("FILE_SECURITY_CHECK_FAILED", "文件安全校验失败: " + e.getMessage());
        }
    }

    @Override
    public boolean validateFileExtension(String fileName) {
        if (!StringUtils.hasText(fileName)) return false;
        
        String extension = getFileExtension(fileName).toLowerCase();
        
        // 检查黑名单
        if (BLACKLISTED_EXTENSIONS.contains(extension)) {
            return false;
        }
        
        // 检查白名单
        String[] allowedExtensions = allowedTypes.split(",");
        for (String allowedExt : allowedExtensions) {
            if (("." + allowedExt.trim().toLowerCase()).equals(extension)) {
                return true;
            }
        }
        
        return false;
    }

    @Override
    public boolean validateMimeType(String mimeType) {
        if (!StringUtils.hasText(mimeType)) return false;
        
        // 检查危险MIME类型
        if (DANGEROUS_MIME_TYPES.contains(mimeType.toLowerCase())) {
            return false;
        }
        
        return true;
    }

    @Override
    public String detectContentType(MultipartFile file) throws IOException {
        try (InputStream inputStream = file.getInputStream()) {
            return tika.detect(inputStream, file.getOriginalFilename());
        }
    }

    @Override
    public boolean isContentTypeMatchingExtension(MultipartFile file) {
        try {
            String fileName = file.getOriginalFilename();
            if (!StringUtils.hasText(fileName)) return false;
            
            String extension = getFileExtension(fileName).toLowerCase();
            String detectedMimeType = detectContentType(file);
            
            Set<String> expectedMimeTypes = EXTENSION_MIME_MAPPING.get(extension);
            if (expectedMimeTypes == null) {
                // 对于未知扩展名，只要不是危险类型就通过
                return !DANGEROUS_MIME_TYPES.contains(detectedMimeType);
            }

            // 图片扩展名放宽：实际内容为任意图片类型（image/*）即视为匹配，
            // 避免 PNG/WebP 内容被误存为 .jpg 等常见场景误伤（如网页另存、canvas 导出）。
            // SVG 显式排除（XSS 载体），危险类型已在 validateMimeType 中拦截。
            if (isImageFile(extension)
                    && detectedMimeType != null
                    && detectedMimeType.toLowerCase().startsWith("image/")
                    && !"image/svg+xml".equals(detectedMimeType.toLowerCase())) {
                return true;
            }

            return expectedMimeTypes.contains(detectedMimeType);
            
        } catch (Exception e) {
            log.warn("内容类型匹配检查失败", e);
            return false;
        }
    }

    @Override
    public boolean isSafeContent(MultipartFile file) {
        try {
            String fileName = file.getOriginalFilename();
            String extension = getFileExtension(fileName).toLowerCase();
            
            // 对于脚本文件进行额外检查
            if (isScriptFile(extension)) {
                return checkScriptContent(file);
            }
            
            // 对于图片文件检查是否包含脚本
            if (isImageFile(extension)) {
                return checkImageSafety(file);
            }
            
            return true;
            
        } catch (Exception e) {
            log.warn("文件安全内容检查失败", e);
            return false;
        }
    }

    @Override
    public boolean isSafeFileName(String fileName) {
        if (!StringUtils.hasText(fileName)) return false;
        
        // 检查非法字符
        if (UNSAFE_FILENAME_PATTERN.matcher(fileName).find()) {
            return false;
        }
        
        // 检查危险文件名
        if (DANGEROUS_FILENAME_PATTERN.matcher(fileName).matches()) {
            return false;
        }
        
        // 检查文件名长度
        if (fileName.length() > 255) {
            return false;
        }
        
        return true;
    }

    @Override
    public String getSafeFileName(String originalFileName) {
        if (!StringUtils.hasText(originalFileName)) {
            return "unnamed";
        }
        
        // 替换非法字符
        String safeFileName = UNSAFE_FILENAME_PATTERN.matcher(originalFileName).replaceAll("_");
        
        // 限制长度
        if (safeFileName.length() > 255) {
            String extension = getFileExtension(safeFileName);
            String nameWithoutExt = safeFileName.substring(0, safeFileName.lastIndexOf('.'));
            safeFileName = nameWithoutExt.substring(0, 255 - extension.length()) + extension;
        }
        
        return safeFileName;
    }

    private String getFileExtension(String fileName) {
        if (!StringUtils.hasText(fileName)) return "";
        
        int lastDotIndex = fileName.lastIndexOf(".");
        if (lastDotIndex > 0 && lastDotIndex < fileName.length() - 1) {
            return fileName.substring(lastDotIndex);
        }
        return "";
    }

    private boolean isScriptFile(String extension) {
        return new HashSet<>(Arrays.asList(".js", ".vbs", ".bat", ".cmd", ".sh", ".py", ".rb", ".pl", ".php", ".asp", ".aspx", ".jsp"))
            .contains(extension);
    }

    private boolean isImageFile(String extension) {
        return new HashSet<>(Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp"))
            .contains(extension);
    }

    private boolean checkScriptContent(MultipartFile file) {
        // 脚本文件默认不允许
        return false;
    }

    private boolean checkImageSafety(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            // 读取文件前1024字节检查是否包含脚本标签
            byte[] buffer = new byte[1024];
            int bytesRead = inputStream.read(buffer);
            
            if (bytesRead > 0) {
                String content = new String(buffer, 0, bytesRead).toLowerCase();
                
                // 检查是否包含脚本标签
                String[] dangerousPatterns = {
                    "<script", "javascript:", "vbscript:", "onload=", "onerror=", 
                    "onclick=", "onmouseover=", "<?php", "<%", "<jsp:"
                };
                
                for (String pattern : dangerousPatterns) {
                    if (content.contains(pattern)) {
                        log.warn("图片文件包含可疑脚本内容: {}", file.getOriginalFilename());
                        return false;
                    }
                }
            }
            
            return true;
            
        } catch (Exception e) {
            log.warn("图片安全检查失败", e);
            return false;
        }
    }
}
