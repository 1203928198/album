package com.example.ht.chat.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 聊天媒体安全校验服务接口
 * 负责图片、音频、视频等媒体文件的安全检查和内容审核
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ChatMediaSecurityService {
    
    /**
     * 媒体类型枚举
     */
    enum MediaType {
        IMAGE("image", "图片"),
        AUDIO("audio", "音频"),
        VIDEO("video", "视频");
        
        private final String code;
        private final String description;
        
        MediaType(String code, String description) {
            this.code = code;
            this.description = description;
        }
        
        public String getCode() { return code; }
        public String getDescription() { return description; }
    }
    
    /**
     * 安全校验结果
     */
    class SecurityValidationResult {
        private boolean passed;
        private String reason;
        private double confidenceScore;
        private Map<String, Object> details;
        
        public static SecurityValidationResult pass() {
            SecurityValidationResult result = new SecurityValidationResult();
            result.passed = true;
            result.confidenceScore = 1.0;
            return result;
        }
        
        public static SecurityValidationResult reject(String reason, double confidenceScore) {
            SecurityValidationResult result = new SecurityValidationResult();
            result.passed = false;
            result.reason = reason;
            result.confidenceScore = confidenceScore;
            return result;
        }
        
        // Getters and Setters
        public boolean isPassed() { return passed; }
        public void setPassed(boolean passed) { this.passed = passed; }
        
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
        
        public double getConfidenceScore() { return confidenceScore; }
        public void setConfidenceScore(double confidenceScore) { this.confidenceScore = confidenceScore; }
        
        public Map<String, Object> getDetails() { return details; }
        public void setDetails(Map<String, Object> details) { this.details = details; }
    }
    
    /**
     * 校验上传的媒体文件
     * 
     * @param file 上传文件
     * @param mediaType 媒体类型
     * @param userId 用户ID
     * @return 校验结果
     */
    SecurityValidationResult validateMediaFile(MultipartFile file, MediaType mediaType, Long userId);
    
    /**
     * 校验已上传的媒体URL
     * 
     * @param mediaUrl 媒体文件URL
     * @param mediaType 媒体类型
     * @param userId 用户ID
     * @return 校验结果
     */
    SecurityValidationResult validateMediaUrl(String mediaUrl, MediaType mediaType, Long userId);
    
    /**
     * 图片内容审核
     * 
     * @param imageData 图片数据
     * @return 审核结果
     */
    SecurityValidationResult auditImageContent(byte[] imageData);
    
    /**
     * 音频内容审核
     * 
     * @param audioData 音频数据
     * @return 审核结果
     */
    SecurityValidationResult auditAudioContent(byte[] audioData);
    
    /**
     * 视频内容审核
     * 
     * @param videoData 视频数据
     * @return 审核结果
     */
    SecurityValidationResult auditVideoContent(byte[] videoData);
    
    /**
     * 检查文件格式和安全性
     * 
     * @param file 文件
     * @param allowedTypes 允许的MIME类型
     * @param maxSize 最大文件大小
     * @return 检查结果
     */
    boolean checkFileFormat(MultipartFile file, String[] allowedTypes, long maxSize);
    
    /**
     * 获取媒体文件元信息
     * 
     * @param file 文件
     * @return 元信息
     */
    Map<String, Object> getMediaMetadata(MultipartFile file);
}