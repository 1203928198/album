package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.LocalFileItemDTO;
import com.example.ht.dto.LocalFileUploadDTO;
import com.example.ht.dto.LocalFileUploadResultDTO;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 本地文件上传服务接口
 */
public interface LocalFileUploadService {
    
    /**
     * 上传单个文件
     */
    LocalFileUploadResultDTO uploadFile(LocalFileUploadDTO uploadDTO) throws IOException;
    
    /**
     * 上传单个文件（简化方法）
     */
    LocalFileUploadResultDTO uploadFile(MultipartFile file, String path) throws IOException;
    
    /**
     * 批量上传文件
     */
    List<LocalFileUploadResultDTO> uploadFiles(List<MultipartFile> files, String path) throws IOException;
    
    /**
     * 删除文件
     */
    boolean deleteFile(String filePath);
    
    /**
     * 获取文件访问URL
     */
    String getFileUrl(String filePath);
    
    /**
     * 检查文件是否存在
     */
    boolean fileExists(String filePath);
    
    /**
     * 获取文件信息
     */
    LocalFileUploadResultDTO getFileInfo(String filePath);
    
    /**
     * 创建目录
     */
    boolean createDirectory(String directoryPath);
    
    /**
     * 获取目录下的文件列表
     */
    List<String> getFileList(String directoryPath);

    /**
     * 分页获取文件列表（含元数据），供管理后台「文件管理」页使用
     *
     * <p>与 {@link #getFileList(String)} 的差别：后者只返回文件名数组、且必须传目录；
     * 本方法以上传根目录（file.upload.path）为默认范围递归扫描，返回文件名/路径/类型/大小/更新时间，
     * 结果按修改时间倒序，并支持关键字过滤与分页。</p>
     *
     * @param page          页码，从1开始（&lt;1 视为1）
     * @param size          每页条数（&lt;1 或 &gt;200 时取默认20）
     * @param directoryPath 限定目录（可选，绝对路径或相对上传根目录的相对路径；
     *                      越出上传根目录视为非法）；为空时取上传根目录
     * @param keyword       关键字（可选，匹配文件名或完整路径，忽略大小写）
     * @return 分页结果（PageResult.items/total/page/size）
     */
    PageResult<LocalFileItemDTO> pageFiles(int page, int size, String directoryPath, String keyword);
    
    /**
     * 复制文件
     */
    boolean copyFile(String sourcePath, String targetPath);
    
    /**
     * 移动文件
     */
    boolean moveFile(String sourcePath, String targetPath);

    /**
     * 从外部URL下载并上传文件
     */
    LocalFileUploadResultDTO uploadFromUrl(String url, String path, boolean createVideoCover) throws IOException;

    /**
     * 上传文本内容（如 PEM 证书/私钥文本）：
     * 将文本按 fileName 写入 path 对应本地上传目录，返回与文件上传一致的结果，
     * 供上层登记 sys_doc 使用（与 /local-file 上传的落盘/sys_doc 链路一致）。
     *
     * @param content  文本内容（UTF-8）
     * @param path     存储子目录，如 cert/shop-domain、cert/shop-domain-private
     * @param fileName 目标文件名（需为安全的单段文件名，通常为 {yyyyMMddHHmmss}.pem）
     */
    LocalFileUploadResultDTO uploadText(String content, String path, String fileName);
}
