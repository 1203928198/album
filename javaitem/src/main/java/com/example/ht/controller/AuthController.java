package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.entity.AuthLoginReqVO;
import com.example.ht.entity.AuthLoginRespVO;
import com.example.ht.entity.CaptchaVO;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.security.AdminLoginHistoryService;
import com.example.ht.security.AdminLoginAccessService;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/auth")
@Tag(name = "管理后台-用户管理", description = "管理后台用户管理相关接口")
@Slf4j
public class AuthController {
    @Autowired
    private UserService userService;

    @Autowired
    AdministratorService administratorService;

    @Autowired
    AdminLoginHistoryService adminLoginHistoryService;

    @Autowired
    AdminLoginAccessService adminLoginAccessService;

    @PostMapping("/login")
    @PermitAll
    @Operation(summary = "使用账号密码登录")
    public Result<AuthLoginRespVO> login(@RequestBody @Valid AuthLoginReqVO reqVO,
                                         HttpServletRequest request) {
        AuthLoginRespVO response = administratorService.login(reqVO);
        adminLoginAccessService.check(response.getId(), request);
        adminLoginHistoryService.record(response.getId(), request);
        return Result.success(response);
    }
    /**
     * 生成验证码
     */
    @GetMapping("/generate")
    public Result<CaptchaVO> generateCaptcha() {
        return Result.success(administratorService.generateCaptcha());
    }
    /**
     * 验证验证码
     */
    @PostMapping("/verify")
    public boolean verifyCaptcha(@RequestParam String uuid, @RequestParam String code) {
        return administratorService.verifyCaptcha(uuid, code);
    }
    /**
     * 用户注册
     */
    @PostMapping("/register")
    public Result<String> register(@Valid @RequestBody User user) {
        if (userService.register(user)) {
            return Result.success("注册成功");
        } else {
            return Result.error("用户名已存在");
        }
    }

    /**
     * 获取当前用户信息
     */
//    @GetMapping("/info")
//    public Result<User> getCurrentUser(@RequestHeader("Authorization") String token) {
//        String username = jwtUtil.extractUsername(token.substring(7));
//        User user = userService.findByUsername(username);
//        if (user != null) {
//            user.setPassword(null); // 不返回密码
//            return Result.success(user);
//        } else {
//            return Result.error("用户不存在");
//        }
//    }

}
