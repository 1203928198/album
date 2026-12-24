package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.dto.LocalFileUploadDTO;
import com.example.ht.dto.LocalFileUploadResultDTO;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.LocalFileUploadService;
import com.example.ht.user.dto.FollowQrCodeDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserFollowService;
import com.example.ht.user.service.UserService;
import com.example.ht.user.service.WeChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 用户关注二维码控制器（增强版）
 */
@Slf4j
@RestController
@RequestMapping("/user/qrcode")
@RequiredArgsConstructor
@Tag(name = "关注二维码管理")
public class UserFollowQrCodeController {

    private final UserService userService;
    private final UserFollowService userFollowService;
    private final WeChatService weChatService;
    private final LocalFileUploadService localFileUploadService;
    private final SysDocService sysDocService;

    /**
     * 生成我的关注二维码（自动上传到文件服务）
     */
    @PostMapping("/follow/generate")
    @Operation(summary = "生成我的关注二维码")
    public Result<FollowQrCodeDTO> generateFollowQrCode() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "请先登录");
        }

        User user = userService.getById(userId);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }

        try {
            // 1. 生成唯一的场景值
            String scene = generateFollowScene(userId);
            String pagePath = "subpages/user/user"; // 关注页面路径

            log.info("开始生成关注二维码，userId: {}, scene: {}", userId, scene);

            // 2. 调用微信API生成小程序码
            byte[] qrCodeBytes = weChatService.generateWxaCodeUnlimited(
                    scene, pagePath, 430, false, null
            );

            if (qrCodeBytes == null || qrCodeBytes.length == 0) {
                log.error("生成小程序码失败，返回空数据");
                return Result.error(500, "生成二维码失败");
            }

            log.info("微信小程序码生成成功，大小: {} bytes", qrCodeBytes.length);

            // 3. 上传到本地文件服务
            LocalFileUploadResultDTO uploadResult = uploadQrCodeToFileService(userId, qrCodeBytes);
            if (uploadResult == null || !Boolean.TRUE.equals(uploadResult.getSuccess())) {
                return Result.error(500, "上传二维码失败");
            }

            log.info("二维码上传成功，URL: {}, docId: {}", uploadResult.getFilePath(), uploadResult.getDocId());

            // 4. 更新用户二维码docId/url
            if (uploadResult.getDocId() != null) {
                user.setQrCodeDocId(uploadResult.getDocId());
            }
            user.setQrCodeUrl(uploadResult.getFilePath());
            boolean updateSuccess = userService.updateById(user);

            if (!updateSuccess) {
                log.error("更新用户二维码URL失败，userId: {}", userId);
                return Result.error(500, "保存二维码信息失败");
            }

            // 5. 返回二维码信息
            FollowQrCodeDTO dto = buildFollowQrCodeDTO(user, scene);
            log.info("生成关注二维码完成，userId: {}", userId);

            return Result.success(dto);

        } catch (Exception e) {
            log.error("生成关注二维码异常，userId: {}", userId, e);
            return Result.error(500, "生成二维码失败: " + e.getMessage());
        }
    }

    /**
     * 上传二维码到文件服务
     */
    private LocalFileUploadResultDTO uploadQrCodeToFileService(Long userId, byte[] qrCodeBytes) {
        try {
            // 1. 创建MultipartFile对象
            MultipartFile multipartFile = new ByteArrayMultipartFile(
                    qrCodeBytes,
                    "qrcode.png",
                    "qrcode_" + userId + "_" + System.currentTimeMillis() + ".png",
                    "image/png"
            );

            // 2. 构建文件路径（按用户ID和日期组织）
            String datePath = LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            String filePath = "qrcode/user/" + userId + "/" + datePath;

            // 3. 创建DTO对象
            LocalFileUploadDTO uploadDTO = new LocalFileUploadDTO();
            uploadDTO.setFile(multipartFile);
            uploadDTO.setPath(filePath);
            uploadDTO.setDateBasedStorage(false);  // 不使用日期路径（我们已经自己处理了）
            uploadDTO.setKeepOriginalName(false);  // 不保留原始文件名
            uploadDTO.setFileType("qrcode");
            uploadDTO.setBusinessType("user_follow");
            uploadDTO.setUserId(userId);

            // 4. 调用文件上传服务
            LocalFileUploadResultDTO uploadResult = localFileUploadService.uploadFile(uploadDTO);

            if (uploadResult != null && Boolean.TRUE.equals(uploadResult.getSuccess())) {
                log.info("二维码上传到文件服务成功，文件路径: {}, docId: {}", uploadResult.getFilePath(), uploadResult.getDocId());
            } else {
                log.error("二维码上传到文件服务失败，错误信息: {}",
                        uploadResult != null ? uploadResult.getErrorMessage() : "上传结果为空");
            }
            return uploadResult;

        } catch (Exception e) {
            log.error("上传二维码到文件服务异常", e);
            return null;
        }
    }

    /**
     * 获取我的关注二维码
     */
    @GetMapping("/follow")
    @Operation(summary = "获取我的关注二维码")
    public Result<FollowQrCodeDTO> getMyFollowQrCode() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "请先登录");
        }

        User user = userService.getById(userId);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }

        // 如果没有二维码，自动生成一个
        if ((user.getQrCodeDocId() == null) && (user.getQrCodeUrl() == null || user.getQrCodeUrl().isEmpty())) {
            log.info("用户没有二维码，自动生成，userId: {}", userId);
            return generateFollowQrCode();
        }

        // 检查二维码是否有效（可以根据需要添加校验逻辑）
        // 生成新的场景值（每次获取都生成新的，增强安全性）
        String scene = generateFollowScene(userId);
        FollowQrCodeDTO dto = buildFollowQrCodeDTO(user, scene);

        // 添加二维码有效期信息
        dto.setValidDays(30);
        dto.setGenerateTime(LocalDateTime.now());

        return Result.success(dto);
    }

    /**
     * 重新生成关注二维码
     */
    @PostMapping("/follow/regenerate")
    @Operation(summary = "重新生成关注二维码")
    public Result<FollowQrCodeDTO> regenerateFollowQrCode() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "请先登录");
        }

        // 直接调用生成方法（会自动覆盖旧的）
        return generateFollowQrCode();
    }

    /**
     * 扫码关注用户接口
     * 小程序页面调用此接口执行关注操作
     */
    @PostMapping("/follow/scan")
    @Operation(summary = "扫码关注用户")
    public Result<Map<String, Object>> scanFollow(@RequestParam String scene) {
        Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
        if (currentUserId == null) {
            return Result.error(401, "请先登录");
        }

        try {
            // 解析场景值获取被关注用户ID
            Long targetUserId = parseFollowSceneFun(scene);
            if (targetUserId == null) {
                return Result.error(400, "二维码无效或已过期");
            }

            // 检查不能关注自己
            if (currentUserId.equals(targetUserId)) {
                return Result.error(400, "不能关注自己");
            }

            // 检查目标用户是否存在
            User targetUser = userService.getById(targetUserId);
            if (targetUser == null || targetUser.getStatus() != 1) {
                return Result.error(404, "用户不存在或已被禁用");
            }

            // 检查是否已关注
            boolean isFollowing = userFollowService.isFollowing(currentUserId, targetUserId);

            Map<String, Object> result = new HashMap<>();

            if (isFollowing) {
                // 已关注，返回用户信息
                result.put("followed", true);
                result.put("message", "您已关注该用户");
                result.put("targetUser", buildUserSimpleInfo(targetUser));
                result.put("action", "already_followed");
            } else {
                // 执行关注操作
                boolean success = userFollowService.followUser(currentUserId, targetUserId, "扫码关注");
                if (success) {
                    result.put("followed", true);
                    result.put("message", "关注成功");
                    result.put("targetUser", buildUserSimpleInfo(targetUser));
                    result.put("action", "follow_success");

                    // 记录扫码日志
                    log.info("扫码关注成功，followerId: {}, followingId: {}", currentUserId, targetUserId);

                } else {
                    return Result.error(500, "关注失败，请重试");
                }
            }

            return Result.success(result);

        } catch (Exception e) {
            log.error("扫码关注异常，userId: {}, scene: {}", currentUserId, scene, e);
            return Result.error(500, "系统错误，请稍后重试");
        }
    }

    /**
     * 解析扫码场景值获取用户信息
     */
    @GetMapping("/follow/parse")
    @Operation(summary = "解析扫码场景值")
    public Result<Map<String, Object>> parseFollowScene(@RequestParam String scene) {
        try {
            Long targetUserId = parseFollowSceneFun(scene);
            if (targetUserId == null) {
                return Result.error(400, "二维码无效");
            }

            User targetUser = userService.getById(targetUserId);
            if (targetUser == null || targetUser.getStatus() != 1) {
                return Result.error(404, "用户不存在或已被禁用");
            }

            Map<String, Object> result = new HashMap<>();
            result.put("targetUser", buildUserSimpleInfo(targetUser));

            // 添加用户统计信息
            result.put("followerCount", userFollowService.getFollowerCount(targetUserId));
            result.put("followingCount", userFollowService.getFollowingCount(targetUserId));

            // 如果已登录，检查关注状态
            Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
            if (currentUserId != null) {
                boolean isFollowing = userFollowService.isFollowing(currentUserId, targetUserId);
                result.put("isFollowing", isFollowing);
                result.put("isSelf", currentUserId.equals(targetUserId));
            }

            return Result.success(result);

        } catch (Exception e) {
            log.error("解析场景值异常，scene: {}", scene, e);
            return Result.error(500, "解析失败");
        }
    }

    /**
     * 获取用户商品数量（用于前端显示）
     */
    @GetMapping("/{userId}/product-count")
    @Operation(summary = "获取用户商品数量")
    public Result<Long> getUserProductCount(@PathVariable Long userId) {
        try {
            // 这里调用你的商品服务
            // Long count = productService.getUserProductCount(userId);
            Long count = 0L; // 临时值，需要实现商品服务

            return Result.success(count);
        } catch (Exception e) {
            log.error("获取用户商品数量异常，userId: {}", userId, e);
            return Result.success(0L);
        }
    }

    // ============ 私有方法 ============

    /**
     * 生成关注场景值
     * 格式: follow_{userId}_{timestamp}
     */
    private String generateFollowScene(Long userId) {
        long timestamp = System.currentTimeMillis() / 1000;
        return "follow_" + userId + "_" + timestamp;
    }

    /**
     * 解析关注场景值
     */
    private Long parseFollowSceneFun(String scene) {
        if (scene == null || !scene.startsWith("follow_")) {
            return null;
        }

        try {
            // 格式: follow_123_1698765432
            String[] parts = scene.split("_");
            if (parts.length >= 2) {
                return Long.parseLong(parts[1]);

                // 可选：检查时间戳是否过期（比如7天内有效）
                // long timestamp = Long.parseLong(parts[2]);
                // long currentTime = System.currentTimeMillis() / 1000;
                // if (currentTime - timestamp > 7 * 24 * 60 * 60) {
                //     return null; // 二维码已过期
                // }
            }
        } catch (NumberFormatException e) {
            log.error("解析场景值失败，scene: {}", scene, e);
        }

        return null;
    }

    /**
     * 构建二维码DTO
     */
    private FollowQrCodeDTO buildFollowQrCodeDTO(User user, String scene) {
        FollowQrCodeDTO dto = new FollowQrCodeDTO();
        if (user.getQrCodeDocId() != null) {
            dto.setQrCodeUrl(sysDocService.resolveAccessUrl(sysDocService.getById(user.getQrCodeDocId())));
        } else {
            dto.setQrCodeUrl(user.getQrCodeUrl());
        }
        dto.setUserId(user.getId());
        dto.setNickname(user.getNickname());
        if (user.getAvatarDocId() != null) {
            dto.setAvatarUrl(sysDocService.resolveAccessUrl(sysDocService.getById(user.getAvatarDocId())));
        } else {
            dto.setAvatarUrl(user.getAvatarUrl());
        }
        dto.setScene(scene);
        dto.setPagePath("pages/user/follow/follow");
        dto.setGenerateTime(LocalDateTime.now());
        dto.setTipText("微信扫码关注我");
        dto.setShareTitle(user.getNickname() + "的二维码");
        dto.setShareDescription("扫一扫，关注" + user.getNickname());
        dto.setValidDays(30);
        return dto;
    }

    /**
     * 构建用户简略信息
     */
    private Map<String, Object> buildUserSimpleInfo(User user) {
        Map<String, Object> info = new HashMap<>();
        info.put("userId", user.getId());
        info.put("nickname", user.getNickname());
        if (user.getAvatarDocId() != null) {
            info.put("avatarUrl", sysDocService.resolveAccessUrl(sysDocService.getById(user.getAvatarDocId())));
        } else {
            info.put("avatarUrl", user.getAvatarUrl());
        }
        info.put("gender", user.getGender());
        info.put("isVip", user.getIsVip());
        info.put("memo", user.getMemo());
        info.put("city", user.getCity());
        info.put("province", user.getProvince());
        info.put("country", user.getCountry());
        info.put("createTime", user.getCreateTime());
        return info;
    }

    /**
     * 内部类：用于将byte[]转换为MultipartFile
     */
    private static class ByteArrayMultipartFile implements org.springframework.web.multipart.MultipartFile {
        private final byte[] content;
        private final String name;
        private final String originalFilename;
        private final String contentType;

        public ByteArrayMultipartFile(byte[] content, String name, String originalFilename, String contentType) {
            this.content = content;
            this.name = name;
            this.originalFilename = originalFilename;
            this.contentType = contentType;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content == null || content.length == 0;
        }

        @Override
        public long getSize() {
            return content.length;
        }

        @Override
        public byte[] getBytes() {
            return content;
        }

        @Override
        public java.io.InputStream getInputStream() {
            return new java.io.ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(java.io.File dest) throws IllegalStateException {
            try {
                java.nio.file.Files.write(dest.toPath(), content);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to write file", e);
            }
        }
    }
}
