package com.example.ht.service;

import com.example.ht.user.entity.User;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传限流与鉴权服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface FileRateLimitService {

    /**
     * 检查用户上传权限
     * 
     * @param userId 用户ID
     * @param path 上传路径
     * @return 是否有权限
     */
    boolean checkUploadPermission(Long userId, String path);

    /**
     * 检查用户上传速率限制
     * 
     * @param userId 用户ID
     * @param fileSize 文件大小
     * @return 是否通过速率检查
     */
    boolean checkRateLimit(Long userId, long fileSize);

    /**
     * 检查用户配额限制
     * 
     * @param userId 用户ID
     * @param fileSize 文件大小
     * @return 是否通过配额检查
     */
    boolean checkQuotaLimit(Long userId, long fileSize);

    /**
     * 检查角色权限
     * 
     * @param user 用户对象
     * @param path 上传路径
     * @return 是否有角色权限
     */
    boolean checkRolePermission(User user, String path);

    /**
     * 检查文件大小权限
     * 
     * @param user 用户对象
     * @param fileSize 文件大小
     * @return 是否通过大小检查
     */
    boolean checkFileSizePermission(User user, long fileSize);

    /**
     * 检查路径权限
     * 
     * @param userId 用户ID
     * @param path 上传路径
     * @return 是否有路径权限
     */
    boolean checkPathPermission(Long userId, String path);

    /**
     * 记录上传操作
     * 
     * @param userId 用户ID
     * @param file 上传文件
     * @param path 上传路径
     */
    void recordUpload(Long userId, MultipartFile file, String path);

    /**
     * 记录上传操作（使用文件大小）
     *
     * @param userId 用户ID
     * @param fileSize 文件大小（字节）
     * @param path 上传路径
     */
    void recordUpload(Long userId, Long fileSize, String path);

    /**
     * 获取用户当前已使用配额
     * 
     * @param userId 用户ID
     * @return 已使用配额（字节）
     */
    long getUserUsedQuota(Long userId);

    /**
     * 获取用户配额限制
     * 
     * @param userId 用户ID
     * @return 配额限制（字节）
     */
    long getUserQuotaLimit(Long userId);

    /**
     * 清理过期的限流记录
     */
    void cleanupExpiredRecords();
}