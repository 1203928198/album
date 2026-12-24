package com.example.ht.dto;

import lombok.Data;

/**
 * 从外部URL上传文件的数据传输对象
 */
@Data
public class UploadFromUrlDTO {
    
    /**
     * 外部图片/视频的URL地址
     */
    private String url;
    
    /**
     * 文件存储路径（可选，默认按日期分类）
     */
    private String path;
    
    /**
     * 来源类型（可选，用于区分图片来源）
     */
    private Integer sourceType;
    
    /**
     * 生成视频封面（可选，默认不生成）
     */
    private boolean createVideoCover = false;
}