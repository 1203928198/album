package com.example.ht.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.dto.WxLoginResponse;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.SysUserPrefService;
import com.example.ht.util.JwtUtil;
import com.example.ht.util.DiceBearUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 本地联调专用登录接口（非生产）
 * - 通过 openid/nickname 直接登录，便于前端联调演示
 * - 默认关闭，需设置 auth.dev.enabled=true 才会启用
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Validated
@ConditionalOnProperty(name = "auth.dev.enabled", havingValue = "true", matchIfMissing = false)
@Profile("local")
@Tag(name = "Auth(Dev)", description = "本地开发免登接口，仅local生效")
public class DevAuthController {
    @javax.annotation.Resource
    private com.example.ht.service.WithdrawalInstructionsService withdrawalInstructionsService;


    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final SysUserPrefService sysUserPrefService;
    private final DiceBearUtil diceBearUtil;
    private final AdministratorService administratorService;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration:86400000}")
    private long jwtExpirationMs;

    /**
     * 开发环境直登
     * @param openid   唯一标识（必填）
     * @param nickname 昵称（可选）
     */
    @PostMapping("/devLogin")
    public Result<WxLoginResponse> devLogin(@RequestParam @NotBlank(message = "openid不能为空") String openid,
                                            @RequestParam(required = false) String nickname) {
        try {
            log.info("[DEV] 模拟登录 openid={}, nickname={}", openid, nickname);
            // 1. 查找或创建用户
            User user = userMapper.selectByOpenid(openid);
            if (user == null) {
                user = new User();
                user.setOpenid(openid);
                user.setUnionid(null);
                user.setUsername("dev_" + openid);
                user.setPassword("dev-login-placeholder");
                user.setNickname(nickname != null ? nickname : "演示用户");
                user.setAvatarUrl(diceBearUtil.userAvatar(openid));
                user.setGender(0);
                user.setCountry("");
                user.setProvince("");
                user.setCity("");
                user.setStatus(1);
                user.setCreateTime(java.time.LocalDateTime.now());
                user.setUpdateTime(java.time.LocalDateTime.now());
                userMapper.insert(user);
            } else {
                // 更新昵称（若提供）
                if (nickname != null && !nickname.isEmpty()) {
                    user.setNickname(nickname);
                }
                user.setUpdateTime(java.time.LocalDateTime.now());
                userMapper.updateById(user);
            }

            // 2. 生成JWT
            String token = jwtUtil.generateToken(openid, user.getId().toString());
            withdrawalInstructionsService.clearLoginShown(user.getId());

            // 3. 组装响应（与 /auth/wxLogin 保持一致结构）
            WxLoginResponse resp = new WxLoginResponse();
            resp.setToken(token);
//            WxLoginResponse.WxUserResponse ur = new WxLoginResponse.WxUserResponse();
//            ur.setId(String.valueOf(user.getId()));
//            ur.setOpenid(openid);
//            ur.setNickName(user.getNickname());
//            ur.setAvatarUrl(user.getAvatarUrl());
//            try {
//                String viewMode = sysUserPrefService.getViewMode(user.getId());
//                ur.setViewMode(viewMode);
//            } catch (Exception ignore) {}
//            resp.setUser(ur);

            return Result.success(200, "登录成功", resp);
        } catch (Exception e) {
            log.error("[DEV] 模拟登录失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    @Operation(summary = "本地免登，返回测试Token")
    @PostMapping("/dev-login")
    public Result<Map<String, Object>> devLogin(
            @Parameter(description = "用户名，可选") @RequestParam(value = "username", required = false) String username,
            @Parameter(description = "用户ID，可选") @RequestParam(value = "userId", required = false) Long userId) {
        if (username == null || username.isEmpty()) {
            username = "tester";
        }
        if (userId == null) {
            userId = 1L;
        }
        Date now = new Date();
        Date exp = new Date(now.getTime() + jwtExpirationMs);

        String token = Jwts.builder()
                .setSubject(String.valueOf(userId))
                .claim("username", username)
                .claim("roles", "USER")
                .setIssuedAt(now)
                .setExpiration(exp)
                .signWith(SignatureAlgorithm.HS256, jwtSecret.getBytes(StandardCharsets.UTF_8))
                .compact();
        withdrawalInstructionsService.clearLoginShown(userId);

        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("userId", userId);
        data.put("username", username);
        data.put("expireAt", exp.getTime());
        return Result.success(data);
    }

    /**
     * 本地免登管理员（仅local）
     * - 直接用 admin_user 表中启用(status=0)的后台管理员签发管理员 JWT，
     *   以便管理端 /admin/** 的管理员权限校验（AdminPermissionUtil）能通过
     */
    @Operation(summary = "本地免登管理员，返回管理员Token")
    @PostMapping("/devAdminLogin")
    public Result<WxLoginResponse> devAdminLogin(@RequestParam(value = "nickname", required = false) String nickname) {
        try {
            // 1. 在 admin_user 表中找启用中的管理员（优先已知管理员用户名）
            Administrator admin = findEnabledAdministrator();
            if (admin == null) {
                log.warn("[DEV] 管理员免登失败：admin_user 表中没有 status=0 的启用管理员");
                return Result.error(400, "admin_user表中没有启用中的管理员，请先在线上库配置管理员");
            }

            // 2. 生成JWT（管理员 token，带 tokenType=ADMIN，userId 取 admin_user.id，
            //    否则 permissionService.requireAdmin 查不到对应管理员记录）
            String token = jwtUtil.generateAdminToken(admin.getUserName(), admin.getId().toString());
            log.info("[DEV] 管理员免登成功: admin_user.id={}, userName={}", admin.getId(), admin.getUserName());

            // 3. 组装响应体
            WxLoginResponse resp = new WxLoginResponse();
            resp.setToken(token);
            return Result.success(200, "登录成功(管理员)", resp);
        } catch (Exception e) {
            log.error("[DEV] 管理员免登失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 查找 admin_user 表中启用中的管理员（status=0）。
     * 优先匹配 admin/root/administrator/常用管理员账号，其次取第一个启用管理员。
     */
    private Administrator findEnabledAdministrator() {
        Administrator matched = administratorService.list(
                new LambdaQueryWrapper<Administrator>()
                        .eq(Administrator::getStatus, 0)
                        .and(w -> w.eq(Administrator::getUserName, "admin")
                                .or().eq(Administrator::getUserName, "root")
                                .or().eq(Administrator::getUserName, "administrator")
                                .or().eq(Administrator::getUserName, "q63571037"))
                        .orderByAsc(Administrator::getId)
                        .last("limit 1"))
                .stream().findFirst().orElse(null);
        if (matched != null) {
            return matched;
        }
        return administratorService.list(
                new LambdaQueryWrapper<Administrator>()
                        .eq(Administrator::getStatus, 0)
                        .orderByAsc(Administrator::getId)
                        .last("limit 1"))
                .stream().findFirst().orElse(null);
    }

    @Operation(summary = "Token 调试（仅local）")
    @GetMapping("/tokenDebug")
    public Result<Map<String, Object>> tokenDebug(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        Map<String, Object> data = new HashMap<>();
        try {
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                data.put("error", "缺少 Authorization Bearer 头");
                return Result.error(4011, "Token不能为空");
            }
            String token = authHeader.substring(7);
            data.put("token", token);
            data.put("valid", jwtUtil.validateToken(token));
            try { data.put("openid", jwtUtil.getOpenidFromToken(token)); } catch (Exception ignore) {}
            try { data.put("userId", jwtUtil.getUserIdFromToken(token)); } catch (Exception ignore) {}
            try { data.put("exp", jwtUtil.getExpirationDateFromToken(token)); } catch (Exception ignore) {}
            return Result.success(data);
        } catch (Exception e) {
            Map<String, Object> err = new HashMap<>();
            err.put("exception", e.getMessage());
            return Result.error(4012, "Token无效或已过期");
        }
    }
}

