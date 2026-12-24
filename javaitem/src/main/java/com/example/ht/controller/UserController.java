package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.entity.AuthLoginReqVO;
import com.example.ht.entity.AuthLoginRespVO;
import com.example.ht.entity.CaptchaVO;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.web.bind.annotation.*;

import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import java.util.HashMap;
import java.util.Map;

/**
 * 认证控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/user")
@Tag(name = "管理后台-用户管理", description = "管理后台用户管理相关接口")
@Slf4j
public class UserController {

    @Autowired
    private UserService userService;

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
     * 获取当前用户微信绑定状态
     */
    @GetMapping("/wechat/bindStatus")
    public Result<Map<String, Object>> getWechatBindStatus() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error("用户未登录");
        }
        User user = userService.getById(userId);

        Map<String, Object> result = new HashMap<>();
        boolean bound = user.getOpenid() != null && !user.getOpenid().isEmpty();
        result.put("bound", bound);
        if (bound) {
            String openid = user.getOpenid();
            result.put("openidMask", openid.substring(0, 4) + "****");
        }
        return Result.success(result);
    }

    /**
     * 手机号登录用户绑定微信（通过wx.login获取code换取openid）
     */
    @PostMapping("/bindWechat")
    public Result<Void> bindWechat(@RequestBody Map<String, String> params) {
        String code = params.get("code");
        if (code == null || code.isEmpty()) {
            return Result.error("缺少微信登录code");
        }
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error("用户未登录");
        }
        userService.bindWechatByCode(userId, code);
        return Result.success();
    }

}
