package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.exception.BusinessException;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.dto.AlbumPasswordSetRequest;
import com.example.ht.user.dto.AlbumPasswordVerifyRequest;
import com.example.ht.user.dto.AlbumVisibilityResponse;
import com.example.ht.user.entity.UserAlbum;
import com.example.ht.user.service.UserAlbumService;
import com.example.ht.user.service.UserService;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户相册控制器
 *
 * @author ht
 * @since 2024-12-02
 */
@Slf4j
@RestController
@RequestMapping("/user/album")
@RequiredArgsConstructor
@Tag(name = "用户相册管理")
public class UserAlbumController {

    private final UserAlbumService userAlbumService;
    private final UserService userService;
    private final JwtUtil jwtUtil;

    @GetMapping("/list")
    @Operation(summary = "获取当前用户相册照片列表")
    public Result<List<UserAlbum>> getAlbumPhotos(@RequestParam(defaultValue = "9") Integer limit) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        List<UserAlbum> photos = userAlbumService.getUserAlbumPhotos(userId, limit);
        return Result.success(photos);
    }

    @PostMapping("/upload")
    @Operation(summary = "上传相册照片")
    public Result<Long> uploadPhoto(@RequestParam String photoUrl,
                                     @RequestParam(defaultValue = "1") Integer photoType,
                                     @RequestParam(defaultValue = "0") Integer sortOrder) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Long photoId = userAlbumService.uploadPhoto(userId, photoUrl, photoType, sortOrder);
            return Result.success(photoId);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "上传失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{photoId}")
    @Operation(summary = "删除相册照片")
    public Result<Boolean> deletePhoto(@PathVariable Long photoId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            boolean success = userAlbumService.deletePhoto(userId, photoId);
            return success ? Result.success(true) : Result.error(404, "照片不存在");
        } catch (IllegalArgumentException e) {
            return Result.error(403, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "删除失败: " + e.getMessage());
        }
    }

    @PutMapping("/{photoId}/sort")
    @Operation(summary = "更新照片排序")
    public Result<Boolean> updatePhotoSort(@PathVariable Long photoId,
                                            @RequestParam Integer sortOrder) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            boolean success = userAlbumService.updatePhotoSort(userId, photoId, sortOrder);
            return success ? Result.success(true) : Result.error(404, "照片不存在");
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            return Result.error(500, "更新失败: " + e.getMessage());
        }
    }

    /**
     * 设置相册访问密码
     */
    @PostMapping("/setPassword")
    @Operation(summary = "设置相册访问密码", description = "设置4-6位数字密码并设置可见性（0=所有人可见，1=密码访问）")
    public Result<?> setAlbumPassword(@Valid @RequestBody AlbumPasswordSetRequest request,
                                       HttpServletRequest httpRequest) {
        try {
            // 获取当前用户ID
            String token = httpRequest.getHeader("Authorization");
            if (token == null || !token.startsWith("Bearer ")) {
                return Result.error(401, "未登录");
            }
            token = token.substring(7);
            String userIdStr = jwtUtil.getUserIdFromToken(token);
            if (userIdStr == null) {
                return Result.error(401, "token无效");
            }
            Long userId = Long.valueOf(userIdStr);

            // 设置默认可见性（如果未提供）
            Integer visibility = request.getAlbumVisibility();
            if (visibility == null) {
                visibility = 1; // 默认为密码访问
            }

            // 调用服务层设置密码
            boolean result = userService.setAlbumPassword(userId, request.getAlbumPassword(), visibility);

            if (result) {
                log.info("[设置相册密码] 用户 {} 设置成功", userId);
                return Result.success("相册密码设置成功");
            } else {
                return Result.error(500, "相册密码设置失败");
            }
        } catch (com.example.ht.exception.BusinessException e) {
            log.warn("[设置相册密码] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[设置相册密码] 系统异常", e);
            return Result.error(500, "系统错误，请稍后重试");
        }
    }

    /**
     * 验证相册访问密码
     */
    @PostMapping("/verifyPassword")
    @Operation(summary = "验证相册访问密码", description = "访问者输入密码验证是否能访问目标用户的相册")
    public Result<Map<String, Object>> verifyAlbumPassword(@Valid @RequestBody AlbumPasswordVerifyRequest request) {
        try {
            log.info("[验证相册密码] 开始验证，目标用户: {}", request.getTargetUserId());

            // 验证密码
            boolean verified = userService.verifyAlbumPassword(request.getTargetUserId(), request.getPassword());

            Map<String, Object> result = new HashMap<>();
            result.put("verified", verified);
            result.put("message", verified ? "密码验证成功" : "密码错误");

            if (verified) {
                return Result.success(200, "验证成功", result);
            } else {
                return Result.error(400, "密码错误");
            }
        } catch (Exception e) {
            log.error("[验证相册密码] 系统异常", e);
            return Result.error(500, "验证失败，请稍后重试");
        }
    }

    /**
     * 检查相册访问权限
     */
    @GetMapping("/checkAccess/{targetUserId}")
    @Operation(summary = "检查相册访问权限", description = "检查访问者是否有权限查看目标用户相册")
    public Result<AlbumVisibilityResponse> checkAlbumAccess(
            @PathVariable Long targetUserId,
            HttpServletRequest httpRequest) {
        try {
            // 获取当前用户ID（可能未登录）
            Long currentUserId = null;
            try {
                String token = httpRequest.getHeader("Authorization");
                if (token != null && token.startsWith("Bearer ")) {
                    token = token.substring(7);
                    String userIdStr = jwtUtil.getUserIdFromToken(token);
                    if (userIdStr != null) {
                        currentUserId = Long.valueOf(userIdStr);
                    }
                }
            } catch (Exception e) {
                log.debug("获取当前用户ID失败: {}", e.getMessage());
            }

            // 检查是否为相册所有者
            if (currentUserId != null && currentUserId.equals(targetUserId)) {
                return Result.success(AlbumVisibilityResponse.owner());
            }

            // 获取相册可见性
            Integer visibility = userService.getAlbumVisibility(targetUserId);

            // 如果是公开可见
            if (visibility == null || visibility == 0) {
                return Result.success(AlbumVisibilityResponse.publicAccess());
            }

            // 如果需要密码
            return Result.success(AlbumVisibilityResponse.needPassword());

        } catch (Exception e) {
            log.error("[检查相册访问权限] 系统异常", e);
            return Result.error(500, "检查失败，请稍后重试");
        }
    }

    /**
     * 更新相册可见性
     */
    @PostMapping("/visibility/{visibility}")
    @Operation(summary = "更新相册可见性", description = "更新相册可见性设置（0=所有人可见，1=密码访问）")
    public Result<String> updateAlbumVisibility(
            @PathVariable("visibility")
            @NotNull(message = "可见性参数不能为空")
            @Min(value = 0, message = "可见性参数必须是0或1")
            @Max(value = 1, message = "可见性参数必须是0或1")
            Integer visibility) {

        try {
            // 获取当前用户ID - 使用 SecurityUserUtil
            Long userId = SecurityUserUtil.currentUserIdOrNull();
            if (userId == null) {
                return Result.error(401, "未登录");
            }

            log.info("[更新相册可见性] 用户 {} 请求更新可见性为: {}", userId, visibility);

            // 调用服务层更新
            boolean result = userService.updateAlbumVisibility(userId, visibility);

            if (result) {
                log.info("[更新相册可见性] 用户 {} 更新成功", userId);
                return Result.success("相册可见性更新成功");
            } else {
                log.error("[更新相册可见性] 用户 {} 更新失败", userId);
                return Result.error(500, "相册可见性更新失败");
            }

        } catch (BusinessException e) {
            log.warn("[更新相册可见性] 业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("[更新相册可见性] 系统异常", e);
            return Result.error(500, "系统错误，请稍后重试");
        }
    }
    /**
     * 获取当前用户相册设置
     */
    @GetMapping("/settings")
    @Operation(summary = "获取当前用户相册设置", description = "获取相册可见性和是否设置密码")
    public Result<Map<String, Object>> getAlbumSettings(HttpServletRequest httpRequest) {
        try {
            // 获取当前用户ID
            String token = httpRequest.getHeader("Authorization");
            if (token == null || !token.startsWith("Bearer ")) {
                return Result.error(401, "未登录");
            }
            token = token.substring(7);
            String userIdStr = jwtUtil.getUserIdFromToken(token);
            if (userIdStr == null) {
                return Result.error(401, "token无效");
            }
            Long userId = Long.valueOf(userIdStr);

            // 获取相册可见性
            Integer visibility = userService.getAlbumVisibility(userId);

            // 检查是否设置了密码
            com.example.ht.user.entity.User user = userService.getById(userId);
            boolean hasPassword = user != null && user.getAlbumPassword() != null && !user.getAlbumPassword().isEmpty();

            Map<String, Object> settings = new HashMap<>();
            settings.put("albumVisibility", visibility);
            settings.put("hasPassword", hasPassword);

            return Result.success(settings);
        } catch (Exception e) {
            log.error("[获取相册设置] 系统异常", e);
            return Result.error(500, "获取失败，请稍后重试");
        }
    }
}
