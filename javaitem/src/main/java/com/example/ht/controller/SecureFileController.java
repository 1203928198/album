package com.example.ht.controller;

import com.example.ht.service.WebSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;

/**
 * 安全文件访问控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/secure-files")
public class SecureFileController {

    @Autowired
    private WebSecurityService webSecurityService;

    /**
     * 安全的文件访问接口
     * 
     * @param filePath 文件相对路径
     * @param request HTTP请求
     * @return 文件响应
     */
    @GetMapping("/**")
    public ResponseEntity<byte[]> serveFile(HttpServletRequest request) {
        // 提取文件路径（去除/secure-files前缀）
        String requestUri = request.getRequestURI();
        String filePath = requestUri.replaceFirst("^/secure-files/?", "");
        
        log.info("Secure file access request: {}", filePath);
        
        return webSecurityService.secureFileResponse(filePath, request);
    }

    /**
     * 预览文件（强制inline）
     * 
     * @param filePath 文件相对路径
     * @param request HTTP请求
     * @return 文件响应
     */
    @GetMapping("/preview/**")
    public ResponseEntity<byte[]> previewFile(HttpServletRequest request) {
        // 提取文件路径（去除/secure-files/preview前缀）
        String requestUri = request.getRequestURI();
        String filePath = requestUri.replaceFirst("^/secure-files/preview/?", "");
        
        log.info("Secure file preview request: {}", filePath);
        
        return webSecurityService.secureFileResponse(filePath, request);
    }

    /**
     * 下载文件（强制attachment）
     * 
     * @param filePath 文件相对路径
     * @param request HTTP请求
     * @return 文件响应
     */
    @GetMapping("/download/**")
    public ResponseEntity<byte[]> downloadFile(HttpServletRequest request) {
        // 提取文件路径（去除/secure-files/download前缀）
        String requestUri = request.getRequestURI();
        String filePath = requestUri.replaceFirst("^/secure-files/download/?", "");
        
        log.info("Secure file download request: {}", filePath);
        
        return webSecurityService.secureFileResponse(filePath, request);
    }
}