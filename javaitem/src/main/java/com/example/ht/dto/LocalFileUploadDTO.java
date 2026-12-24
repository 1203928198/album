package com.example.ht.dto;

import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

/**
 * 本地文件上传数据传输对象
 */
@Data
public class LocalFileUploadDTO {
    
    /**
     * 上传的文件
     */
    private MultipartFile file;
    
    /**
     * 文件存储路径（可选，默认按日期分类）
     */
    private String path;
    
    /**
     * 文件类型（可选）
     */
    private String fileType;
    
    /**
     * 业务类型（可选）
     */
    private String businessType;
    
    /**
     * 用户ID（可选）
     */
    private Long userId;
    
    /**
     * 是否按日期分类存储（默认true）
     */
    private Boolean dateBasedStorage = true;
    
    /**
     * 是否保留原文件名（默认false，使用UUID）
     */
    private Boolean keepOriginalName = false;

    /**
     * 来源类型（可选，用于区分图片来源）
     */
    private Integer sourceType;
}
