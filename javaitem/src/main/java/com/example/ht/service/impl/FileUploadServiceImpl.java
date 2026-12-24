package com.example.ht.service.impl;

import com.example.ht.config.CosConfig;
import com.example.ht.dto.FileUploadDTO;
import com.example.ht.dto.FileUploadResultDTO;
import com.example.ht.service.FileSecurityService;
import com.example.ht.service.FileUploadService;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 文件上传服务实现类
 */
@Service
public class FileUploadServiceImpl implements FileUploadService {

    @Autowired
    private COSClient cosClient;

    @Autowired
    private CosConfig cosConfig;

    @Autowired
    private FileSecurityService fileSecurityService;

    /**
     * URL 缓存：同一文件 50 分钟内不重复计算签名
     * key: cosKey, value: [expireTimestamp, url]
     */
    private final ConcurrentHashMap<String, Long> urlExpireCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> urlValueCache = new ConcurrentHashMap<>();

    /** 签名有效期（ms）：1 小时 */
    private static final long SIGN_EXPIRE_MS = 3600 * 1000L;
    /** 缓存提前失效时间（ms）：提前 10 分钟 */
    private static final long CACHE_BUFFER_MS = 10 * 60 * 1000L;

    @Override
    public FileUploadResultDTO uploadFile(FileUploadDTO uploadDTO) throws IOException {
        if (uploadDTO.getFile() == null || uploadDTO.getFile().isEmpty()) {
            return FileUploadResultDTO.failure("上传文件不能为空");
        }

        MultipartFile file = uploadDTO.getFile();

        // 使用 FileSecurityService 进行全面安全校验
        FileSecurityService.FileSecurityResult securityResult = fileSecurityService.validateFile(file);
        if (!securityResult.isValid()) {
            return FileUploadResultDTO.failure("文件安全校验失败: " + securityResult.getErrorMessage());
        }

        return uploadFile(file, uploadDTO.getPath());
    }

    @Override
    public FileUploadResultDTO uploadFile(MultipartFile file, String path) throws IOException {
        try {
            String originalFilename = file.getOriginalFilename();
            String fileExtension = getFileExtension(originalFilename);
            String fileName = generateFileName(fileExtension);
            String storagePath = buildStoragePath(path, fileName);

            InputStream inputStream = file.getInputStream();

            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());
            metadata.setContentType(file.getContentType());
            metadata.setLastModified(new Date());

            PutObjectRequest putObjectRequest = new PutObjectRequest(
                cosConfig.getBucketName(),
                storagePath,
                inputStream,
                metadata
            );

            cosClient.putObject(putObjectRequest);
            inputStream.close();

            String fileUrl = getFileUrl(storagePath);

            return FileUploadResultDTO.success(
                fileUrl,
                storagePath,
                originalFilename,
                file.getSize(),
                file.getContentType()
            );

        } catch (Exception e) {
            return FileUploadResultDTO.failure("文件上传失败: " + e.getMessage());
        }
    }

    @Override
    public List<FileUploadResultDTO> uploadFiles(List<MultipartFile> files, String path) throws IOException {
        List<FileUploadResultDTO> results = new ArrayList<>();
        for (MultipartFile file : files) {
            FileSecurityService.FileSecurityResult securityResult = fileSecurityService.validateFile(file);
            if (!securityResult.isValid()) {
                results.add(FileUploadResultDTO.failure("文件安全校验失败: " + securityResult.getErrorMessage()));
                continue;
            }
            results.add(uploadFile(file, path));
        }
        return results;
    }

    @Override
    public boolean deleteFile(String filePath) {
        try {
            cosClient.deleteObject(cosConfig.getBucketName(), filePath);
            // 同步清理缓存
            urlExpireCache.remove(filePath);
            urlValueCache.remove(filePath);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public int deleteFiles(List<String> filePaths) {
        if (filePaths == null || filePaths.isEmpty()) return 0;
        int successCount = 0;
        for (String filePath : filePaths) {
            if (deleteFile(filePath)) successCount++;
        }
        return successCount;
    }

    @Override
    public String getFileUrl(String filePath) {
        if (!StringUtils.hasText(filePath)) return null;
        String key = filePath.startsWith("/") ? filePath.substring(1) : filePath;

        // 先查缓存，50 分钟内同一文件不重复计算签名
        Long expireAt = urlExpireCache.get(key);
        if (expireAt != null && System.currentTimeMillis() < expireAt) {
            return urlValueCache.get(key);
        }

        // 缓存未命中或已过期，按原来逻辑生成预签名 URL 并截掉签名参数
        try {
            Date expiration = new Date(System.currentTimeMillis() + SIGN_EXPIRE_MS);
            URL url = cosClient.generatePresignedUrl(cosConfig.getBucketName(), key, expiration);
            // 和原来保持一致：截掉 ?q-sign-algorithm=... 返回基础 URL
            String fileUrl = url.toString().split("\\?q-sign-algorithm")[0];

            // 写入缓存
            urlExpireCache.put(key, System.currentTimeMillis() + SIGN_EXPIRE_MS - CACHE_BUFFER_MS);
            urlValueCache.put(key, fileUrl);

            return fileUrl;
        } catch (Exception e) {
            // 降级：返回公共访问 URL
            return String.format("https://%s.cos.%s.myqcloud.com/%s",
                cosConfig.getBucketName(), cosConfig.getRegion(), key);
        }
    }

    @Override
    public FileUploadResultDTO getFileInfo(String filePath) {
        try {
            ObjectMetadata metadata = cosClient.getObjectMetadata(cosConfig.getBucketName(), filePath);
            FileUploadResultDTO result = new FileUploadResultDTO();
            result.setSuccess(true);
            result.setFilePath(filePath);
            result.setFileSize(metadata.getContentLength());
            result.setFileType(metadata.getContentType());
            result.setFileUrl(getFileUrl(filePath));
            result.setUploadTime(metadata.getLastModified().getTime());
            return result;
        } catch (Exception e) {
            return FileUploadResultDTO.failure("获取文件信息失败: " + e.getMessage());
        }
    }

    private String getFileExtension(String fileName) {
        if (StringUtils.hasText(fileName) && fileName.contains(".")) {
            return fileName.substring(fileName.lastIndexOf("."));
        }
        return "";
    }

    private String generateFileName(String fileExtension) {
        return UUID.randomUUID().toString().replace("-", "") + fileExtension;
    }

    private String buildStoragePath(String path, String fileName) {
        if (ObjectUtils.isEmpty(path)) {
            path = getCurrentDate();
        }
        if (StringUtils.hasText(path)) {
            if (!path.startsWith("/")) path = "/" + path;
            if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
            return path + "/" + fileName;
        }
        return fileName;
    }

    public static String getCurrentDate() {
        LocalDate today = LocalDate.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
        return today.format(formatter);
    }
}
