package com.example.ht.service;

import com.example.ht.dto.FileUploadDTO;
import com.example.ht.dto.FileUploadResultDTO;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 文件上传服务接口
 */
public interface FileUploadService {
    
    /**
     * 上传单个文件
     */
    FileUploadResultDTO uploadFile(FileUploadDTO uploadDTO) throws IOException;
    
    /**
     * 上传单个文件（简化方法）
     */
    FileUploadResultDTO uploadFile(MultipartFile file, String path) throws IOException;
    
    /**
     * 批量上传文件
     */
    List<FileUploadResultDTO> uploadFiles(List<MultipartFile> files, String path) throws IOException;
    
    /**
     * 删除文件
     */
    boolean deleteFile(String filePath);

    /**
     * 批量删除文件
     */
    int deleteFiles(List<String> filePaths);
    
    /**
     * 获取文件访问URL
     */
    String getFileUrl(String filePath);

    /**
     * 获取文件信息
     */
    FileUploadResultDTO getFileInfo(String filePath);
}
