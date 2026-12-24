package com.example.ht.dto;

import lombok.Data;

/**
 * 本地文件上传结果数据传输对象
 */
@Data
public class LocalFileUploadResultDTO {
    
    /**
     * 是否上传成功
     */
    private Boolean success;

    /**
     * 图片资产docId（sys_doc.id）
     */
    private Long docId;
    
    /**
     * 文件访问URL（可直接在浏览器中访问）
     */
    private String fileUrl;
    
    /**
     * 文件存储路径
     */
    private String filePath;
    
    /**
     * 原始文件名
     */
    private String originalFileName;
    
    /**
     * 存储后的文件名
     */
    private String storedFileName;
    
    /**
     * 文件大小（字节）
     */
    private Long fileSize;
    
    /**
     * 文件类型
     */
    private String fileType;
    
    /**
     * 文件MIME类型
     */
    private String mimeType;
    
    /**
     * 错误信息
     */
    private String errorMessage;
    
    /**
     * 上传时间戳
     */
    private Long uploadTime;

    /**
     * 文件SHA256哈希值
     */
    private String sha256;

    /**
     * 原始文件名兼容字段 originalName（无同名实体字段，仅提供 JSON 别名输出）：
     * 与 originalFileName 同值，供前端以 data.originalName 读取，
     * 使文本上传与现有文件上传响应字段保持一致。
     */
    public String getOriginalName() {
        return originalFileName;
    }
    
    /**
     * 成功结果构造方法
     */
    public static LocalFileUploadResultDTO success(String fileUrl, String filePath, 
                                                 String originalFileName, String storedFileName,
                                                 Long fileSize, String fileType, String mimeType) {
        LocalFileUploadResultDTO result = new LocalFileUploadResultDTO();
        result.setSuccess(true);
        result.setFileUrl(fileUrl);
        result.setFilePath(filePath);
        result.setOriginalFileName(originalFileName);
        result.setStoredFileName(storedFileName);
        result.setFileSize(fileSize);
        result.setFileType(fileType);
        result.setMimeType(mimeType);
        result.setUploadTime(System.currentTimeMillis());
        return result;
    }
    
    /**
     * 失败结果构造方法
     */
    public static LocalFileUploadResultDTO failure(String errorMessage) {
        LocalFileUploadResultDTO result = new LocalFileUploadResultDTO();
        result.setSuccess(false);
        result.setErrorMessage(errorMessage);
        result.setUploadTime(System.currentTimeMillis());
        return result;
    }
}
