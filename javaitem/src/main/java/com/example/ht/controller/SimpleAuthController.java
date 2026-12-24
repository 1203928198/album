package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import com.example.ht.util.CaptchaGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.HashMap;
import java.util.Map;

/**
 * 简化的认证控制器(测试版本)
 *
 * 注意: 此控制器已禁用,因为与AuthController路由冲突
 * 如需启用,请设置: simple.auth.enabled=true
 *
 * @author ht
 * @since 2024-01-01
 * @deprecated 请使用 AuthController
 */
//@RestController
//@RequestMapping("/auth")
//@ConditionalOnProperty(name = "simple.auth.enabled", havingValue = "true", matchIfMissing = false)
public class SimpleAuthController {

    private final UserService userService;
    private final CaptchaGenerator captchaGenerator;

    @Autowired
    public SimpleAuthController(UserService userService, CaptchaGenerator captchaGenerator) {
        this.userService = userService;
        this.captchaGenerator = captchaGenerator;
    }

    /**
     * 简化的用户注册
     */
    @PostMapping("/register")
    public Result<String> register(@Valid @RequestBody User user) {
        try {
            if (userService.register(user)) {
                return Result.success("注册成功");
            } else {
                return Result.error("用户名已存在");
            }
        } catch (Exception e) {
            return Result.error("注册失败: " + e.getMessage());
        }
    }

    /**
     * 生成图形验证码
     *
     * @return 包含uuid和base64图片的验证码数据
     */
    @GetMapping("/generate")
    public Result<Map<String, String>> generateCaptcha() {
        try {
            Map<String, String> captcha = captchaGenerator.generateCaptcha();
            return Result.success(captcha);
        } catch (Exception e) {
            return Result.error("生成验证码失败: " + e.getMessage());
        }
    }

    /**
     * 简化的用户信息查询
     */
    @GetMapping("/user/{username}")
    public Result<User> getUserInfo(@PathVariable String username) {
        try {
            User user = userService.findByUsername(username);
            if (user != null) {
                user.setPassword(null); // 不返回密码
                return Result.success(user);
            } else {
                return Result.error("用户不存在");
            }
        } catch (Exception e) {
            return Result.error("查询失败: " + e.getMessage());
        }
    }

    /**
     * 测试接口
     */
    @GetMapping("/test")
    public Result<Map<String, Object>> test() {
        Map<String, Object> data = new HashMap<>();
        data.put("message", "认证服务正常运行");
        data.put("timestamp", System.currentTimeMillis());
        return Result.success(data);
    }
}
