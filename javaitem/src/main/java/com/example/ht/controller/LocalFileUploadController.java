package com.example.ht.controller;

import com.example.ht.common.ErrorCode;
import com.example.ht.common.Result;
import com.example.ht.dto.LocalFileTextUploadDTO;
import com.example.ht.dto.LocalFileUploadDTO;
import com.example.ht.dto.LocalFileUploadResultDTO;
import com.example.ht.dto.UploadFromUrlDTO;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.user.entity.User;
import com.example.ht.exception.BusinessException;
import com.example.ht.service.FileRateLimitService;
import com.example.ht.service.LocalFileUploadService;
import com.example.ht.user.service.UserService;
import com.example.ht.util.JwtUtil;
import com.example.ht.wechat.security.WeChatContentSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 本地文件上传控制器
 */
@Slf4j
@RestController
@RequestMapping("/local-file")
public class LocalFileUploadController {

    @Resource
    private LocalFileUploadService localFileUploadService;
    
    @Autowired
    private FileRateLimitService fileRateLimitService;
    
    @Autowired
    private UserService userService;

    @Autowired
    private AdministratorService administratorService;
    
    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private SysDocService sysDocService;

    @Autowired
    private WeChatContentSecurityService weChatContentSecurityService;

    /** 证书文本转存目录（与现有 /local-file 上传的 path 规则一致） */
    private static final String TEXT_UPLOAD_PATH_CERT = "cert/shop-domain";
    private static final String TEXT_UPLOAD_PATH_PRIVATE_KEY = "cert/shop-domain-private";

    /** PEM 文本大小上限：256KB */
    private static final long MAX_TEXT_UPLOAD_BYTES = 256L * 1024;

