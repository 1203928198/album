package com.example.ht.service;

import org.springframework.http.ResponseEntity;

import javax.servlet.http.HttpServletRequest;

/**
 * Web安全增强服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface WebSecurityService {

    /**
     * 安全地提供文件下载/预览
     * 
     * @param filePath 文件路径
     * @param request HTTP请求
     * @return 响应实体
     */
    ResponseEntity<byte[]> secureFileResponse(String filePath, HttpServletRequest request);

    /**
     * 获取安全的Content-Type
     * 
     * @param fileName 文件名
     * @param originalContentType 原始Content-Type
     * @return 安全的Content-Type
     */
    String getSecureContentType(String fileName, String originalContentType);

    /**
     * 获取安全的Content-Disposition
     * 
     * @param fileName 文件名
     * @param inline 是否内联显示
     * @return 安全的Content-Disposition
     */
    String getSecureContentDisposition(String fileName, boolean inline);

    /**
     * 检查文件是否可以内联预览
     * 
     * @param fileName 文件名
     * @param contentType Content-Type
     * @return 是否可以内联预览
     */
    boolean isInlinePreviewSafe(String fileName, String contentType);

    /**
     * 清理文件名中的危险字符
     * 
     * @param fileName 原始文件名
     * @return 清理后的文件名
     */
    String sanitizeFileName(String fileName);

    /**
     * 验证Referer头以防止热链接
     * 
     * @param request HTTP请求
     * @return 是否允许访问
     */
    boolean validateReferer(HttpServletRequest request);

    /**
     * 添加安全响应头
     * 
     * @param fileName 文件名
     * @param contentType Content-Type
     * @return 安全响应头的映射
     */
    java.util.Map<String, String> getSecurityHeaders(String fileName, String contentType);
}