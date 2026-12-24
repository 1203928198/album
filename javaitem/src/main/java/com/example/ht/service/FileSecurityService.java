package com.example.ht.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * 文件安全校验服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface FileSecurityService {

    /**
     * 全面的文件安全校验
     * 
     * @param file 上传的文件
     * @return 校验结果
     */
    FileSecurityResult validateFile(MultipartFile file);

    /**
     * 验证文件扩展名
     * 
     * @param fileName 文件名
     * @return 是否通过校验
     */
    boolean validateFileExtension(String fileName);

    /**
     * 验证文件MIME类型
     * 
     * @param mimeType MIME类型
     * @return 是否通过校验
     */
    boolean validateMimeType(String mimeType);

    /**
     * 验证文件内容类型（内容嗅探）
     * 
     * @param file 文件
     * @return 检测到的内容类型
     */
    String detectContentType(MultipartFile file) throws IOException;

    /**
     * 检查文件扩展名与实际内容是否匹配
     * 
     * @param file 文件
     * @return 是否匹配
     */
    boolean isContentTypeMatchingExtension(MultipartFile file);

    /**
     * 检查文件是否包含恶意内容
     * 
     * @param file 文件
     * @return 是否安全
     */
    boolean isSafeContent(MultipartFile file);

    /**
     * 检查文件名是否安全
     * 
     * @param fileName 文件名
     * @return 是否安全
     */
    boolean isSafeFileName(String fileName);

    /**
     * 获取安全的文件名
     * 
     * @param originalFileName 原始文件名
     * @return 安全的文件名
     */
    String getSafeFileName(String originalFileName);

    /**
     * 文件安全校验结果
     */
    class FileSecurityResult {
        private boolean valid;
        private String errorCode;
        private String errorMessage;
        private String detectedMimeType;
        private String suggestedFileName;

        public FileSecurityResult(boolean valid, String errorCode, String errorMessage) {
            this.valid = valid;
            this.errorCode = errorCode;
            this.errorMessage = errorMessage;
        }

        public static FileSecurityResult success() {
            return new FileSecurityResult(true, null, null);
        }

        public static FileSecurityResult failure(String errorCode, String errorMessage) {
            return new FileSecurityResult(false, errorCode, errorMessage);
        }

        // Getters and Setters
        public boolean isValid() { return valid; }
        public void setValid(boolean valid) { this.valid = valid; }
        
        public String getErrorCode() { return errorCode; }
        public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
        
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        
        public String getDetectedMimeType() { return detectedMimeType; }
        public void setDetectedMimeType(String detectedMimeType) { this.detectedMimeType = detectedMimeType; }
        
        public String getSuggestedFileName() { return suggestedFileName; }
        public void setSuggestedFileName(String suggestedFileName) { this.suggestedFileName = suggestedFileName; }
    }
}