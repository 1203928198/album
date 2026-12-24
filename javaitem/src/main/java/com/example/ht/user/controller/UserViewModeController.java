package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.service.SysUserPrefService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@Tag(name = "User", description = "用户偏好/视图切换")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserViewModeController {

    private final SysUserPrefService prefService;


    @Data
    public static class UserPrefDTO {
        private String mode;  // buy|sell
        private String style; // style1|style2 / waterfall|shoujihao|moments|list
    }

    @PostMapping("/view-mode")
    @Operation(summary = "切换个人中心视图：buy|sell")
    public Result<Void> switchViewMode(@RequestBody UserPrefDTO dto) {
        if (dto == null || dto.getMode() == null) {
            return Result.error(400, "参数错误");
        }
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        String mode = ("sell".equalsIgnoreCase(dto.getMode())) ? "sell" : "buy";
        prefService.setViewMode(uid, mode);
        return Result.success();
    }

    @GetMapping("/view-mode")
    @Operation(summary = "获取当前用户的个人中心视图偏好")
    public Result<String> getViewMode() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        String mode = prefService.getViewMode(uid);
        return Result.success(mode);
    }

    @PostMapping("/category-sheet-style")
    @Operation(summary = "保存商品分类弹窗风格：style1|style2")
    public Result<Void> saveCategorySheetStyle(@RequestBody UserPrefDTO dto) {
        if (dto == null || dto.getStyle() == null) {
            return Result.error(400, "参数错误");
        }
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        String style = "style2".equalsIgnoreCase(dto.getStyle()) ? "style2" : "style1";
        prefService.setCategorySheetStyle(uid, style);
        return Result.success();
    }

    @GetMapping("/category-sheet-style")
    @Operation(summary = "获取当前用户的商品分类弹窗风格")
    public Result<String> getCategorySheetStyle() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(prefService.getCategorySheetStyle(uid));
    }

    @PostMapping("/good-detail-style")
    @Operation(summary = "保存商品详情页风格：style1|style2")
    public Result<Void> saveGoodDetailStyle(@RequestBody UserPrefDTO dto) {
        if (dto == null || dto.getStyle() == null) {
            return Result.error(400, "参数错误");
        }
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        String style = "style2".equalsIgnoreCase(dto.getStyle()) ? "style2" : "style1";
        prefService.setGoodDetailStyle(uid, style);
        return Result.success();
    }

    @GetMapping("/good-detail-style")
    @Operation(summary = "获取当前用户的商品详情页风格")
    public Result<String> getGoodDetailStyle() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(prefService.getGoodDetailStyle(uid));
    }

    @PostMapping("/preview-style")
    @Operation(summary = "保存商品预览风格：waterfall|shoujihao|moments|list|three-grid-a|three-grid-b|two-grid|two-fold|stall")
    public Result<Void> savePreviewStyle(@RequestBody UserPrefDTO dto) {
        if (dto == null || dto.getStyle() == null) {
            return Result.error(400, "参数错误");
        }
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        try {
            prefService.setPreviewStyle(uid, dto.getStyle());
            return Result.success();
        } catch (Exception e) {
            log.error("保存商品预览风格失败, userId={}, style={}", uid, dto.getStyle(), e);
            return Result.error(500, "保存展示风格失败，请稍后重试");
        }
    }

    @GetMapping("/preview-style")
    @Operation(summary = "获取当前用户的商品预览风格")
    public Result<String> getPreviewStyle() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(prefService.getPreviewStyle(uid));
    }

}

