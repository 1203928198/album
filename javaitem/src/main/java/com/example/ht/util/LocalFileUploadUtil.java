package com.example.ht.util;

import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * 本地文件上传工具类
 */
public class LocalFileUploadUtil {

    /**
     * 允许上传的文件类型
     */
    private static final List<String> ALLOWED_EXTENSIONS = Arrays.asList(
        ".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp",  // 图片
        ".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx",  // 文档
        ".txt", ".md", ".json", ".xml",  // 文本
        ".mp4", ".avi", ".mov", ".wmv", ".flv",  // 视频
        ".mp3", ".wav", ".flac", ".aac",  // 音频
        ".zip", ".rar", ".7z", ".tar", ".gz"  // 压缩包
    );

    /**
     * 最大文件大小（默认10MB）
     */
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;

    /**
     * 检查文件类型是否允许
     */
    public static boolean isAllowedFileType(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return false;
        }
        
        String extension = getFileExtension(fileName).toLowerCase();
        return ALLOWED_EXTENSIONS.contains(extension);
    }

    /**
     * 检查文件大小是否允许
     */
    public static boolean isAllowedFileSize(long fileSize) {
        return fileSize > 0 && fileSize <= MAX_FILE_SIZE;
    }

    /**
     * 检查文件是否有效
     */
    public static boolean isValidFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return false;
        }
        
        String fileName = file.getOriginalFilename();
        long fileSize = file.getSize();
        
        return isAllowedFileType(fileName) && isAllowedFileSize(fileSize);
    }

    /**
     * 获取文件扩展名
     */
    public static String getFileExtension(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "";
        }
        
        int lastDotIndex = fileName.lastIndexOf(".");
        if (lastDotIndex > 0 && lastDotIndex < fileName.length() - 1) {
            return fileName.substring(lastDotIndex);
        }
        return "";
    }

    /**
     * 生成唯一文件名
     */
    public static String generateUniqueFileName(String originalFileName) {
        String extension = getFileExtension(originalFileName);
        String uniqueId = UUID.randomUUID().toString().replace("-", "");
        return uniqueId + extension;
    }

    /**
     * 构建存储路径
     */
    public static String buildStoragePath(String basePath, String fileName) {
        if (basePath == null || basePath.trim().isEmpty()) {
            return fileName;
        }
        
        // 确保路径以/开头，不以/结尾
        if (!basePath.startsWith("/")) {
            basePath = "/" + basePath;
        }
        if (basePath.endsWith("/")) {
            basePath = basePath.substring(0, basePath.length() - 1);
        }
        
        return basePath + "/" + fileName;
    }

    /**
     * 构建按日期分类的存储路径
     */
    public static String buildDateBasedPath(String basePath, String fileName) {
        String datePath = java.time.LocalDate.now().toString().replace("-", "/");
        String fullPath = basePath + "/" + datePath;
        return buildStoragePath(fullPath, fileName);
    }

    /**
     * 获取文件MIME类型
     */
    public static String getMimeType(String fileName) {
        try {
            Path path = Paths.get(fileName);
            return Files.probeContentType(path);
        } catch (IOException e) {
            return "application/octet-stream";
        }
    }

    /**
     * 格式化文件大小
     */
    public static String formatFileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.2f KB", bytes / 1024.0);
        } else if (bytes < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        } else {
            return String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
        }
    }

    /**
     * 清理临时文件
     */
    public static void cleanupTempFile(File tempFile) {
        if (tempFile != null && tempFile.exists()) {
            try {
                Files.delete(tempFile.toPath());
            } catch (IOException e) {
                // 忽略删除失败的错误
            }
        }
    }

    /**
     * 获取文件类型分类
     */
    public static String getFileCategory(String fileName) {
        String extension = getFileExtension(fileName).toLowerCase();
        
        if (Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp").contains(extension)) {
            return "image";
        } else if (Arrays.asList(".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx").contains(extension)) {
            return "document";
        } else if (Arrays.asList(".txt", ".md", ".json", ".xml").contains(extension)) {
            return "text";
        } else if (Arrays.asList(".mp4", ".avi", ".mov", ".wmv", ".flv").contains(extension)) {
            return "video";
        } else if (Arrays.asList(".mp3", ".wav", ".flac", ".aac").contains(extension)) {
            return "audio";
        } else if (Arrays.asList(".zip", ".rar", ".7z", ".tar", ".gz").contains(extension)) {
            return "archive";
        } else {
            return "other";
        }
    }

    /**
     * 验证图片文件
     */
    public static boolean isImageFile(String fileName) {
        String extension = getFileExtension(fileName).toLowerCase();
        return Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp").contains(extension);
    }

    /**
     * 验证文档文件
     */
    public static boolean isDocumentFile(String fileName) {
        String extension = getFileExtension(fileName).toLowerCase();
        return Arrays.asList(".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx").contains(extension);
    }

    /**
     * 创建目录（如果不存在）
     */
    public static boolean createDirectoryIfNotExists(String directoryPath) {
        try {
            Path path = Paths.get(directoryPath);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 检查目录是否存在
     */
    public static boolean directoryExists(String directoryPath) {
        Path path = Paths.get(directoryPath);
        return Files.exists(path) && Files.isDirectory(path);
    }

    /**
     * 获取目录大小（递归计算）
     */
    public static long getDirectorySize(String directoryPath) {
        try {
            Path path = Paths.get(directoryPath);
            if (!Files.exists(path) || !Files.isDirectory(path)) {
                return 0;
            }
            
            return Files.walk(path)
                    .filter(Files::isRegularFile)
                    .mapToLong(p -> {
                        try {
                            return Files.size(p);
                        } catch (IOException e) {
                            return 0;
                        }
                    })
                    .sum();
        } catch (IOException e) {
            return 0;
        }
    }

    /**
     * 清理空目录
     */
    public static boolean cleanEmptyDirectories(String directoryPath) {
        try {
            Path path = Paths.get(directoryPath);
            if (!Files.exists(path) || !Files.isDirectory(path)) {
                return false;
            }
            
            Files.walk(path)
                    .sorted((a, b) -> b.compareTo(a)) // 从深到浅排序
                    .filter(Files::isDirectory)
                    .forEach(dir -> {
                        try {
                            if (Files.list(dir).count() == 0) {
                                Files.delete(dir);
                            }
                        } catch (IOException e) {
                            // 忽略删除失败的错误
                        }
                    });
            
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