    /** 默认文件名时间格式：{yyyyMMddHHmmss}.pem */
    private static final DateTimeFormatter TEXT_FILE_NAME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /**
     * 上传单个文件
     */
    @PostMapping("/upload")
    public Result<LocalFileUploadResultDTO> uploadFile(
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

            LocalFileUploadResultDTO result = localFileUploadService.uploadFile(file, path);

            if (result.getSuccess() == null || !result.getSuccess()) {
                ErrorCode errorCode = convertToErrorCode(result.getErrorMessage());
                throw new BusinessException(errorCode);
            }

            String sha256 = computeSha256(file);
            Long docId = createDocIfPossible(userId, resolveSourceType(sourceType, path), result, uploadDTOFileName(file), result.getMimeType(), result.getFileSize(), sha256);
            result.setDocId(docId);
            submitWeChatContentSecurityIfNeeded(docId, result.getMimeType(), result.getFileUrl(), user.getOpenid());

            // 头像上传：同步更新用户表的头像引用
            if (docId != null && isAvatarPath(path)) {
                user.setAvatarDocId(docId);
                String name = result.getStoredFileName() != null ? result.getStoredFileName() : result.getOriginalFileName();
                if (name != null) {
                    user.setAvatarName(name);
                }
                user.setAvatarUrl(result.getFileUrl());
                userService.updateById(user);
            }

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
    public Result<LocalFileUploadResultDTO> uploadFileWithDTO(@ModelAttribute LocalFileUploadDTO uploadDTO,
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
            performSecurityChecks(userId, user, uploadDTO.getFile(), uploadDTO.getPath(), uploadDTO.getSourceType());

            LocalFileUploadResultDTO result = localFileUploadService.uploadFile(uploadDTO);

            if (result.getSuccess() == null || !result.getSuccess()) {
                ErrorCode errorCode = convertToErrorCode(result.getErrorMessage());
                throw new BusinessException(errorCode);
            }

            String sha256 = computeSha256(uploadDTO.getFile());
            Long docId = createDocIfPossible(userId, resolveSourceType(uploadDTO.getSourceType(), uploadDTO.getPath()), result, uploadDTOFileName(uploadDTO.getFile()), result.getMimeType(), result.getFileSize(), sha256);
            result.setDocId(docId);
            //submitWeChatContentSecurityIfNeeded(docId, result.getMimeType(), result.getFileUrl(), user.getOpenid());
            // 立即检测图片是否违规
            if (isAvatarPath(uploadDTO.getPath()) || result.getMimeType().startsWith("image/")) {
                boolean isSafe = weChatContentSecurityService.syncCheckImage(result.getFileUrl());
                if (!isSafe) {
                    // 违规！立即删除文件
                    localFileUploadService.deleteFile(result.getFilePath());
                    throw new BusinessException(ErrorCode.IMAGE_VIOLATION); // 你自己定义违规错误码
                }
            }

            // 头像上传：同步更新用户表的头像引用，以便个人资料/主页能立即展示新头像
            if (docId != null && isAvatarPath(uploadDTO.getPath())) {
                user.setAvatarDocId(docId);
                String name = result.getStoredFileName() != null ? result.getStoredFileName() : result.getOriginalFileName();
                if (name != null) {
                    user.setAvatarName(name);
                }
                user.setAvatarUrl(result.getFileUrl());
                userService.updateById(user);
            }

            // 记录上传操作
            fileRateLimitService.recordUpload(userId, uploadDTO.getFile(), uploadDTO.getPath());

            return Result.success(result);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED);
        }
    }

    /** 判断上传路径是否为头像（用于同步更新 sys_user 头像字段） */
    private boolean isAvatarPath(String path) {
        if (path == null) {
            return false;
        }
        return path.trim().toLowerCase().contains("avatar");
    }

    @PostMapping("/upload/dtot")
    public Result<LocalFileUploadResultDTO> uploadFileWithDTOt(@ModelAttribute LocalFileUploadDTO uploadDTO,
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
            Administrator administrator = administratorService.getById(userId);
            if (administrator == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }


            LocalFileUploadResultDTO result = localFileUploadService.uploadFile(uploadDTO);

            if (result.getSuccess() == null || !result.getSuccess()) {
                ErrorCode errorCode = convertToErrorCode(result.getErrorMessage());
                throw new BusinessException(errorCode);
            }

            String sha256 = computeSha256(uploadDTO.getFile());
            Long docId = createDocIfPossible(userId, resolveSourceType(uploadDTO.getSourceType(), uploadDTO.getPath()), result, uploadDTOFileName(uploadDTO.getFile()), result.getMimeType(), result.getFileSize(), sha256);
            result.setDocId(docId);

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
    public Result<List<LocalFileUploadResultDTO>> uploadFiles(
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
            
            List<LocalFileUploadResultDTO> results = localFileUploadService.uploadFiles(files, path);

            for (int i = 0; i < results.size(); i++) {
                LocalFileUploadResultDTO r = results.get(i);
                MultipartFile f = files.size() > i ? files.get(i) : null;
                if (r != null && Boolean.TRUE.equals(r.getSuccess())) {
                    String sha256 = computeSha256(f);
                    Long docId = createDocIfPossible(userId, resolveSourceType(sourceType, path), r, uploadDTOFileName(f), r.getMimeType(), r.getFileSize(), sha256);
                    r.setDocId(docId);
                    submitWeChatContentSecurityIfNeeded(docId, r.getMimeType(), r.getFileUrl(), user.getOpenid());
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

    private Long createDocIfPossible(Long userId, Integer sourceType, LocalFileUploadResultDTO uploadResult, String originalName, String mimeType, Long sizeBytes, String sha256) {
        if (uploadResult == null || !Boolean.TRUE.equals(uploadResult.getSuccess())) {
            return null;
        }
        String localKey = extractLocalKey(uploadResult);
        if (localKey == null) {
            return null;
        }
        return sysDocService.createLocalImageDoc(userId, sourceType, localKey, originalName, mimeType, sizeBytes, sha256);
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

    private String extractLocalKey(LocalFileUploadResultDTO uploadResult) {
        String filePath = uploadResult.getFilePath();
        if (filePath != null) {
            String normalized = filePath.replace("\\", "/");
            while (normalized.startsWith("/")) {
                normalized = normalized.substring(1);
            }
            if (normalized.startsWith("uploads/")) {
                return normalized.substring("uploads/".length());
            }
        }
        String fileUrl = uploadResult.getFileUrl();
        if (fileUrl != null) {
            int idx = fileUrl.indexOf("/files/");
            if (idx >= 0) {
                return fileUrl.substring(idx + "/files/".length());
            }
        }
        return null;
    }

    private String uploadDTOFileName(MultipartFile file) {
        if (file == null) {
            return null;
        }
        return file.getOriginalFilename();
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

    private void submitWeChatContentSecurityIfNeeded(Long docId, String mimeType, String fileUrl, String openid) {
        if (docId == null) {
            return;
        }
        if (mimeType == null || !mimeType.toLowerCase().startsWith("image/")) {
            return;
        }
        weChatContentSecurityService.submitImageCheckAsync(docId, fileUrl, openid, 1);
    }

    /**
     * 删除文件
     */
    @DeleteMapping("/delete")
    public Result<Boolean> deleteFile(@RequestParam("filePath") String filePath) {
        try {
            boolean result = localFileUploadService.deleteFile(filePath);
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
            String fileUrl = localFileUploadService.getFileUrl(filePath);
            return Result.success(fileUrl);
            
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
    }

    /**
     * 检查文件是否存在
     */
    @GetMapping("/exists")
    public Result<Boolean> fileExists(@RequestParam("filePath") String filePath) {
        try {
            boolean exists = localFileUploadService.fileExists(filePath);
            return Result.success(exists);
            
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
    }

    /**
     * 获取文件信息
     */
    @GetMapping("/info")
    public Result<LocalFileUploadResultDTO> getFileInfo(@RequestParam("filePath") String filePath) {
        try {
            LocalFileUploadResultDTO fileInfo = localFileUploadService.getFileInfo(filePath);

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
     * 创建目录
     */
    @PostMapping("/directory")
    public Result<Boolean> createDirectory(@RequestParam("directoryPath") String directoryPath) {
        try {
            boolean result = localFileUploadService.createDirectory(directoryPath);
            if (!result) {
                throw new BusinessException(ErrorCode.FILE_OPERATION_NOT_ALLOWED);
            }
            return Result.success(true);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_OPERATION_NOT_ALLOWED);
        }
    }

    /**
     * 获取目录下的文件列表
     */
    @GetMapping("/list")
    public Result<List<String>> getFileList(@RequestParam("directoryPath") String directoryPath) {
        try {
            List<String> fileList = localFileUploadService.getFileList(directoryPath);
            return Result.success(fileList);
            
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
    }

    /**
     * 复制文件
     */
    @PostMapping("/copy")
    public Result<Boolean> copyFile(
            @RequestParam("sourcePath") String sourcePath,
            @RequestParam("targetPath") String targetPath) {
        try {
            boolean result = localFileUploadService.copyFile(sourcePath, targetPath);
            if (!result) {
                throw new BusinessException(ErrorCode.FILE_COPY_FAILED);
            }
            return Result.success(true);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_COPY_FAILED);
        }
    }

    /**
     * 移动文件
     */
    @PostMapping("/move")
    public Result<Boolean> moveFile(
            @RequestParam("sourcePath") String sourcePath,
            @RequestParam("targetPath") String targetPath) {
        try {
            boolean result = localFileUploadService.moveFile(sourcePath, targetPath);
            if (!result) {
                throw new BusinessException(ErrorCode.FILE_MOVE_FAILED);
            }
            return Result.success(true);
            
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.FILE_MOVE_FAILED);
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

    @PostMapping("/upload/from-url")
    public Result<LocalFileUploadResultDTO> uploadFromUrl(
            @RequestBody UploadFromUrlDTO uploadDTO,
            HttpServletRequest request) {
        try {
            if (uploadDTO == null || uploadDTO.getUrl() == null || uploadDTO.getUrl().trim().isEmpty()) {
                throw new BusinessException(ErrorCode.FILE_NOT_PROVIDED);
            }

            String url = uploadDTO.getUrl();
            String path = uploadDTO.getPath();
            Integer sourceType = uploadDTO.getSourceType();

            Long userId = getUserIdFromRequest(request);
            if (userId == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }

            User user = userService.getById(userId);
            if (user == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }

            if (!url.toLowerCase().startsWith("http://") && !url.toLowerCase().startsWith("https://")) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "无效的图片URL");
            }

            LocalFileUploadResultDTO result = localFileUploadService.uploadFromUrl(url, path, uploadDTO.isCreateVideoCover());

            if (result.getSuccess() == null || !result.getSuccess()) {
                ErrorCode errorCode = convertToErrorCode(result.getErrorMessage());
                throw new BusinessException(errorCode);
            }

            String sha256 = result.getSha256();
            Long docId = createDocIfPossible(userId, resolveSourceType(sourceType, path), result,
                url.substring(url.lastIndexOf('/') + 1), result.getMimeType(), result.getFileSize(), sha256);
            result.setDocId(docId);
            submitWeChatContentSecurityIfNeeded(docId, result.getMimeType(), result.getFileUrl(), user.getOpenid());

            fileRateLimitService.recordUpload(userId, result.getFileSize(), path);

            return Result.success(result);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("从URL上传文件失败: {}", uploadDTO != null ? uploadDTO.getUrl() : "null", e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED);
        }
    }

    /**
     * 上传 PEM 文本（证书/私钥粘贴输入，方案B：文本在后端转存为本地文件并登记 sys_doc）
     * <p>
     * 锁定契约：POST /local-file/upload-text，请求体 JSON：
     * <pre>{@code
     * {
     *   "content": "-----BEGIN CERTIFICATE-----...-----END CERTIFICATE-----",  // PEM 文本（必填）
     *   "scene": "certificate" | "private_key",                                // 必填，决定落盘目录
     *   "originalName": "cert.pem"                                             // 可选，显示名/文件名
     * }
     * }</pre>
     * scene=certificate → 目录 cert/shop-domain；scene=private_key → 目录 cert/shop-domain-private；
     * originalName 缺省按 {yyyyMMddHHmmss}.pem 生成。
     * </p>
     * <p>
     * 与 /local-file/upload 保持一致：写入同一本地上传目录、登记 sys_doc（storageType=1 本地，
     * localKey 相对上传根），返回结构一致（data 含 docId/originalName(即 originalFileName 别名)/fileUrl），
     * 前端可直接把 docId 交给 /shop/update 的 customDomainCertDocId / customDomainPrivateKeyDocId，
     * 部署器（DomainDeployFileService 按 docId 读取）无需改动即可使用。
     * </p>
     */
    @PostMapping("/upload-text")
    public Result<LocalFileUploadResultDTO> uploadText(@RequestBody LocalFileTextUploadDTO uploadDTO,
                                                       HttpServletRequest request) {
        try {
            if (uploadDTO == null) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR.code(), "请求参数不能为空");
            }
            String content = uploadDTO.getContent();
            if (content == null || content.trim().isEmpty()) {
                throw new BusinessException(ErrorCode.FILE_EMPTY.code(), "PEM文本内容不能为空");
            }
            byte[] contentBytes = content.getBytes(StandardCharsets.UTF_8);
            if (contentBytes.length > MAX_TEXT_UPLOAD_BYTES) {
                throw new BusinessException(ErrorCode.FILE_SIZE_EXCEEDED.code(),
                        "PEM文本过大，最大支持256KB，当前约" + (contentBytes.length / 1024) + "KB");
            }
            // 【2026-10-31 需求「开发账号绑定https域名会卡住」】PEM 角色校验必须知道「这是往哪个框里放的东西」，
            // 所以先把落盘子目录解析出来，再拿它做角色判定（原来先校验内容、后解析路径，拿不到角色信息）。
            // 副作用：错误提示的先后顺序变成「路径非法」优先于「PEM 内容非法」，两者都是 400，对商家无感知。
            String subPath = resolveTextUploadPath(uploadDTO.getScene(), uploadDTO.getPath());
            if (subPath == null) {
                throw new BusinessException(ErrorCode.FILE_PATH_INVALID.code(),
                        "存储路径非法：scene 仅支持 certificate/private_key，或显式传入安全的 path（如 cert/shop-domain）");
            }
            String pemError = validatePemContent(content, subPath);
            if (pemError != null) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR.code(), pemError);
            }

            // 鉴权与安全检查（与 /local-file/upload 相同）
            Long userId = getUserIdFromRequest(request);
            if (userId == null) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED);
            }
            User user = userService.getById(userId);
            if (user == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }
            performTextSecurityChecks(userId, user, contentBytes.length, subPath, uploadDTO.getSourceType());

            // 固定文件名：默认 {yyyyMMddHHmmss}.pem，可传 originalName 自定义显示名
            String fileName = resolveTextFileName(uploadDTO.getOriginalName());
            LocalFileUploadResultDTO result = localFileUploadService.uploadText(content, subPath, fileName);
            if (result.getSuccess() == null || !result.getSuccess()) {
                String errMsg = result.getErrorMessage();
                throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED,
                        StringUtils.hasText(errMsg) ? errMsg : "文本内容转存失败");
            }

            // 与现有上传一致：登记 sys_doc（localKey 相对上传根目录，storageType=1）
            Long docId = createDocIfPossible(userId, resolveSourceType(uploadDTO.getSourceType(), subPath),
                    result, result.getOriginalFileName(), result.getMimeType(), result.getFileSize(), result.getSha256());
            result.setDocId(docId);
            fileRateLimitService.recordUpload(userId, result.getFileSize(), subPath);

            return Result.success(result);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("上传PEM文本失败: scene={}, path={}",
                    uploadDTO != null ? uploadDTO.getScene() : "null",
                    uploadDTO != null ? uploadDTO.getPath() : "null", e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED);
        }
    }

    /**
     * 校验 PEM 文本合法性：包含 BEGIN/END 标记、标记类型一致，<b>并且放的框要对</b>。
     *
     * <p><b>【2026-10-31 需求「开发账号绑定https域名会卡住」新增角色校验】</b></p>
     * <p>原来只校验 BEGIN/END 存在且类型一致，于是「证书贴进私钥框」「私钥贴进证书框」都能通过
     * 上传、通过保存、甚至通过审核，直到部署器用 openssl 校验时才失败。实测证据（测试库
     * {@code shop_domain_deploy_task}）：15 次 https 部署里 9 次失败，报文全部是
     * {@code openssl x509 failed: Could not read certificate from .../fullchain.pem} 或
     * {@code openssl pkey failed: Could not read key from .../private.key}；成功的 6 次
     * 对应的文档都是「证书位=证书(5645/6087字节) + 私钥位=私钥(1704字节)」，失败的 9 次
     * 则是「私钥位放的是 6087 字节的证书」或「证书位放的是 1704 字节的私钥」。
     * 商家在界面上只会看到"部署已取消"，完全不知道是贴错框了，只能反复重传 —— 表现为绑定卡住。</p>
     *
     * <p>规则（<b>只在落盘目录命中下面两个已知目录时</b>才判定角色；scene 与显式 path 最终都归一到
     * 这个目录，所以两种入参都覆盖。其它安全路径不判角色，保持本方法原来的行为，避免误伤调用方）：
     * <ul>
     *   <li>证书目录 {@code cert/shop-domain}：必须含 {@code BEGIN CERTIFICATE}（含证书链的
     *       fullchain 允许多个），且<b>不得</b>含任何 {@code BEGIN ... PRIVATE KEY}；</li>
     *   <li>私钥目录 {@code cert/shop-domain-private}：必须含 {@code BEGIN ... PRIVATE KEY}
     *       （RSA/EC/DSA/ENCRYPTED/OPENSSH/PRIVATE KEY 均视为私钥），且<b>不得</b>含证书块。</li>
     * </ul>
     * 两段内容混在一个文本框里提交时两个框都会被拒，提示里会要求分开粘贴 —— 这是有意的，
     * 否则私钥会被写进可通过 /api/files 取回的证书目录。</p>
     *
     * @param content   商家粘贴的 PEM 文本
     * @param targetDir 解析后的落盘子目录（决定这段内容应当是证书还是私钥）
     * @return 错误信息；null 表示校验通过
     */
    private String validatePemContent(String content, String targetDir) {
        String normalized = content.replace("\r\n", "\n").replace('\r', '\n');
        Matcher beginMatcher = Pattern.compile("-----BEGIN ([A-Z0-9 ]+)-----").matcher(normalized);
        Matcher endMatcher = Pattern.compile("-----END ([A-Z0-9 ]+)-----").matcher(normalized);
        if (!beginMatcher.find()) {
            return "PEM格式无效：缺少 \"-----BEGIN ... -----\" 起始标记";
        }
        if (!endMatcher.find()) {
            return "PEM格式无效：缺少 \"-----END ... -----\" 结束标记";
        }
        if (!beginMatcher.group(1).equals(endMatcher.group(1))) {
            return "PEM格式无效：BEGIN 与 END 标记类型不一致（"
                    + beginMatcher.group(1) + " / " + endMatcher.group(1) + "）";
        }

        // ==== 新增：按角色校验（一遍扫描同时收集"含证书块""含私钥块"）====
        boolean hasCertificate = false;
        boolean hasPrivateKey = false;
        Matcher blockMatcher = Pattern.compile("-----BEGIN ([A-Z0-9 ]+)-----").matcher(normalized);
        while (blockMatcher.find()) {
            String label = blockMatcher.group(1);
            if (isCertificatePemLabel(label)) {
                hasCertificate = true;
            } else if (isPrivateKeyPemLabel(label)) {
                hasPrivateKey = true;
            }
        }
        // 【2026-10-31 自查修复】只有落在两个已知证书目录时才做角色校验。
        // 原因：/local-file/upload-text 允许调用方显式传 path（如 path=cert/shop-domain），
        // 也可能有其它 PEM 目录；原来只有 certSlot 一个分支、其余一律按"私钥框"校验，
        // 传了别的安全路径上传证书文本就会被误判成"私钥内容不对"而拒绝 —— 属于接口契约被误收紧。
        // 现在：cert/shop-domain → 证书规则；cert/shop-domain-private → 私钥规则；其它路径不判角色（保持原行为）。
        boolean certSlot = TEXT_UPLOAD_PATH_CERT.equals(targetDir);
        boolean keySlot = TEXT_UPLOAD_PATH_PRIVATE_KEY.equals(targetDir);
        if (!certSlot && !keySlot) {
            return null;
        }
        if (certSlot) {
            if (hasPrivateKey) {
                return "这里只能放证书：检测到私钥块（-----BEGIN ... PRIVATE KEY-----），"
                        + "请把私钥粘贴到下面的「HTTPS 私钥」框，证书和私钥要分开填";
            }
            if (!hasCertificate) {
                return "证书内容里没有 -----BEGIN CERTIFICATE----- 块，请确认粘贴的是证书（.pem/.crt 文件内容）";
            }
            return null;
        }
        // 私钥框
        if (hasCertificate) {
            return "这里只能放私钥：检测到证书块（-----BEGIN CERTIFICATE-----），"
                    + "请把证书粘贴到上面的「HTTPS 证书」框，证书和私钥要分开填";
        }
        if (!hasPrivateKey) {
            return "私钥内容里没有 -----BEGIN ... PRIVATE KEY----- 块，请确认粘贴的是私钥（.key 文件内容）";
        }
        return null;
    }

    /** PEM 块标签是否属于「证书」：CERTIFICATE / TRUSTED CERTIFICATE / X509 CERTIFICATE */
    private static boolean isCertificatePemLabel(String label) {
        return label != null && label.endsWith("CERTIFICATE");
    }

    /** PEM 块标签是否属于「私钥」：RSA/EC/DSA/ENCRYPTED/OPENSSH PRIVATE KEY 以及裸 PRIVATE KEY */
    private static boolean isPrivateKeyPemLabel(String label) {
        return label != null && label.endsWith("PRIVATE KEY");
    }

    /**
     * 解析文本上传的存储子目录：path 显式传入时优先，否则由 scene 映射到现有证书目录；
     * 均需为安全的相对子目录，否则返回 null
     */
    private String resolveTextUploadPath(String scene, String path) {
        if (StringUtils.hasText(path)) {
            String normalized = path.trim().replace("\\", "/");
            while (normalized.startsWith("/")) {
                normalized = normalized.substring(1);
            }
            while (normalized.endsWith("/")) {
                normalized = normalized.substring(0, normalized.length() - 1);
            }
            if (!StringUtils.hasText(normalized) || normalized.contains("..")
                    || !normalized.matches("[0-9a-zA-Z_./-]+")) {
                return null;
            }
            return normalized;
        }
        if (!StringUtils.hasText(scene)) {
            return null;
        }
        String s = scene.trim().toLowerCase();
        if ("certificate".equals(s) || "cert".equals(s)) {
            return TEXT_UPLOAD_PATH_CERT;
        }
        if ("private_key".equals(s) || "private-key".equals(s) || "privatekey".equals(s) || "key".equals(s)) {
            return TEXT_UPLOAD_PATH_PRIVATE_KEY;
        }
        return null;
    }

    /**
     * 生成目标文件名：自定义 originalName 需为安全单段名（缺失 .pem 自动补齐）；
     * 未传时使用 {yyyyMMddHHmmss}.pem
     */
    private String resolveTextFileName(String originalName) {
        if (StringUtils.hasText(originalName)) {
            String name = originalName.trim().replace("\\", "/");
            int slash = name.lastIndexOf('/');
            if (slash >= 0) {
                name = name.substring(slash + 1);
            }
            if (StringUtils.hasText(name) && name.length() <= 120
                    && name.matches("[0-9a-zA-Z._-]+") && !name.replace(".", "").isEmpty()) {
                return name.toLowerCase().endsWith(".pem") ? name : name + ".pem";
            }
            throw new BusinessException(ErrorCode.FILE_NAME_INVALID.code(), "文件名包含非法字符");
        }
        return LocalDateTime.now().format(TEXT_FILE_NAME_FORMATTER) + ".pem";
    }

    /**
     * 文本上传的安全检查（限流、路径/角色/大小权限），与 /local-file/upload 一致
     */
    private void performTextSecurityChecks(Long userId, User user, long contentBytes, String path, Integer sourceType) {
        // 1. 检查上传权限
        if (!fileRateLimitService.checkUploadPermission(userId, path)) {
            throw new BusinessException(ErrorCode.FILE_PATH_ACCESS_DENIED);
        }

        // 2. 检查角色权限
        if (!fileRateLimitService.checkRolePermission(user, path)) {
            throw new BusinessException(ErrorCode.FILE_ROLE_PERMISSION_DENIED);
        }

        // 3. 检查大小权限
        if (!fileRateLimitService.checkFileSizePermission(user, contentBytes)) {
            throw new BusinessException(ErrorCode.FILE_SIZE_EXCEEDED);
        }

        // 4. 检查限流
        if (!fileRateLimitService.checkRateLimit(userId, contentBytes)) {
            throw new BusinessException(ErrorCode.FILE_UPLOAD_RATE_LIMITED);
        }

        // 5. 检查配额（仅 sourceType=3 校验，与文件上传一致）
        if (sourceType != null && sourceType == 3) {
            if (!fileRateLimitService.checkQuotaLimit(userId, contentBytes)) {
                throw new BusinessException(ErrorCode.FILE_USER_QUOTA_EXCEEDED);
            }
        }
    }

    /**
     * 健康检查接口
     */
    @GetMapping("/health")
    public Result<String> health() {
        return Result.success("Local file upload service is running");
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
        } else if (errorMessage.contains("大小超出限制") || errorMessage.contains("文件类型或大小不符合要求")) {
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
}
