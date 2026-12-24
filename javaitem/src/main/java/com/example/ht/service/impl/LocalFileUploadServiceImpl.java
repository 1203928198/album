package com.example.ht.service.impl;

import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.config.LocalFileConfig;
import com.example.ht.dto.LocalFileItemDTO;
import com.example.ht.dto.LocalFileUploadDTO;
import com.example.ht.dto.LocalFileUploadResultDTO;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.service.FileSecurityService;
import com.example.ht.service.LocalFileUploadService;
import com.example.ht.util.VideoCoverUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * 本地文件上传服务实现类
 */
@Slf4j
@Service
public class LocalFileUploadServiceImpl implements LocalFileUploadService {

    @Autowired
    private LocalFileConfig localFileConfig;

    @Autowired
    private FileSecurityService fileSecurityService;

    @Autowired
    private SystemConfigService systemConfigService;

    private Path uploadBasePath;

    @PostConstruct
    public void init() {
        uploadBasePath = Paths.get(localFileConfig.getUploadPath());
        try {
            if (!Files.exists(uploadBasePath)) {
                Files.createDirectories(uploadBasePath);
            }
        } catch (IOException e) {
            throw new RuntimeException("无法创建上传目录: " + uploadBasePath, e);
        }
    }

    @Override
    public LocalFileUploadResultDTO uploadFile(LocalFileUploadDTO uploadDTO) throws IOException {
        if (uploadDTO.getFile() == null || uploadDTO.getFile().isEmpty()) {
            return LocalFileUploadResultDTO.failure("上传文件不能为空");
        }
        return uploadFile(uploadDTO.getFile(), uploadDTO.getPath(),
                         uploadDTO.getDateBasedStorage(), uploadDTO.getKeepOriginalName());
    }

    @Override
    public LocalFileUploadResultDTO uploadFile(MultipartFile file, String path) throws IOException {
        return uploadFile(file, path, true, false);
    }

    @Override
    public List<LocalFileUploadResultDTO> uploadFiles(List<MultipartFile> files, String path) throws IOException {
        List<LocalFileUploadResultDTO> results = new ArrayList<>();
        for (MultipartFile file : files) {
            // 为每个文件进行安全校验
            FileSecurityService.FileSecurityResult securityResult = fileSecurityService.validateFile(file);
            if (!securityResult.isValid()) {
                // 如果安全校验失败，记录失败结果并继续处理下一个文件
                LocalFileUploadResultDTO failureResult = LocalFileUploadResultDTO.failure(
                    "文件安全校验失败: " + securityResult.getErrorMessage());
                results.add(failureResult);
                continue;
            }

            results.add(uploadFile(file, path));
        }
        return results;
    }

