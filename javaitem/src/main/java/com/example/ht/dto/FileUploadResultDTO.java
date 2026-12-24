package com.example.ht.dto;

import lombok.Data;

/**
 * 文件上传结果数据传输对象
 */
@Data
public class FileUploadResultDTO {
    
    /**
     * 是否上传成功
     */
    private Boolean success;

    /**
     * 图片资产docId（sys_doc.id）
     */
    private Long docId;
    
    /**
     * 文件访问URL
     */
    private String fileUrl;
    
    /**
     * 文件存储路径
     */
    private String filePath;
    
    /**
     * 文件名
     */
    private String fileName;
    
    /**
     * 文件大小（字节）
     */
    private Long fileSize;
    
    /**
     * 文件类型
     */
    private String fileType;
    
    /**
     * 错误信息
     */
    private String errorMessage;
    
    /**
     * 上传时间戳
     */
    private Long uploadTime;
    
    /**
     * 成功结果构造方法
     */
    public static FileUploadResultDTO success(String fileUrl, String filePath, String fileName, 
                                            Long fileSize, String fileType) {
        FileUploadResultDTO result = new FileUploadResultDTO();
        result.setSuccess(true);
        result.setFileUrl(fileUrl);
        result.setFilePath(filePath);
        result.setFileName(fileName);
        result.setFileSize(fileSize);
        result.setFileType(fileType);
        result.setUploadTime(System.currentTimeMillis());
        return result;
    }
    
    /**
     * 失败结果构造方法
     */
    public static FileUploadResultDTO failure(String errorMessage) {
        FileUploadResultDTO result = new FileUploadResultDTO();
        result.setSuccess(false);
        result.setErrorMessage(errorMessage);
        result.setUploadTime(System.currentTimeMillis());
        return result;
    }
}
