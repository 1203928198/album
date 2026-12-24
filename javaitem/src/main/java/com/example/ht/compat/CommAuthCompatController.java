package com.example.ht.compat;

import com.example.ht.common.Result;
import com.example.ht.dto.WxLoginRequest;
import com.example.ht.dto.WxLoginResponse;
import com.example.ht.user.entity.User;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.service.SysUserPrefService;
import com.example.ht.user.service.UserService;
import com.example.ht.user.service.WxAuthService;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 兼容层：适配历史前端 /commAuth/* 调用
 * 注意：此Controller仅作为过渡期兼容，建议前端尽快切换到 /auth/* 与 /user/* 新接口
 */
@Slf4j
@RestController
@RequestMapping("/commAuth")
@RequiredArgsConstructor
@Tag(name = "Compat-CommAuth", description = "历史 /commAuth 路由兼容层")
public class CommAuthCompatController {

    private final com.example.ht.service.WithdrawalInstructionsService withdrawalInstructionsService;
    private final WxAuthService wxAuthService;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SysUserPrefService sysUserPrefService;

    /**
     * 兼容登录
     * - 若包含 code -> 走微信登录
     * - 若包含 username/password -> 走手机号/账号密码登录
     * 返回结构兼容历史：{"token":"...","user":{"commUser":{...}}}
     */
    @PostMapping("/login")
    @Operation(summary = "兼容登录：code 或 username/password")
    public Object compatLogin(@RequestBody Map<String, Object> body) {
        try {
            String code = asString(body.get("code"));
            if (StringUtils.hasText(code) || StringUtils.hasText(asString(body.get("testOpenid")))) {
                // 微信登录
                WxLoginRequest req = new WxLoginRequest();
                req.setCode(StringUtils.hasText(code) ? code : "FAKE_CODE");
                WxLoginResponse resp = wxAuthService.wxLogin(req);
                // 包装为兼容结构
                Map<String, Object> compat = new HashMap<>();
                compat.put("token", resp.getToken());
                Map<String, Object> user = new HashMap<>();
                user.put("commUser", buildCommUserFromWx(resp));
                compat.put("user", user);
                return compat;
            }
            // 账号/密码登录
            String username = asString(body.get("username"));
            String password = asString(body.get("password"));
            if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
                return Result.error(400, "参数错误：缺少登录凭证");
            }
            User u = userService.findByUsername(username);
            if (u == null || !passwordEncoder.matches(password, u.getPassword())) {
                return Result.error(401, "用户名或密码错误");
            }
            String token = jwtUtil.generateToken("pwd", String.valueOf(u.getId()));
            withdrawalInstructionsService.clearLoginShown(u.getId());
            Map<String, Object> compat = new HashMap<>();
            compat.put("token", token);
            Map<String, Object> user = new HashMap<>();
            user.put("commUser", buildCommUserFromUser(u));
            compat.put("user", user);
            return compat;
        } catch (Exception e) {
            log.error("兼容登录失败", e);
            return Result.error(500, "登录失败：" + e.getMessage());
        }
    }

    /**
     * 兼容获取用户信息：返回 { commUser: {...} }
     */
    @GetMapping("/info")
    @Operation(summary = "兼容获取用户资料")
    public Object compatInfo() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        User u = userService.getById(uid);
        Map<String, Object> res = new HashMap<>();
        res.put("commUser", buildCommUserFromUser(u));
        return res;
    }



    /**
     * 兼容更新用户资料：允许 nickname、avatarName、avatarUrl、phone
     */
    @PostMapping("/updateProfile")
    @Operation(summary = "兼容更新用户资料")
    public Object compatUpdateProfile(@RequestBody Map<String, Object> body) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        try {
            User u = userService.getById(uid);
            if (u == null) {
                return Result.error(404, "用户不存在");
            }
            String nickname = asString(body.get("nickname"));
            String avatarName = asString(body.get("avatarName"));
            String avatarUrl = asString(body.get("avatarUrl"));
            String phone = asString(body.get("contactPhone"));
            if (StringUtils.hasText(nickname)) u.setNickname(nickname);
            if (StringUtils.hasText(avatarName)) u.setAvatarName(avatarName);
            if (StringUtils.hasText(phone)) u.setPhone(phone);
            userService.updateById(u);
            Map<String, Object> res = new HashMap<>();
            res.put("commUser", buildCommUserFromUser(u));
            return res;
        } catch (Exception e) {
            log.error("更新资料失败", e);
            return Result.error(500, "更新资料失败：" + e.getMessage());
        }
    }

    private Map<String, Object> buildCommUserFromWx(WxLoginResponse resp) {
        Map<String, Object> m = new HashMap<>();
//        if (resp == null || resp.getUser() == null) return m;
//        WxLoginResponse.WxUserResponse u = resp.getUser();
//        m.put("userId", safeLong(u.getId()));
//        m.put("nickname", u.getNickName());
//        m.put("avatarName", u.getAvatarName());
//        m.put("avatarUrl", u.getAvatarUrl());
//        m.put("gender", u.getGender());
//        m.put("phone", u.getPhone());
//        // 视图偏好
//        m.put("viewMode", u.getViewMode());
        return m;
    }

    private Map<String, Object> buildCommUserFromUser(User u) {
        Map<String, Object> m = new HashMap<>();
        if (u == null) return m;
        try { m.put("userId", u.getId()); } catch (Exception ignore) {}
        m.put("nickname", u.getNickname());
        m.put("avatarName", u.getAvatarName());
        m.put("gender", u.getGender());
        m.put("phone", u.getPhone());
        // 从偏好服务补充视图偏好
        try { m.put("viewMode", sysUserPrefService.getViewMode(u.getId())); } catch (Exception ignore) {}
        return m;
    }

    private String asString(Object o) { return o == null ? null : String.valueOf(o); }
    private Long safeLong(String s) { try { return Long.valueOf(s); } catch (Exception e) { return null; } }
}