    private LocalFileUploadResultDTO uploadFile(MultipartFile file, String path,
                                                Boolean dateBasedStorage, Boolean keepOriginalName) throws IOException{

//        long startTime = System.nanoTime();
//        LocalFileUploadResultDTO localFileUploadResultDTO = uploadFileV1(file, path, dateBasedStorage, keepOriginalName);
//        long endTime = System.nanoTime();
//        long durationMs = (endTime - startTime) / 1_000_000;
//        startTime = System.nanoTime();
        LocalFileUploadResultDTO localFileUploadResultDTO = uploadFileV2(file, path, dateBasedStorage, keepOriginalName);
//        endTime = System.nanoTime();
//        long durationMs2 = (endTime - startTime) / 1_000_000;
//        log.debug("耗时: " + (durationMs - durationMs2) + " ns");
        return  localFileUploadResultDTO;


    }
    private LocalFileUploadResultDTO uploadFileV1(MultipartFile file, String path,
                                              Boolean dateBasedStorage, Boolean keepOriginalName) throws IOException {
        try {
            // 1. 使用FileSecurityService进行全面安全校验
            FileSecurityService.FileSecurityResult securityResult = fileSecurityService.validateFile(file);
            if (!securityResult.isValid()) {
                return LocalFileUploadResultDTO.failure("文件安全校验失败: " + securityResult.getErrorMessage());
            }

            // 2. 原有的基础文件校验
            if (!isValidFile(file)) {
                return LocalFileUploadResultDTO.failure("文件类型或大小不符合要求");
            }

            String originalFileName = file.getOriginalFilename();
            String fileExtension = getFileExtension(originalFileName);
            String fileName = keepOriginalName ? originalFileName : generateUniqueFileName(fileExtension);

            Path storagePath = dateBasedStorage ?
                buildDateBasedStoragePath(path, fileName) : buildStoragePath(path, fileName);

            Files.createDirectories(storagePath.getParent());
            Files.copy(file.getInputStream(), storagePath, StandardCopyOption.REPLACE_EXISTING);

            String fileUrl = getFileUrl(storagePath.toString());
            String mimeType = Files.probeContentType(storagePath);
            if (mimeType == null) mimeType = "application/octet-stream";

            // 4. 【新增逻辑】如果是视频，生成封面
            // ==========================================
            String coverUrl = null;
            String coverPath = null;

            // 判断 MIME 类型是否为视频
            if (mimeType != null && mimeType.startsWith("video/")) {
                try {
                    // 获取视频所在的目录路径和文件名
                    String videoDir = storagePath.getParent().toString();
                    String videoName = storagePath.getFileName().toString();

                    // 调用工具类生成封面 (跳过前3帧，避免黑帧)
                    Map<String, Object> coverResult = VideoCoverUtils.getVedioImg(videoDir, videoName, 3);

                    if (coverResult != null && coverResult.containsKey("imgPath")) {
                        String generatedCoverPath = (String) coverResult.get("imgPath");

                        // 这里的 coverPath 是绝对路径，我们需要把它转换成 URL
                        coverPath = generatedCoverPath;
                        coverUrl = getFileUrl(generatedCoverPath);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    // 注意：这里建议只打印日志，不要影响主文件上传流程
                    // 如果因为视频损坏导致封面生成失败，文件依然算上传成功
                }
            }


            return LocalFileUploadResultDTO.success(
                fileUrl, normalizeFilePath(storagePath.toString()), originalFileName, fileName,
                file.getSize(), fileExtension, mimeType
            );

        } catch (IOException e) {
            return LocalFileUploadResultDTO.failure("文件上传失败: " + e.getMessage());
        }
    }


    private LocalFileUploadResultDTO uploadFileV2(MultipartFile file, String path,
                                                Boolean dateBasedStorage, Boolean keepOriginalName) throws IOException {
        try {
            // 1. 安全校验（保持不变）
            FileSecurityService.FileSecurityResult securityResult = fileSecurityService.validateFile(file);
            if (!securityResult.isValid()) {
                return LocalFileUploadResultDTO.failure("文件安全校验失败: " + securityResult.getErrorMessage());
            }

            if (!isValidFile(file)) {
                return LocalFileUploadResultDTO.failure("文件类型或大小不符合要求");
            }

            String originalFileName = file.getOriginalFilename();
            String fileExtension = getFileExtension(originalFileName);
            String fileName = keepOriginalName ? originalFileName : generateUniqueFileName(fileExtension);

            Path storagePath = dateBasedStorage ?
                    buildDateBasedStoragePath(path, fileName) : buildStoragePath(path, fileName);

            Files.createDirectories(storagePath.getParent());

            String mimeType = getMimeTypeFromExtension(fileExtension);

            if (isImage(mimeType)) {
                compressAndSaveImage(file, storagePath, fileExtension);
            } else {
                try (InputStream in = file.getInputStream();
                     OutputStream out = Files.newOutputStream(storagePath,
                             StandardOpenOption.CREATE,
                             StandardOpenOption.TRUNCATE_EXISTING,
                             StandardOpenOption.WRITE)) {
                    byte[] buffer = new byte[65536]; // 64KB 缓冲区
                    int bytesRead;
                    while ((bytesRead = in.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                }
            }

            if (mimeType == null) {
                mimeType = Files.probeContentType(storagePath);
            }
            if (mimeType == null) {
                mimeType = "application/octet-stream";
            }

            String fileUrl = getFileUrl(storagePath.toString());

            // ==================== 优化点 3：视频封面异步生成 ====================
            // 优化前：同步调用 VideoCoverUtils.getVedioImg()
            //   - 视频封面生成涉及 FFmpeg 进程调用，耗时可达数秒甚至数十秒
            //   - 用户上传等待时间 = 文件写入时间 + 封面生成时间
            //
            // 优化后：将封面生成提交到异步线程池
            //   - 用户上传等待时间 = 仅文件写入时间
            //   - 封面在后台生成，不影响上传响应速度
            if (mimeType.startsWith("video/")) {
                final Path finalStoragePath = storagePath;
                CompletableFuture.runAsync(() -> {
                    try {
                        String videoDir = finalStoragePath.getParent().toString();
                        String videoName = finalStoragePath.getFileName().toString();
                        Map<String, Object> coverResult = VideoCoverUtils.getVedioImg(videoDir, videoName, 3);
                        if (coverResult != null && coverResult.containsKey("imgPath")) {
                            String generatedCoverPath = (String) coverResult.get("imgPath");
                            String coverUrl = getFileUrl(generatedCoverPath);
                            log.info("视频封面异步生成成功: {}", coverUrl);
                            // TODO: 如果需要将 coverUrl 持久化到数据库，可在此处调用 Service
                        }
                    } catch (Exception e) {
                        log.warn("异步生成视频封面失败，不影响文件上传: {}", finalStoragePath, e);
                    }
                });
            }

            return LocalFileUploadResultDTO.success(
                    fileUrl, normalizeFilePath(storagePath.toString()), originalFileName, fileName,
                    file.getSize(), fileExtension, mimeType
            );

        } catch (IOException e) {
            return LocalFileUploadResultDTO.failure("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 根据文件扩展名快速获取 MIME 类型，避免额外的文件系统 I/O
     */
    private String getMimeTypeFromExtension(String extension) {
        if (extension == null || extension.isEmpty()) return null;
        switch (extension.toLowerCase()) {
            case ".jpg": case ".jpeg": return "image/jpeg";
            case ".png":  return "image/png";
            case ".gif":  return "image/gif";
            case ".webp": return "image/webp";
            case ".svg":  return "image/svg+xml";
            case ".mp4":  return "video/mp4";
            case ".mov":  return "video/quicktime";
            case ".avi":  return "video/x-msvideo";
            case ".webm": return "video/webm";
            case ".pdf":  return "application/pdf";
            case ".zip":  return "application/zip";
            default:      return null;
        }
    }


    @Override
    public boolean deleteFile(String filePath) {
        try {
            Path path = Paths.get(filePath);
            return Files.exists(path) && Files.deleteIfExists(path);
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public String getFileUrl(String filePath) {
        String relativePath = filePath.replace(uploadBasePath.toString(), "").replace("\\", "/");
        if (!relativePath.startsWith("/")) {
            relativePath = "/" + relativePath;
        }

        // 从统一域名配置获取文件基础URL
        String fileBaseUrl = systemConfigService.getFileBaseUrl();
        if (StringUtils.hasText(fileBaseUrl)) {
            return fileBaseUrl + relativePath;
        }

        // 降级：使用本地配置（保持原有逻辑）
        String protocol = "http";
        String serverAddress = localFileConfig.getServerAddress();
        String serverPort = localFileConfig.getServerPort();
        String contextPath = localFileConfig.getContextPath();
        String urlPrefix = localFileConfig.getUrlPrefix();

        StringBuilder baseUrl = new StringBuilder();
        baseUrl.append(protocol).append("://").append(serverAddress);
        if (!"80".equals(serverPort)) {
            baseUrl.append(":").append(serverPort);
        }
        if (StringUtils.hasText(contextPath)) {
            baseUrl.append(contextPath);
        }
        baseUrl.append(urlPrefix).append(relativePath);
        return baseUrl.toString();
    }

    @Override
    public boolean fileExists(String filePath) {
        return Files.exists(Paths.get(filePath));
    }

    @Override
    public LocalFileUploadResultDTO getFileInfo(String filePath) {
        try {
            Path path = Paths.get(filePath);
            if (!Files.exists(path)) {
                return LocalFileUploadResultDTO.failure("文件不存在");
            }

            String fileName = path.getFileName().toString();
            String fileExtension = getFileExtension(fileName);
            String mimeType = Files.probeContentType(path);
            if (mimeType == null) mimeType = "application/octet-stream";

            return LocalFileUploadResultDTO.success(
                getFileUrl(filePath), filePath, fileName, fileName,
                Files.size(path), fileExtension, mimeType
            );

        } catch (IOException e) {
            return LocalFileUploadResultDTO.failure("获取文件信息失败: " + e.getMessage());
        }
    }

    @Override
    public boolean createDirectory(String directoryPath) {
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

    @Override
    public List<String> getFileList(String directoryPath) {
        List<String> fileList = new ArrayList<>();
        try {
            Path path = Paths.get(directoryPath);
            if (Files.exists(path) && Files.isDirectory(path)) {
                Files.list(path).forEach(filePath -> fileList.add(filePath.getFileName().toString()));
            }
        } catch (IOException e) {
            // 忽略错误
        }
        return fileList;
    }

    /** 分页列出文件时递归的最大深度（防止目录过深导致扫描失控） */
    private static final int MAX_SCAN_DEPTH = 12;

    /** 分页列出文件时单次扫描的文件数上限 */
    private static final int MAX_SCAN_FILES = 20000;

    /** 分页列出文件的默认每页条数 */
    private static final int DEFAULT_LIST_PAGE_SIZE = 20;

    /** 分页列出文件的最大每页条数 */
    private static final int MAX_LIST_PAGE_SIZE = 200;

    /** 列文件时的时间格式 */
    private static final DateTimeFormatter LIST_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public PageResult<LocalFileItemDTO> pageFiles(int page, int size, String directoryPath, String keyword) {
        int safePage = Math.max(page, 1);
        int safeSize = (size < 1 || size > MAX_LIST_PAGE_SIZE) ? DEFAULT_LIST_PAGE_SIZE : size;

        Path scanRoot = resolveScanRoot(directoryPath);
        if (scanRoot == null) {
            throw new BusinessException(ErrorCode.FILE_PATH_INVALID.code(), "目录不存在或不在本地上传根目录内");
        }

        String kw = StringUtils.hasText(keyword) ? keyword.trim().toLowerCase() : null;

        List<FileEntry> matched = new ArrayList<>();
        try (java.util.stream.Stream<Path> stream = Files.walk(scanRoot, MAX_SCAN_DEPTH)) {
            Iterator<Path> iterator = stream.iterator();
            while (iterator.hasNext() && matched.size() < MAX_SCAN_FILES) {
                Path current = iterator.next();
                if (!Files.isRegularFile(current)) {
                    continue;
                }
                // 与 LocalFileUploadResultDTO.filePath 的差异：这里不调用 normalizeFilePath()。
                // 该方法会给 Windows 盘符路径加前导 "/"（如 "/F:/uploads/a.jpg"），
                // 而 Paths.get("/F:/uploads/a.jpg") 在 Windows 上抛 InvalidPathException
                // （Illegal char <:> at index 2），导致回传该路径给 /local-file/delete?filePath= 必然失败。
                String absolutePath = current.toAbsolutePath().normalize().toString().replace("\\", "/");
                String name = current.getFileName().toString();
                if (kw != null && !name.toLowerCase().contains(kw)
                        && !absolutePath.toLowerCase().contains(kw)) {
                    continue;
                }
                long lastModified = 0L;
                long fileSize = 0L;
                try {
                    lastModified = Files.getLastModifiedTime(current).toMillis();
                    fileSize = Files.size(current);
                } catch (IOException e) {
                    log.debug("读取文件元数据失败: {}", current, e);
                }
                matched.add(new FileEntry(current, absolutePath, name, fileSize, lastModified));
            }
        } catch (IOException e) {
            log.error("扫描本地文件失败: root={}", scanRoot, e);
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND.code(), "读取文件列表失败");
        }

        // 按修改时间倒序（新文件在前）
        matched.sort(Comparator.comparingLong((FileEntry entry) -> entry.lastModified).reversed());

        List<LocalFileItemDTO> items = new ArrayList<>();
        int fromIndex = (safePage - 1) * safeSize;
        for (int i = fromIndex; i < matched.size() && items.size() < safeSize; i++) {
            FileEntry entry = matched.get(i);
            LocalFileItemDTO item = new LocalFileItemDTO();
            item.setId(shortHash(entry.absolutePath));
            item.setName(entry.name);
            item.setPath(entry.absolutePath);
            item.setUrl(buildAccessUrl(entry));
            item.setType(resolveFileType(entry.name));
            item.setSize(entry.fileSize);
            item.setUpdateTime(entry.lastModified > 0
                    ? LIST_TIME_FORMATTER.format(toLocalDateTime(entry.lastModified))
                    : null);
            items.add(item);
        }

        log.info("分页列出本地文件: root={}, keyword={}, page={}, size={}, total={}",
                scanRoot, keyword, safePage, safeSize, matched.size());
        return new PageResult<>(items, matched.size(), safePage, safeSize);
    }

    /**
     * 解析扫描根目录：为空取上传根；相对路径按上传根解析；
     * 必须是上传根内的已存在目录（防止越权扫描任意磁盘目录）
     */
    private Path resolveScanRoot(String directoryPath) {
        Path base = uploadBasePath.toAbsolutePath().normalize();
        if (!StringUtils.hasText(directoryPath)) {
            return Files.isDirectory(base) ? base : null;
        }
        Path candidate;
        try {
            candidate = Paths.get(directoryPath.trim());
        } catch (Exception e) {
            return null;
        }
        if (!candidate.isAbsolute()) {
            candidate = base.resolve(candidate);
        }
        candidate = candidate.toAbsolutePath().normalize();
        if (!candidate.startsWith(base) || !Files.isDirectory(candidate)) {
            return null;
        }
        return candidate;
    }

    /**
     * 生成文件访问URL：以配置的上传根为基准计算相对路径后交给 getFileUrl，
     * 兼容 file.upload.path 为相对路径（如默认的 ./uploads）的情况
     */
    private String buildAccessUrl(FileEntry entry) {
        try {
            return getFileUrl(uploadBasePath.toString() + "/"
                    + uploadBasePath.toAbsolutePath().normalize()
                            .relativize(entry.path.toAbsolutePath().normalize())
                            .toString().replace("\\", "/"));
        } catch (Exception e) {
            log.warn("生成文件访问URL失败: {}", entry.absolutePath, e);
            return null;
        }
    }

    /** 文件类型：扩展名（不含点、小写）；无扩展名返回 unknown */
    private String resolveFileType(String fileName) {
        String extension = getFileExtension(fileName);
        if (extension == null || extension.isEmpty()) {
            return "unknown";
        }
        return extension.substring(1).toLowerCase();
    }

    /** 稳定标识：规范化绝对路径的 SHA-256 前16位十六进制 */
    private String shortHash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(16);
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", hash[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("计算文件标识失败，回退 hashCode: {}", value);
            return Integer.toHexString(value.hashCode());
        }
    }

    /** 毫秒时间戳 → 本地时间（避免依赖 SimpleDateFormat 的线程安全问题） */
    private static LocalDateTime toLocalDateTime(long millis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
    }

    /** 文件扫描中间结果 */
    private static final class FileEntry {
        private final Path path;
        private final String absolutePath;
        private final String name;
        private final long fileSize;
        private final long lastModified;

        private FileEntry(Path path, String absolutePath, String name, long fileSize, long lastModified) {
            this.path = path;
            this.absolutePath = absolutePath;
            this.name = name;
            this.fileSize = fileSize;
            this.lastModified = lastModified;
        }
    }

    @Override
    public boolean copyFile(String sourcePath, String targetPath) {
        try {
            Path source = Paths.get(sourcePath);
            Path target = Paths.get(targetPath);

            if (!Files.exists(source)) return false;

            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public boolean moveFile(String sourcePath, String targetPath) {
        try {
            Path source = Paths.get(sourcePath);
            Path target = Paths.get(targetPath);

            if (!Files.exists(source)) return false;

            Files.createDirectories(target.getParent());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }


    /***
     * todo【important-xiesz】 这里采用v2的方案。但是感觉都不好。建议采用minio做上传性能更好
     * V1: 直接File写。V2.改为流上传
     * @param url
     * @param path
     * @param createVideoCover
     * @return
     */
    @Override
    public LocalFileUploadResultDTO uploadFromUrl(String url, String path, boolean createVideoCover) {
        long startTime = System.nanoTime();
        LocalFileUploadResultDTO localFileUploadResultDTO = uploadFromUrlV2(url, path, createVideoCover);
        long endTime = System.nanoTime();
        long durationMs = (endTime - startTime) / 1_000_000;
        System.out.println("耗时: " + (endTime - startTime) + " ns");
        return  localFileUploadResultDTO;
    }

    /***
     * 原始上传方案，直接通过File写，没有流概念
     * @param url
     * @param path
     * @param createVideoCover
     * @return
     */
    LocalFileUploadResultDTO uploadFromUrlV1(String url, String path, boolean createVideoCover){
        try {
            java.net.URL imageUrl = new java.net.URL(url);
            java.net.HttpURLConnection connection = (java.net.HttpURLConnection) imageUrl.openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.setRequestProperty("Referer", "https://szwego.com");

            int responseCode = connection.getResponseCode();
            if (responseCode != java.net.HttpURLConnection.HTTP_OK) {
                return LocalFileUploadResultDTO.failure("下载外部图片失败，HTTP状态码: " + responseCode);
            }

            String contentType = connection.getContentType();
            if (contentType == null || (!contentType.startsWith("image/") && !contentType.startsWith("video/"))) {
                return LocalFileUploadResultDTO.failure("无效的文件类型: " + contentType);
            }

            String extension = getExtensionFromContentType(contentType);
            if (extension.isEmpty()) {
                extension = getExtensionFromUrl(url);
            }
            if (extension.isEmpty()) {
                extension = ".jpg";
            }

            byte[] imageBytes;
            try (java.io.InputStream inputStream = connection.getInputStream()) {
                imageBytes = cn.hutool.core.io.IoUtil.readBytes(inputStream);
            }

            if (imageBytes == null || imageBytes.length == 0) {
                return LocalFileUploadResultDTO.failure("下载图片内容为空");
            }

            long fileSize = imageBytes.length;
            if (fileSize > localFileConfig.getMaxFileSize()) {
                return LocalFileUploadResultDTO.failure("文件大小超出限制，最大支持 " + (localFileConfig.getMaxFileSize() / 1024 / 1024) + "MB");
            }

            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(imageBytes);
            StringBuilder sha256Builder = new StringBuilder(64);
            for (byte b : hash) {
                sha256Builder.append(String.format("%02x", b));
            }
            String sha256 = sha256Builder.toString();

            String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            String subPath = (path != null && !path.isEmpty()) ? path : "images/product";
            if (!subPath.endsWith("/")) {
                subPath += "/";
            }
            subPath += datePath + "/";

            Path targetDir = uploadBasePath.resolve(subPath.replace("/", java.io.File.separator));
            Files.createDirectories(targetDir);

            String uniqueFileName = generateUniqueFileName(extension);
            Path targetPath = targetDir.resolve(uniqueFileName);

            Files.write(targetPath, imageBytes);

            String finalExtension = extension;

            // 视频文件 生成封面
            if (createVideoCover &&
                    (
                            contentType.startsWith("video")
                                    || Arrays.stream(new String[]{
                                    "mp4", "mov", "avi", "m3u8"
                            }).anyMatch(targetExtension -> finalExtension.endsWith(targetExtension))
                    )
            ) {
                extractVideoThumb(targetDir.toString(), uniqueFileName);
            }

            String storedPath = subPath + uniqueFileName;

            // 此处多了一个 /files
            // String fileUrl = localFileConfig.getUrlPrefix() + "/files/" + storedPath.replace("\\", "/");
            String fileUrl = localFileConfig.getUrlPrefix() + "/" + storedPath.replace("\\", "/");

            LocalFileUploadResultDTO result = new LocalFileUploadResultDTO();
            result.setSuccess(true);
            result.setFilePath(storedPath);
            result.setFileUrl(fileUrl);
            result.setOriginalFileName(url.substring(url.lastIndexOf('/') + 1));
            result.setStoredFileName(uniqueFileName);
            result.setMimeType(contentType);
            result.setFileSize(fileSize);
            result.setSha256(sha256);

            return result;

        } catch (Exception e) {
            log.error("从URL上传文件失败: {}", url, e);
            return LocalFileUploadResultDTO.failure("从URL上传文件失败: " + e.getMessage());
        }
    }


    /**
     * 【核心优化】从URL上传文件
     * 1. 移除了将整个文件加载到内存的步骤，改为流式处理。
     * 2. 使用缓冲区边读边写，极大降低了内存占用，提升了大文件处理速度和稳定性。
     * 3. 同时计算SHA-256，避免了二次读取文件。
     */
    private LocalFileUploadResultDTO uploadFromUrlV2(String url, String path, boolean createVideoCover) {
        HttpURLConnection connection = null;
        try {
            URL imageUrl = new URL(url);
            connection = (HttpURLConnection) imageUrl.openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(30000); // 增加读取超时时间
            connection.setRequestProperty("User-Agent", "Mozilla/5.0");
            connection.setRequestProperty("Referer", "https://szwego.com");

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                return LocalFileUploadResultDTO.failure("下载外部图片失败，HTTP状态码: " + responseCode);
            }

            String contentType = connection.getContentType();
            if (contentType == null || (!contentType.startsWith("image/") && !contentType.startsWith("video/"))) {
                return LocalFileUploadResultDTO.failure("无效的文件类型: " + contentType);
            }

            String extension = getExtensionFromContentType(contentType);
            if (extension.isEmpty()) {
                extension = getExtensionFromUrl(url);
            }
            if (extension.isEmpty()) {
                extension = ".jpg";
            }

            // --- 开始流式处理 ---
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long fileSize = 0;
            byte[] buffer = new byte[8192]; // 8KB 缓冲区
            int bytesRead;

            String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            String subPath = (path != null && !path.isEmpty()) ? path : "images/product";
            if (!subPath.endsWith("/")) {
                subPath += "/";
            }
            subPath += datePath + "/";
            Path targetDir = uploadBasePath.resolve(subPath.replace("/", java.io.File.separator));
            Files.createDirectories(targetDir);

            String uniqueFileName = generateUniqueFileName(extension);
            Path targetPath = targetDir.resolve(uniqueFileName);

            // 使用 try-with-resources 自动关闭流
            try (InputStream inputStream = connection.getInputStream();
                 OutputStream outputStream = Files.newOutputStream(targetPath)) {
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                    digest.update(buffer, 0, bytesRead); // 边写入边计算哈希
                    fileSize += bytesRead;
                }
            }

            if (fileSize == 0) {
                Files.deleteIfExists(targetPath); // 清理空文件
                return LocalFileUploadResultDTO.failure("下载图片内容为空");
            }

            if (fileSize > localFileConfig.getMaxFileSize()) {
                Files.deleteIfExists(targetPath); // 清理超大文件
                return LocalFileUploadResultDTO.failure("文件大小超出限制，最大支持 " + (localFileConfig.getMaxFileSize() / 1024 / 1024) + "MB");
            }

            byte[] hash = digest.digest();
            StringBuilder sha256Builder = new StringBuilder(64);
            for (byte b : hash) {
                sha256Builder.append(String.format("%02x", b));
            }
            String sha256 = sha256Builder.toString();

            String finalExtension = extension;
            // 视频文件生成封面
            if (createVideoCover && (contentType.startsWith("video") ||
                    Arrays.stream(new String[]{"mp4", "mov", "avi", "m3u8"}).anyMatch(targetExtension -> finalExtension.endsWith(targetExtension)))) {
                extractVideoThumb(targetDir.toString(), uniqueFileName);
            }

            String storedPath = subPath + uniqueFileName;
            String fileUrl = localFileConfig.getUrlPrefix() + "/" + storedPath.replace("\\", "/");

            LocalFileUploadResultDTO result = new LocalFileUploadResultDTO();
            result.setSuccess(true);
            result.setFilePath(storedPath);
            result.setFileUrl(fileUrl);
            result.setOriginalFileName(url.substring(url.lastIndexOf('/') + 1));
            result.setStoredFileName(uniqueFileName);
            result.setMimeType(contentType);
            result.setFileSize(fileSize);
            result.setSha256(sha256);
            return result;

        } catch (Exception e) {
            log.error("从URL上传文件失败: {}", url, e);
            return LocalFileUploadResultDTO.failure("从URL上传文件失败: " + e.getMessage());
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** 文本内容上传大小上限：256KB */
    private static final long MAX_TEXT_UPLOAD_BYTES = 256L * 1024;

    /** PEM 文件 MIME 类型 */
    private static final String TEXT_PEM_MIME_TYPE = "application/x-pem-file";

    @Override
    public LocalFileUploadResultDTO uploadText(String content, String subPath, String fileName) {
        try {
            if (content == null || content.trim().isEmpty()) {
                return LocalFileUploadResultDTO.failure("文本内容为空");
            }
            // 统一换行符并去除首尾空白后按 UTF-8 落盘，避免不同平台换行差异
            byte[] contentBytes = content.replace("\r\n", "\n").replace('\r', '\n').trim()
                    .getBytes(StandardCharsets.UTF_8);
            if (contentBytes.length == 0) {
                return LocalFileUploadResultDTO.failure("文本内容为空");
            }
            if (contentBytes.length > MAX_TEXT_UPLOAD_BYTES) {
                return LocalFileUploadResultDTO.failure("文本内容大小超出限制，最大支持256KB");
            }

            String safePath = normalizeTextSubPath(subPath);
            if (safePath == null) {
                return LocalFileUploadResultDTO.failure("文件存储路径非法");
            }
            String safeFileName = normalizeTextFileName(fileName);
            if (safeFileName == null) {
                return LocalFileUploadResultDTO.failure("文件名非法");
            }

            // 与 /local-file 上传一致：相对上传根目录写入 path 子目录
            Path targetDir = uploadBasePath.resolve(safePath.replace("/", File.separator));
            Files.createDirectories(targetDir);

            // 同名文件（如同秒重复上传/重名）自动追加随机后缀，避免覆盖历史记录对应文件
            Path targetPath = resolveUniqueTarget(targetDir, safeFileName);
            byte[] toWrite = ensureTrailingNewline(contentBytes);
            Files.write(targetPath, toWrite,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);

            String storedFileName = targetPath.getFileName().toString();
            String fileUrl = getFileUrl(targetPath.toString());
            LocalFileUploadResultDTO result = LocalFileUploadResultDTO.success(
                    fileUrl, normalizeFilePath(targetPath.toString()),
                    safeFileName, storedFileName,
                    (long) toWrite.length, ".pem", TEXT_PEM_MIME_TYPE);
            result.setSha256(sha256Hex(toWrite));
            return result;

        } catch (Exception e) {
            log.error("文本内容转存失败: path={}, fileName={}", subPath, fileName, e);
            return LocalFileUploadResultDTO.failure("文本内容转存失败: " + e.getMessage());
        }
    }

    /**
     * 规范化存储子目录：仅允许安全相对路径，杜绝路径穿越
     */
    private String normalizeTextSubPath(String subPath) {
        if (!StringUtils.hasText(subPath)) {
            return null;
        }
        String normalized = subPath.trim().replace("\\", "/");
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (!StringUtils.hasText(normalized) || normalized.contains("..")) {
            return null;
        }
        if (!normalized.matches("[0-9a-zA-Z_./-]+")) {
            return null;
        }
        return normalized;
    }

    /**
     * 规范化文件名：仅保留安全的单段文件名，缺失 .pem 后缀时自动补齐
     */
    private String normalizeTextFileName(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return null;
        }
        String name = fileName.trim().replace("\\", "/");
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (!StringUtils.hasText(name) || name.length() > 120) {
            return null;
        }
        if (!name.matches("[0-9a-zA-Z._-]+") || name.replace(".", "").isEmpty()) {
            return null;
        }
        if (!name.toLowerCase().endsWith(".pem")) {
            name = name + ".pem";
        }
        return name;
    }

    /**
     * 若目标文件已存在，在文件名主干后追加随机后缀，返回不冲突的落盘路径
     */
    private Path resolveUniqueTarget(Path targetDir, String fileName) {
        String base = fileName;
        String ext = "";
        int dot = fileName.lastIndexOf('.');
        if (dot > 0) {
            base = fileName.substring(0, dot);
            ext = fileName.substring(dot);
        }
        Path candidate = targetDir.resolve(fileName);
        int attempts = 0;
        while (Files.exists(candidate) && attempts++ < 50) {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
            candidate = targetDir.resolve(base + "-" + suffix + ext);
        }
        return candidate;
    }

    /**
     * PEM 文本末尾补齐换行符，兼容部分严格解析的证书工具
     */
    private byte[] ensureTrailingNewline(byte[] bytes) {
        if (bytes.length == 0 || bytes[bytes.length - 1] == (byte) '\n') {
            return bytes;
        }
        byte[] withNewline = Arrays.copyOf(bytes, bytes.length + 1);
        withNewline[bytes.length] = (byte) '\n';
        return withNewline;
    }

    /**
     * 计算字节内容 SHA-256（十六进制），失败返回 null 不影响落盘
     */
    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("计算SHA256失败: {}", e.getMessage());
            return null;
        }
    }

    private String getExtensionFromContentType(String contentType) {
        if (contentType == null) return "";
        switch (contentType.toLowerCase()) {
            case "image/jpeg": return ".jpg";
            case "image/png": return ".png";
            case "image/gif": return ".gif";
            case "image/webp": return ".webp";
            case "image/svg+xml": return ".svg";
            case "video/mp4": return ".mp4";
            case "video/quicktime": return ".mov";
            case "video/x-msvideo": return ".avi";
            default:
                if (contentType.startsWith("image/")) {
                    return "." + contentType.substring("image/".length());
                }
                if (contentType.startsWith("video/")) {
                    return "." + contentType.substring("video/".length());
                }
                return "";
        }
    }

    private String getExtensionFromUrl(String url) {
        try {
            String path = new java.net.URL(url).getPath();
            int dotIndex = path.lastIndexOf('.');
            if (dotIndex > 0 && dotIndex < path.length() - 1) {
                String ext = path.substring(dotIndex).toLowerCase();
                if (ext.length() <= 10) {
                    return ext;
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return "";
    }

    private boolean isValidFile(MultipartFile file) {
        if (file == null || file.isEmpty()) return false;

        if (file.getSize() > localFileConfig.getMaxFileSize()) return false;

        String fileName = file.getOriginalFilename();
        if (fileName == null || fileName.isEmpty()) return false;

        String extension = getFileExtension(fileName).toLowerCase();
        String[] allowedTypes = localFileConfig.getAllowedTypes().split(",");

        for (String allowedType : allowedTypes) {
            if (("." + allowedType.trim()).equals(extension)) {
                return true;
            }
        }
        return false;
    }

    private String getFileExtension(String fileName) {
        if (fileName == null || fileName.isEmpty()) return "";

        int lastDotIndex = fileName.lastIndexOf(".");
        if (lastDotIndex > 0 && lastDotIndex < fileName.length() - 1) {
            return fileName.substring(lastDotIndex);
        }
        return "";
    }

    private String generateUniqueFileName(String fileExtension) {
        return UUID.randomUUID().toString().replace("-", "") + fileExtension;
    }

    private Path buildStoragePath(String path, String fileName) {
        Path storagePath = uploadBasePath;

        if (StringUtils.hasText(path)) {
            if (!path.startsWith("/")) path = "/" + path;
            if (path.endsWith("/")) path = path.substring(0, path.length() - 1);
            storagePath = storagePath.resolve(path.substring(1));
        }

        return storagePath.resolve(fileName);
    }

    private Path buildDateBasedStoragePath(String path, String fileName) {
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String fullPath = path != null ? path + "/" + datePath : datePath;
        return buildStoragePath(fullPath, fileName);
    }
    /**
     * 统一文件路径格式为Unix风格
     */
    private String normalizeFilePath(String filePath) {
        if (filePath == null || filePath.trim().isEmpty()) {
            return filePath;
        }

        // 替换反斜杠为正斜杠
        String normalized = filePath.replace("\\", "/");

        // 移除开头的相对路径标识（如"./"）
        if (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }

        // 移除开头的当前目录引用（如".\"）
        if (normalized.startsWith(".\\")) {
            normalized = normalized.substring(2).replace("\\", "/");
        }

        // 确保路径以斜杠开头（如果是相对路径）
        if (!normalized.startsWith("/") && !normalized.contains("://")) {
            normalized = "/" + normalized;
        }

        return normalized;
    }

    /**
     * 抽取视频的封面
     * 保存路径 文件后缀改为 jpeg
     * 
     * @param videoDir
     * @param videoName
     */
    private void extractVideoThumb (String videoDir, String videoName) {
        try {
            // 调用工具类生成封面 (跳过前3帧，避免黑帧)
            Map<String, Object> coverResult = VideoCoverUtils.getVedioImg(videoDir, videoName, 3);

        } catch (Exception e) {
            log.error("生成视频封面失败: {}", e.getMessage());
            // 注意：这里建议只打印日志，不要影响主文件上传流程
            // 如果因为视频损坏导致封面生成失败，文件依然算上传成功
        }
    }

    private static final int MAX_IMAGE_WIDTH = 980;
    private static final float COMPRESSION_QUALITY = 0.85f;

    private boolean isImage(String mimeType) {
        return mimeType != null && mimeType.startsWith("image/");
    }

    private void compressAndSaveImage(MultipartFile file, Path storagePath, String fileExtension) throws IOException {
        try {
            BufferedImage originalImage = ImageIO.read(file.getInputStream());
            if (originalImage == null) {
                log.warn("无法读取图片，直接保存原文件");
                try (InputStream in = file.getInputStream();
                     OutputStream out = Files.newOutputStream(storagePath,
                             StandardOpenOption.CREATE,
                             StandardOpenOption.TRUNCATE_EXISTING,
                             StandardOpenOption.WRITE)) {
                    byte[] buffer = new byte[65536];
                    int bytesRead;
                    while ((bytesRead = in.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                }
                return;
            }

            int originalWidth = originalImage.getWidth();
            int originalHeight = originalImage.getHeight();

            if (originalWidth <= MAX_IMAGE_WIDTH) {
                saveImageWithCompression(originalImage, storagePath.toFile(), fileExtension);
                return;
            }

            double ratio = (double) MAX_IMAGE_WIDTH / originalWidth;
            int newWidth = MAX_IMAGE_WIDTH;
            int newHeight = (int) (originalHeight * ratio);

            BufferedImage resizedImage = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = resizedImage.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(originalImage, 0, 0, newWidth, newHeight, null);
            g.dispose();

            saveImageWithCompression(resizedImage, storagePath.toFile(), fileExtension);
        } catch (IOException e) {
            log.error("图片压缩失败，直接保存原文件: {}", e.getMessage());
            try (InputStream in = file.getInputStream();
                 OutputStream out = Files.newOutputStream(storagePath,
                         StandardOpenOption.CREATE,
                         StandardOpenOption.TRUNCATE_EXISTING,
                         StandardOpenOption.WRITE)) {
                byte[] buffer = new byte[65536];
                int bytesRead;
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                }
            }
        }
    }

    private void saveImageWithCompression(BufferedImage image, File outputFile, String fileExtension) throws IOException {
        String format = getImageFormat(fileExtension);
        
        if ("jpg".equalsIgnoreCase(format) || "jpeg".equalsIgnoreCase(format)) {
            Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
            if (writers.hasNext()) {
                ImageWriter writer = writers.next();
                try (ImageOutputStream ios = ImageIO.createImageOutputStream(outputFile)) {
                    writer.setOutput(ios);
                    ImageWriteParam param = writer.getDefaultWriteParam();
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(COMPRESSION_QUALITY);
                    writer.write(null, new IIOImage(image, null, null), param);
                } finally {
                    writer.dispose();
                }
                return;
            }
        }

        if ("png".equalsIgnoreCase(format)) {
            Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("png");
            if (writers.hasNext()) {
                ImageWriter writer = writers.next();
                try (ImageOutputStream ios = ImageIO.createImageOutputStream(outputFile)) {
                    writer.setOutput(ios);
                    ImageWriteParam param = writer.getDefaultWriteParam();
                    if (param.canWriteCompressed()) {
                        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                        param.setCompressionType(param.getCompressionTypes()[0]);
                    }
                    writer.write(null, new IIOImage(image, null, null), param);
                } finally {
                    writer.dispose();
                }
                return;
            }
        }

        ImageIO.write(image, format, outputFile);
    }

    private String getImageFormat(String fileExtension) {
        if (fileExtension == null || fileExtension.isEmpty()) {
            return "jpg";
        }
        String ext = fileExtension.toLowerCase().replace(".", "");
        switch (ext) {
            case "png":
                return "png";
            case "gif":
                return "gif";
            case "webp":
                return "webp";
            default:
                return "jpg";
        }
    }
}
