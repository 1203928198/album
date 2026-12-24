package com.example.ht.controller;

import com.example.ht.common.ErrorCode;
import com.example.ht.common.Result;
import com.example.ht.dto.FileUploadDTO;
import com.example.ht.dto.FileUploadResultDTO;
import com.example.ht.dto.LocalFileUploadResultDTO;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.user.entity.User;
import com.example.ht.exception.BusinessException;
import com.example.ht.service.FileRateLimitService;
import com.example.ht.service.FileUploadService;
import com.example.ht.service.LocalFileUploadService;
import com.example.ht.user.service.UserService;
import com.example.ht.util.JwtUtil;
import com.example.ht.wechat.security.WeChatContentSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 文件上传控制器
 */
@Slf4j
@RestController
@RequestMapping("/file")
public class FileUploadController {

    @Autowired
    private FileUploadService fileUploadService;
    
    @Autowired
    private LocalFileUploadService localFileUploadService;
    
    @Autowired
    private FileRateLimitService fileRateLimitService;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private SysDocService sysDocService;

    @Autowired
    private WeChatContentSecurityService weChatContentSecurityService;

    /**
     * 上传单个文件
     */
    @PostMapping("/upload")
    public Result<FileUploadResultDTO> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "path", required = false) String path,
            @RequestParam(value = "sourceType", required = false) Integer sourceType,
            HttpServletRequest request) {
        
        try {
            if (file == null || file.isEmpty()) {
                throw new BusinessException(ErrorCode.FILE_NOT_PROVIDED);
            }
            
            // 获取用户ID
            Long userId = getUserIdFromRequest(request);
            if (userId == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            
            // 获取用户信息
            User user = userService.getById(userId);
            if (user == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }
            
            // 限流和权限检查
            performSecurityChecks(userId, user, file, path, sourceType);

            FileUploadResultDTO result = fileUploadService.uploadFile(file, path);

            if (result.getSuccess() == null || !result.getSuccess()) {
                ErrorCode errorCode = convertToErrorCode(result.getErrorMessage());
                throw new BusinessException(errorCode);
            }

            String sha256 = computeSha256(file);
            Long docId = sysDocService.createCosImageDoc(userId, resolveSourceType(sourceType, path), result.getFilePath(), result.getFileName(), result.getFileType(), result.getFileSize(), sha256);
            result.setDocId(docId);
            submitWeChatContentSecurityIfNeeded(docId, result.getFileType(), result.getFileUrl(), result.getFilePath(), user.getOpenid());

            // 记录上传操作
            fileRateLimitService.recordUpload(userId, file, path);
            
            return Result.success(result);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED);
        }
    }

    /**
     * 上传单个文件（使用DTO）
     */
    @PostMapping("/upload/dto")
    public Result<FileUploadResultDTO> uploadFileWithDTO(@ModelAttribute FileUploadDTO uploadDTO,
                                                        HttpServletRequest request) {
        try {
            if (uploadDTO.getFile() == null || uploadDTO.getFile().isEmpty()) {
                throw new BusinessException(ErrorCode.FILE_NOT_PROVIDED);
            }
            
            // 获取用户ID
            Long userId = getUserIdFromRequest(request);
            if (userId == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            
            // 获取用户信息
            User user = userService.getById(userId);
            if (user == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }
            
            // 限流和权限检查
            performSecurityChecks(userId, user, uploadDTO.getFile(), uploadDTO.getPath(), null);

            FileUploadResultDTO result = fileUploadService.uploadFile(uploadDTO);

            if (result.getSuccess() == null || !result.getSuccess()) {
                ErrorCode errorCode = convertToErrorCode(result.getErrorMessage());
                throw new BusinessException(errorCode);
            }

            String sha256 = computeSha256(uploadDTO.getFile());
            Long docId = sysDocService.createCosImageDoc(userId, resolveSourceType(uploadDTO.getSourceType(), uploadDTO.getPath()), result.getFilePath(), result.getFileName(), result.getFileType(), result.getFileSize(), sha256);
            result.setDocId(docId);
            submitWeChatContentSecurityIfNeeded(docId, result.getFileType(), result.getFileUrl(), result.getFilePath(), user.getOpenid());

            // 记录上传操作
            fileRateLimitService.recordUpload(userId, uploadDTO.getFile(), uploadDTO.getPath());
            
            return Result.success(result);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED);
        }
    }

    /**
     * 批量上传文件
     */
    @PostMapping("/upload/batch")
    public Result<List<FileUploadResultDTO>> uploadFiles(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "path", required = false) String path,
            @RequestParam(value = "sourceType", required = false) Integer sourceType,
            HttpServletRequest request) {
        
        try {
            if (files == null || files.isEmpty()) {
                throw new BusinessException(ErrorCode.FILE_NOT_PROVIDED);
            }
            
            // 获取用户ID
            Long userId = getUserIdFromRequest(request);
            if (userId == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            
            // 获取用户信息
            User user = userService.getById(userId);
            if (user == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }
            
            // 对每个文件进行限流和权限检查
            for (MultipartFile file : files) {
                performSecurityChecks(userId, user, file, path, sourceType);
            }
            
            List<FileUploadResultDTO> results = fileUploadService.uploadFiles(files, path);

            for (int i = 0; i < results.size(); i++) {
                FileUploadResultDTO r = results.get(i);
                if (r != null && Boolean.TRUE.equals(r.getSuccess())) {
                    MultipartFile f = files.size() > i ? files.get(i) : null;
                    String sha256 = computeSha256(f);
                    Long docId = sysDocService.createCosImageDoc(userId, resolveSourceType(sourceType, path), r.getFilePath(), r.getFileName(), r.getFileType(), r.getFileSize(), sha256);
                    r.setDocId(docId);
                    submitWeChatContentSecurityIfNeeded(docId, r.getFileType(), r.getFileUrl(), r.getFilePath(), user.getOpenid());
                }
            }
            
            // 记录上传操作
            for (MultipartFile file : files) {
                fileRateLimitService.recordUpload(userId, file, path);
            }
            
            return Result.success(results);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED);
        }
    }

    /**
     * 删除文件
     */
    @DeleteMapping("/delete")
    public Result<Boolean> deleteFile(@RequestParam("filePath") String filePath) {
        try {
            boolean result = fileUploadService.deleteFile(filePath);
            if (!result) {
                throw new BusinessException(ErrorCode.FILE_DELETE_FAILED);
            }
            return Result.success(true);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_DELETE_FAILED);
        }
    }

    /**
     * 获取文件访问URL
     */
    @GetMapping("/url")
    public Result<String> getFileUrl(@RequestParam("filePath") String filePath) {
        try {
            String fileUrl = fileUploadService.getFileUrl(filePath);
            return Result.success(fileUrl);
            
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
    }

    /**
     * 聊天媒体上传接口（使用本地文件存储）
     */
    @PostMapping("/chat-media")
    public Result<Map<String, Object>> uploadChatMedia(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "type", required = false) String type,
            HttpServletRequest request) {
        
        try {
            log.info("聊天媒体上传请求 - 文件名: {}, 文件大小: {}, 类型: {}", 
                    file != null ? file.getOriginalFilename() : "null", 
                    file != null ? file.getSize() : 0, 
                    type);
            
            if (file == null || file.isEmpty()) {
                log.error("文件为空");
                throw new BusinessException(ErrorCode.FILE_NOT_PROVIDED);
            }
            
            // 获取用户ID
            Long userId = getUserIdFromRequest(request);
            if (userId == null) {
                log.error("用户未授权");
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            
            log.info("用户ID: {}", userId);
            
            // 获取用户信息
            User user = userService.getById(userId);
            if (user == null) {
                log.error("用户不存在: {}", userId);
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }
            
            // 设置聊天媒体专用路径
            String chatPath = "chat/media/" + userId + "/" + (type != null ? type : "general");
            log.info("上传路径: {}", chatPath);
            
            // 限流和权限检查
            performSecurityChecks(userId, user, file, chatPath, null);
            
            // 使用本地文件上传服务
            LocalFileUploadResultDTO localResult = localFileUploadService.uploadFile(file, chatPath);
            
            log.info("上传结果 - 成功: {}, 文件URL: {}, 文件路径: {}, 错误信息: {}", 
                    localResult.getSuccess(), 
                    localResult.getFileUrl(), 
                    localResult.getFilePath(), 
                    localResult.getErrorMessage());

            if (localResult.getSuccess() == null || !localResult.getSuccess()) {
                log.error("文件上传失败: {}", localResult.getErrorMessage());
                throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED.code(), 
                        "文件上传失败: " + localResult.getErrorMessage());
            }

            // 记录上传操作
            fileRateLimitService.recordUpload(userId, file, chatPath);
            
            // 提取相对路径（去掉完整URL，只保留文件路径部分）
            String filePath = localResult.getFilePath();
            String relativePath = filePath;
            
            // 标准化路径：移除 uploads 前缀，统一格式
            if (relativePath != null) {
                // 移除可能的 uploads 目录前缀
                relativePath = relativePath.replace("\\", "/");
                if (relativePath.startsWith("./uploads/")) {
                    relativePath = relativePath.substring("./uploads/".length());
                } else if (relativePath.startsWith("uploads/")) {
                    relativePath = relativePath.substring("uploads/".length());
                } else if (relativePath.contains("/uploads/")) {
                    int uploadsIndex = relativePath.lastIndexOf("/uploads/");
                    relativePath = relativePath.substring(uploadsIndex + "/uploads/".length());
                }
                
                log.info("文件路径转换: {} -> {}", filePath, relativePath);
            }
            
            // 构建返回结果（返回相对路径，前端使用 uploadUrl 拼接）
            Map<String, Object> result = new HashMap<>();
            result.put("success", true);
            result.put("fileUrl", relativePath); // 返回相对路径
            result.put("url", relativePath); // 兼容字段
            result.put("filePath", relativePath);
            result.put("fileName", localResult.getOriginalFileName());
            result.put("fileSize", localResult.getFileSize());
            result.put("fileType", localResult.getMimeType());
            
            log.info("返回结果: {}", result);
            return Result.success(result);
            
        } catch (BusinessException e) {
            log.error("业务异常: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            log.error("系统异常: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED.code(), 
                    "文件上传失败: " + e.getMessage());
        }
    }


    /**
     * 获取文件信息
     */
    @GetMapping("/info")
    public Result<FileUploadResultDTO> getFileInfo(@RequestParam("filePath") String filePath) {
        try {
            FileUploadResultDTO fileInfo = fileUploadService.getFileInfo(filePath);

            if (fileInfo.getSuccess() == null || !fileInfo.getSuccess()) {
                throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
            }

            return Result.success(fileInfo);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
    }

    /**
     * 获取用户当前配额信息
     */
    @GetMapping("/quota")
    public Result<Object> getQuotaInfo(HttpServletRequest request) {
        try {
            Long userId = getUserIdFromRequest(request);
            if (userId == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            
            long usedQuota = fileRateLimitService.getUserUsedQuota(userId);
            long quotaLimit = fileRateLimitService.getUserQuotaLimit(userId);
            
            Map<String, Object> quotaInfo = new HashMap<>();
            quotaInfo.put("usedQuota", usedQuota);
            quotaInfo.put("quotaLimit", quotaLimit);
            quotaInfo.put("remainingQuota", quotaLimit - usedQuota);
            quotaInfo.put("usagePercentage", quotaLimit > 0 ? (double) usedQuota / quotaLimit * 100 : 0);
            
            return Result.success(quotaInfo);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.ERROR);
        }
    }

    /**
     * 健康检查接口
     */
    @GetMapping("/health")
    public Result<String> healthCheck() {
        try {
            return Result.success("File upload service is healthy");
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.ERROR, "Health check failed");
        }
    }
    
    /**
     * 测试uploads文件夹访问
     */
    @GetMapping("/test-uploads")
    public Result<String> testUploads() {
        return Result.success("Uploads folder access test - if you can see this, the configuration is working!");
    }
    
    /**
     * 从请求中获取用户ID
     */
    private Long getUserIdFromRequest(HttpServletRequest request) {
        try {
            String authHeader = request.getHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return null;
            }
            
            String token = authHeader.substring(7);
            String userIdStr = jwtUtil.getUserIdFromToken(token);
            return Long.parseLong(userIdStr);
            
        } catch (Exception e) {
            log.warn("获取用户ID失败", e);
            return null;
        }
    }
    
    /**
     * 执行安全检查（限流和权限）
     */
    private void performSecurityChecks(Long userId, User user, MultipartFile file, String path, Integer sourceType) {
        // 1. 检查上传权限
        if (!fileRateLimitService.checkUploadPermission(userId, path)) {
            throw new BusinessException(ErrorCode.FILE_PATH_ACCESS_DENIED);
        }

        // 2. 检查角色权限
        if (!fileRateLimitService.checkRolePermission(user, path)) {
            throw new BusinessException(ErrorCode.FILE_ROLE_PERMISSION_DENIED);
        }

        // 3. 检查文件大小权限
        if (!fileRateLimitService.checkFileSizePermission(user, file.getSize())) {
            throw new BusinessException(ErrorCode.FILE_SIZE_EXCEEDED);
        }

        // 4. 检查限流
        if (!fileRateLimitService.checkRateLimit(userId, file.getSize())) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_RATE_LIMITED);
        }

        // 5. 检查配额（仅商品图片 sourceType=3 校验）
        if (sourceType != null && sourceType == 3) {
            if (!fileRateLimitService.checkQuotaLimit(userId, file.getSize())) {
                throw new BusinessException(ErrorCode.FILE_USER_QUOTA_EXCEEDED);
            }
        }
    }
    
    /**
     * 将错误消息转换为ErrorCode
     */
    private ErrorCode convertToErrorCode(String errorMessage) {
        if (errorMessage == null) {
            return ErrorCode.FILE_UPLOAD_FAILED;
        }
        
        if (errorMessage.contains("文件为空")) {
            return ErrorCode.FILE_EMPTY;
        } else if (errorMessage.contains("大小超出限制")) {
            return ErrorCode.FILE_SIZE_EXCEEDED;
        } else if (errorMessage.contains("扩展名不允许") || errorMessage.contains("文件类型不允许")) {
            return ErrorCode.FILE_TYPE_NOT_ALLOWED;
        } else if (errorMessage.contains("文件名包含非法字符")) {
            return ErrorCode.FILE_NAME_INVALID;
        } else if (errorMessage.contains("MIME类型不允许")) {
            return ErrorCode.FILE_MIME_TYPE_INVALID;
        } else if (errorMessage.contains("内容与扩展名不匹配")) {
            return ErrorCode.FILE_CONTENT_TYPE_MISMATCH;
        } else if (errorMessage.contains("恶意内容")) {
            return ErrorCode.FILE_MALICIOUS_CONTENT;
        } else if (errorMessage.contains("安全校验失败")) {
            return ErrorCode.FILE_SECURITY_CHECK_FAILED;
        } else {
            return ErrorCode.FILE_UPLOAD_FAILED;
        }
    }

    private Integer resolveSourceType(Integer sourceType, String path) {
        if (sourceType != null) {
            return sourceType;
        }
        return inferSourceTypeFromPath(path);
    }

    private Integer inferSourceTypeFromPath(String path) {
        if (path == null) {
            return null;
        }
        String p = path.trim().toLowerCase();
        if (p.isEmpty()) {
            return null;
        }
        if (p.contains("avatar") || p.contains("qrcode") || p.contains("qr") || p.contains("background")) return 1;
        if (p.contains("shop")) return 2;
        if (p.contains("product") || p.contains("goods") || p.contains("item")) return 3;
        return null;
    }

    private String computeSha256(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(file.getBytes());
            StringBuilder sb = new StringBuilder(64);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("计算文件SHA256失败: {}", e.getMessage());
            return null;
        }
    }

    private void submitWeChatContentSecurityIfNeeded(Long docId, String mimeType, String fileUrl, String filePath, String openid) {
        if (docId == null) {
            return;
        }
        if (mimeType == null || !mimeType.toLowerCase().startsWith("image/")) {
            return;
        }
        String mediaUrl = fileUrl;
        if (mediaUrl == null || mediaUrl.trim().isEmpty()) {
            try {
                mediaUrl = fileUploadService.getFileUrl(filePath);
            } catch (Exception ignored) {
            }
        }
        weChatContentSecurityService.submitImageCheckAsync(docId, mediaUrl, openid, 1);
    }
}
