package com.example.ht.dto;

import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传数据传输对象
 */
@Data
public class FileUploadDTO {
    
    /**
     * 上传的文件
     */
    private MultipartFile file;
    
    /**
     * 文件存储路径（可选）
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
     * 来源类型（可选，用于区分图片来源）
     */
    private Integer sourceType;
}
