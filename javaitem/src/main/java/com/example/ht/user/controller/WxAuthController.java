package com.example.ht.user.controller;

import com.example.ht.common.ErrorCode;
import com.example.ht.common.Result;
import com.example.ht.common.ratelimit.RateLimit;
import com.example.ht.dto.Admin.AccountLoginRequest;
import com.example.ht.dto.ScanLoginSimpleRequest;
import com.example.ht.dto.WxLoginRequest;
import com.example.ht.dto.WxLoginResponse;
import com.example.ht.exception.BusinessException;
import com.example.ht.security.TokenBlacklistService;
import com.example.ht.user.dto.PhoneQuickLoginRequest;
import com.example.ht.user.dto.PhoneSmsRequest;
import com.example.ht.user.dto.UserProfileDTO;
import com.example.ht.user.dto.WxPhoneLoginRequest;
import com.example.ht.sms.service.SmsService;  // 修正：SmsService在sms.service包中
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.SysUserPrefService;
import com.example.ht.user.service.UserOnlineStatusService;
import com.example.ht.user.service.WxAuthService;
import com.example.ht.util.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * 微信登录控制器
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/user/auth")
@RequiredArgsConstructor
@Tag(name = "微信认证登录接口")
public class WxAuthController {
    private final SysUserPrefService sysUserPrefService;

    private final com.example.ht.service.WithdrawalInstructionsService withdrawalInstructionsService;
    private final WxAuthService wxAuthService;
    private final UserOnlineStatusService userOnlineStatusService;
    private final ObjectProvider<com.example.ht.security.TokenBlacklistService> tokenBlacklistServiceProvider;
    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final SmsService smsService;
    private final ApplicationContext applicationContext;
    /**
     * 微信登录
     *
     * @param request 登录请求
     * @return 登录响应
     */
    @PostMapping("/wxLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(
        summary = "微信小程序登录", 
        description = "通过微信小程序授权code完成用户登录，返回JWT token和用户信息。" +
                     "支持新用户自动注册，已注册用户直接登录。"
    )
    @ApiResponses(value = {
            @ApiResponse(
                responseCode = "200", 
                description = "登录成功",
                content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = Result.class),
                    examples = {
                        @ExampleObject(
                            name = "成功示例",
                            summary = "登录成功返回",
                            value = "{\"success\":true,\"code\":200,\"message\":\"登录成功\",\"data\":{\"token\":\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...\",\"user\":{\"id\":\"1\",\"nickname\":\"微信用户\",\"avatarUrl\":\"https://...\",\"openid\":\"oXXXX\",\"viewMode\":\"buy\"}}}"
                        )
                    }
                )
            ),
            @ApiResponse(
                responseCode = "400", 
                description = "登录失败 - 参数错误或微信接口调用失败",
                content = @Content(
                    mediaType = "application/json",
                    examples = {
                        @ExampleObject(
                            name = "code无效",
                            summary = "微信code无效或已过期",
                            value = "{\"success\":false,\"code\":4022,\"message\":\"微信登录code无效或已过期\",\"data\":null}"
                        ),
                        @ExampleObject(
                            name = "微信API错误",
                            summary = "微信接口调用失败",
                            value = "{\"success\":false,\"code\":4024,\"message\":\"微信接口调用失败\",\"data\":null}"
                        )
                    }
                )
            ),
            @ApiResponse(
                responseCode = "429", 
                description = "请求过于频繁 - 触发限流保护",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "限流示例",
                        summary = "触发频率限制",
                        value = "{\"success\":false,\"code\":4291,\"message\":\"请求过于频繁，请稍后再试\",\"data\":null}"
                    )
                )
            )
    })
    public Result<WxLoginResponse> wxLogin(@Valid @RequestBody WxLoginRequest request) {
        try {
            log.info("微信登录请求: {}", request);
            WxLoginResponse response = wxAuthService.wxLogin(request);
            // 附带用户视图偏好（buy|sell），用于前端默认视图
            try {
                Long uid = response != null && response.getUser() != null ? Long.valueOf(response.getUser().getUserId()) : null;
                if (uid != null) {
                    String viewMode = sysUserPrefService.getViewMode(uid);
                    if (response.getUser() != null) {
                        response.getUser().setViewMode(viewMode);
                    }
                }
            } catch (Exception ignore) {}
            return Result.success(200, "登录成功", response);
        } catch (Exception e) {
            log.error("微信登录失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 微信APP登录
     *
     * @param request 登录请求
     * @return 登录响应
     */
    @PostMapping("/appWxLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(
        summary = "微信APP登录", 
        description = "通过微信APP授权code完成用户登录，返回JWT token和用户信息。" +
                     "支持新用户自动注册，已注册用户直接登录。"
    )
    public Result<WxLoginResponse> appWxLogin(@Valid @RequestBody WxLoginRequest request) {
        try {
            log.info("微信APP登录请求: {}", request);
            WxLoginResponse response = wxAuthService.appWxLogin(request);
            // 附带用户视图偏好
            enrichUserViewMode(response);
            return Result.success(200, "登录成功", response);
        } catch (Exception e) {
            log.error("微信APP登录失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 微信服务号登录
     * 使用 前端发送的code
     * 获取用户信息 和 AccessToken
     *
     *
     * @param request 登录请求
     * @return 登录响应
     */
    @PostMapping("/wxServiceLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(
        summary = "微信服务号登录",
        description = "通过微信H5页面授权code完成用户登录，返回JWT token和用户信息。" +
                     "支持新用户自动注册，已注册用户直接登录。"
    )
    public Result<WxLoginResponse> wxServiceLogin(@Valid @RequestBody WxLoginRequest request) {
        try {
            log.info("微信服务号登录请求: {}", request);
            WxLoginResponse response = wxAuthService.serviceWxLogin(request);
            // 附带用户视图偏好
            enrichUserViewMode(response);
            return Result.success(200, "登录成功", response);
        } catch (Exception e) {
            log.error("微信服务号登录失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 微信网站应用扫码登录
     *
     * @param request 登录请求（需传code，前端从微信回调URL中获取）
     * @return 登录响应
     */
    @PostMapping("/webWxLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(
        summary = "微信网站应用扫码登录",
        description = "通过微信开放平台网站应用扫码授权的code完成用户登录，返回JWT token和用户信息。" +
                     "支持新用户自动注册，已注册用户直接登录。"
    )
    @ApiResponses(value = {
            @ApiResponse(
                responseCode = "200",
                description = "登录成功",
                content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = Result.class),
                    examples = {
                        @ExampleObject(
                            name = "成功示例",
                            summary = "扫码登录成功返回",
                            value = "{\"success\":true,\"code\":200,\"message\":\"登录成功\",\"data\":{\"token\":\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...\",\"user\":{\"id\":\"1\",\"nickname\":\"微信用户\",\"avatarUrl\":\"https://...\",\"openid\":\"oXXXX\",\"viewMode\":\"buy\"}}}"
                        )
                    }
                )
            ),
            @ApiResponse(
                responseCode = "400",
                description = "登录失败 - 参数错误或微信接口调用失败",
                content = @Content(
                    mediaType = "application/json",
                    examples = {
                        @ExampleObject(
                            name = "code无效",
                            summary = "微信code无效或已过期",
                            value = "{\"success\":false,\"code\":4022,\"message\":\"微信登录code无效或已过期\",\"data\":null}"
                        ),
                        @ExampleObject(
                            name = "微信API错误",
                            summary = "微信接口调用失败",
                            value = "{\"success\":false,\"code\":4024,\"message\":\"微信接口调用失败\",\"data\":null}"
                        )
                    }
                )
            ),
            @ApiResponse(
                responseCode = "429",
                description = "请求过于频繁 - 触发限流保护",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "限流示例",
                        summary = "触发频率限制",
                        value = "{\"success\":false,\"code\":4291,\"message\":\"请求过于频繁，请稍后再试\",\"data\":null}"
                    )
                )
            )
    })
    public Result<WxLoginResponse> webWxLogin(@Valid @RequestBody WxLoginRequest request) {
        try {
            log.info("微信网站应用扫码登录请求: {}", request);
            WxLoginResponse response = wxAuthService.webWxLogin(request);
            enrichUserViewMode(response);
            return Result.success(200, "登录成功", response);
        } catch (Exception e) {
            log.error("微信网站应用扫码登录失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 扫码登录 token 签发（租户后端）
     * 前端从微信回调中拿到 openid + userId 后，调用此接口换取本站 JWT
     */
    @PostMapping("/scanLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(summary = "扫码登录签发token", description = "根据openid和userId签发本站JWT token，用于多域名微信扫码登录场景")
    public Result<WxLoginResponse> scanLogin(@Valid @RequestBody ScanLoginSimpleRequest request) {
        try {
            // 1. 查找本地用户
            User user = userMapper.selectById(request.getUserId());
            if (user == null) {
                return Result.error(404, "用户不存在");
            }

            // 2. 校验 openid 匹配
            if (!request.getOpenid().equals(user.getOpenid())) {
                return Result.error(400, "openid与用户不匹配");
            }

            // 3. 生成 JWT
            String token = jwtUtil.generateToken(user.getOpenid(), user.getId().toString());
            withdrawalInstructionsService.clearLoginShown(user.getId());

            // 4. 构建响应
            WxLoginResponse response = new WxLoginResponse();
            response.setToken(token);
            response.setUser(buildUserProfile(user));

            // 附带用户视图偏好
            enrichUserViewMode(response);

            return Result.success(200, "登录成功", response);

        } catch (Exception e) {
            log.error("扫码登录签发token失败", e);
            return Result.error(500, "登录失败: " + e.getMessage());
        }
    }

    /**
     * Token验证
     *
     * @param request HTTP请求
     * @return 验证结果
     */
    @PostMapping("/validateToken")
    @Operation(
        summary = "Token有效性验证", 
        description = "验证当前Token是否有效，从 Authorization: Bearer {token} header 中获取token"
    )
    @ApiResponses(value = {
            @ApiResponse(
                responseCode = "200", 
                description = "Token有效",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "有效token",
                        value = "{\"success\":true,\"code\":200,\"message\":\"token有效\",\"data\":null}"
                    )
                )
            ),
            @ApiResponse(
                responseCode = "401", 
                description = "Token无效、过期或缺失",
                content = @Content(
                    mediaType = "application/json",
                    examples = {
                        @ExampleObject(
                            name = "Token缺失",
                            summary = "未提供Token",
                            value = "{\"success\":false,\"code\":4011,\"message\":\"Token不能为空\",\"data\":null}"
                        ),
                        @ExampleObject(
                            name = "Token无效",
                            summary = "Token无效或已过期",
                            value = "{\"success\":false,\"code\":4012,\"message\":\"Token无效或已过期\",\"data\":null}"
                        )
                    }
                )
            )
    })
    public Result<Object> validateToken(HttpServletRequest request) {
        try {
            String token = extractToken(request);
            if (token == null) {
                return Result.error(401, "Token不能为空");
            }

            boolean isValid = wxAuthService.validateToken(token);
            if (isValid) {
                return Result.success(200, "token有效", null);
            } else {
                return Result.error(401, "token无效或已过期");
            }
        } catch (Exception e) {
            log.error("Token验证失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 刷新Token
     *
     * @param request HTTP请求
     * @return 新的token
     */
    @PostMapping("/refreshToken")
    @Operation(
        summary = "刷新Token", 
        description = "使用当前有效的Token获取新的Token，从 Authorization: Bearer {token} 中获取旧token并返回新token"
    )
    @ApiResponses(value = {
            @ApiResponse(
                responseCode = "200", 
                description = "刷新成功",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "刷新成功",
                        value = "{\"success\":true,\"code\":200,\"message\":\"刷新成功\",\"data\":\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...\"}"
                    )
                )
            ),
            @ApiResponse(
                responseCode = "401", 
                description = "未登录/Token为空",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "Token缺失",
                        value = "{\"success\":false,\"code\":4011,\"message\":\"Token不能为空\",\"data\":null}"
                    )
                )
            ),
            @ApiResponse(
                responseCode = "400", 
                description = "刷新失败 - Token无效或已过期",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "刷新失败",
                        value = "{\"success\":false,\"code\":4012,\"message\":\"Token刷新失败: Token无效\",\"data\":null}"
                    )
                )
            )
    })
    public Result<Object> refreshToken(HttpServletRequest request) {
        try {
            String token = extractToken(request);
            if (token == null) {
                return Result.error(401, "Token不能为空");
            }

            String newToken = wxAuthService.refreshToken(token);
            return Result.success(200, "刷新成功", newToken);
        } catch (Exception e) {
            log.error("Token刷新失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 从请求头中提取token
     *
     * @param request HTTP请求
     * @return token
     */
    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    /**
     * 登出：将当前token加入黑名单（若已启用黑名单开关）
     */
    @PostMapping("/logout")
    @Operation(
        summary = "用户登出", 
        description = "将当前Token加入黑名单（若启用黑名单功能），使其失效。未启用黑名单时仍返回成功。"
    )
    @ApiResponses(value = {
            @ApiResponse(
                responseCode = "200", 
                description = "登出成功",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "登出成功",
                        value = "{\"success\":true,\"code\":200,\"message\":\"成功\",\"data\":true}"
                    )
                )
            ),
            @ApiResponse(
                responseCode = "401", 
                description = "未登录/Token为空",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "Token缺失",
                        value = "{\"success\":false,\"code\":4011,\"message\":\"Token不能为空\",\"data\":null}"
                    )
                )
            )
    })
    public Result<Object> logout(HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null) {
            return Result.error(401, "Token不能为空");
        }
        // 1. 获取当前用户ID
        Long userId = getUserIdFromRequest(request);

        // 2. 将token加入黑名单
        TokenBlacklistService blacklist = tokenBlacklistServiceProvider.getIfAvailable();
        if (blacklist != null) {
            blacklist.blacklist(token, 24 * 3600);
        }
        // 3. 清理用户在线状态（推荐使用forceUserOffline）
        userOnlineStatusService.updateUserStatusToOffline(userId, null);

        log.info("用户退出登录成功: userId={},", userId);
        return Result.success(true);
    }


    /**
     * 从请求中获取用户ID
     */
    private Long getUserIdFromRequest(HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null) {
            throw new RuntimeException("未登录");
        }
        return Long.valueOf(jwtUtil.getUserIdFromToken(token));
    }

    /**
     * 账号密码登录（管理后台）
     */
    @PostMapping("/adminLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(
            summary = "账号密码登录（管理后台）",
            description = "通过用户名/手机号/邮箱和密码完成管理员登录，返回JWT token和用户信息。"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "登录成功",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Result.class),
                            examples = {
                                    @ExampleObject(
                                            name = "成功示例",
                                            summary = "登录成功返回",
                                            value = "{\"success\":true,\"code\":200,\"message\":\"登录成功\",\"data\":{\"token\":\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...\",\"user\":{\"id\":\"1\",\"nickname\":\"测试用户\",\"avatarUrl\":\"https://...\",\"phone\":\"13800138000\",\"viewMode\":\"buy\"}}}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "登录失败 - 参数错误或账号密码不正确",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "账号密码错误",
                                            summary = "账号或密码不正确",
                                            value = "{\"success\":false,\"code\":4001,\"message\":\"账号或密码错误\",\"data\":null}"
                                    ),
                                    @ExampleObject(
                                            name = "账号不存在",
                                            summary = "账号不存在",
                                            value = "{\"success\":false,\"code\":4002,\"message\":\"账号不存在\",\"data\":null}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "请求过于频繁 - 触发限流保护",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "限流示例",
                                    summary = "触发频率限制",
                                    value = "{\"success\":false,\"code\":4291,\"message\":\"请求过于频繁，请稍后再试\",\"data\":null}"
                            )
                    )
            )
    })
    public Result<WxLoginResponse> accountLogin(@Valid @RequestBody AccountLoginRequest request) {
        try {
            log.info("账号密码登录请求，账号: {}", request.getAccount());

            // 调用Service进行登录验证
            WxLoginResponse response = wxAuthService.accountLogin(request);

            // 附带用户视图偏好
            enrichUserViewMode(response);

            return Result.success(200, "登录成功", response);

        } catch (IllegalArgumentException e) {
            log.warn("账号密码登录失败: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("账号密码登录异常", e);
            return Result.error(ErrorCode.SYSTEM_ERROR.code(),"系统异常，请稍后重试");
        }
    }

    /**
     * 账号密码登录（小程序用户）
     */
    @PostMapping("/login")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(
            summary = "账号密码登录（小程序用户）",
            description = "通过用户名/手机号/邮箱和密码完成用户登录，返回JWT token和用户信息。"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "登录成功",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Result.class),
                            examples = {
                                    @ExampleObject(
                                            name = "成功示例",
                                            summary = "登录成功返回",
                                            value = "{\"success\":true,\"code\":200,\"message\":\"登录成功\",\"data\":{\"token\":\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...\",\"user\":{\"id\":\"1\",\"nickname\":\"测试用户\",\"avatarUrl\":\"https://...\",\"phone\":\"13800138000\",\"viewMode\":\"buy\"}}}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "登录失败 - 参数错误或账号密码不正确",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "账号密码错误",
                                            summary = "账号或密码不正确",
                                            value = "{\"success\":false,\"code\":4001,\"message\":\"账号或密码错误\",\"data\":null}"
                                    ),
                                    @ExampleObject(
                                            name = "账号不存在",
                                            summary = "账号不存在",
                                            value = "{\"success\":false,\"code\":4002,\"message\":\"账号不存在\",\"data\":null}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "请求过于频繁 - 触发限流保护",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "限流示例",
                                    summary = "触发频率限制",
                                    value = "{\"success\":false,\"code\":4291,\"message\":\"请求过于频繁，请稍后再试\",\"data\":null}"
                            )
                    )
            )
    })
    public Result<WxLoginResponse> userLogin(@Valid @RequestBody AccountLoginRequest request) {
        try {
            log.info("小程序用户账号密码登录请求，账号: {}", request.getAccount());

            // 调用Service进行登录验证（复用同一个service方法）
            WxLoginResponse response = wxAuthService.accountLogin(request);

            // 附带用户视图偏好
            enrichUserViewMode(response);

            return Result.success(200, "登录成功", response);

        } catch (BusinessException e) {
            // 业务异常：账号不存在、密码错误等
            log.warn("小程序用户账号密码登录失败: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (IllegalArgumentException e) {
            // 参数异常
            log.warn("小程序用户账号密码登录参数错误: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            // 系统异常
            log.error("小程序用户账号密码登录异常", e);
            return Result.error(ErrorCode.SYSTEM_ERROR.code(),"系统异常，请稍后重试");
        }
    }

    /**
     * 发送短信验证码
     */
    @PostMapping("/sendSmsCode")
    @RateLimit(permitsPerSecond = 1, burst = 3)
    @Operation(summary = "发送短信验证码", description = "发送登录/注册用的短信验证码")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "发送成功"),
            @ApiResponse(responseCode = "400", description = "参数错误或发送失败"),
            @ApiResponse(responseCode = "429", description = "请求过于频繁")
    })
    public Result<Boolean> sendSmsCode(@Valid @RequestBody PhoneSmsRequest request) {
        try {
            boolean success = smsService.sendVerifyCode(request.getPhone(), "LOGIN");
            return success ? Result.success(true) : Result.error("验证码发送失败");
        } catch (Exception e) {
            log.error("发送短信验证码失败", e);
            return Result.error(e.getMessage());
        }
    }
    /**
     * 微信手机号快捷登录（通过微信开放能力获取的手机号）
     */
    @PostMapping("/wxPhoneQuickLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(
            summary = "微信手机号快捷登录",
            description = "通过微信开放能力获取的加密手机号数据进行登录，支持新用户自动注册"
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "登录成功",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Result.class),
                            examples = @ExampleObject(
                                    name = "成功示例",
                                    value = "{\"success\":true,\"code\":200,\"message\":\"登录成功\",\"data\":{\"token\":\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...\",\"user\":{\"id\":\"1\",\"nickname\":\"微信用户\",\"avatarUrl\":\"https://...\",\"phone\":\"13800138000\",\"viewMode\":\"buy\"}}}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "登录失败 - 参数错误或解密失败",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "解密失败",
                                            value = "{\"success\":false,\"code\":4001,\"message\":\"手机号解密失败\",\"data\":null}"
                                    ),
                                    @ExampleObject(
                                            name = "参数缺失",
                                            value = "{\"success\":false,\"code\":4002,\"message\":\"code或encryptedData不能为空\",\"data\":null}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "请求过于频繁",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = "{\"success\":false,\"code\":4291,\"message\":\"请求过于频繁，请稍后再试\",\"data\":null}"
                            )
                    )
            )
    })
    public Result<WxLoginResponse> wxPhoneQuickLogin(@Valid @RequestBody WxPhoneLoginRequest request) {
        try {
            log.info("微信手机号快捷登录请求: {}", request.getCode());

            WxLoginResponse response = wxAuthService.wxPhoneQuickLogin(
                    request.getCode(),
                    request.getEncryptedData(),
                    request.getIv()
            );

            // 附带用户视图偏好
            enrichUserViewMode(response);

            return Result.success(200, "登录成功", response);
        } catch (Exception e) {
            log.error("微信手机号快捷登录失败", e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 手机号快捷登录（验证码登录）
     */
    @PostMapping("/phoneQuickLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(summary = "手机号快捷登录", description = "通过手机号和短信验证码登录")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "登录成功"),
            @ApiResponse(responseCode = "400", description = "参数错误或验证码错误"),
            @ApiResponse(responseCode = "429", description = "请求过于频繁")
    })
    public Result<WxLoginResponse> phoneQuickLogin(@Valid @RequestBody PhoneQuickLoginRequest request) {
        try {
            WxLoginResponse response = wxAuthService.phoneQuickLogin(request.getPhone(),request.getSmsCode());

            // 附带用户视图偏好
            enrichUserViewMode(response);

            return Result.success(200, "登录成功", response);
        } catch (Exception e) {
            log.error("手机号快捷登录失败", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 极光一键登录
     */
    @PostMapping("/jiguangLogin")
    @RateLimit(permitsPerSecond = 2, burst = 5)
    @Operation(
        summary = "极光一键登录",
        description = "通过极光认证服务实现本机号码一键登录，需要在移动数据网络环境下使用"
    )
    @ApiResponses(value = {
            @ApiResponse(
                responseCode = "200",
                description = "登录成功",
                content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = Result.class),
                    examples = @ExampleObject(
                        name = "成功示例",
                        summary = "一键登录成功",
                        value = "{\"success\":true,\"code\":200,\"message\":\"登录成功\",\"data\":{\"token\":\"eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...\",\"user\":{\"userId\":123,\"phone\":\"13800138000\",\"nickname\":\"用户_8000\",\"avatarUrl\":null,\"avatarName\":null},\"isNewUser\":false}}"
                    )
                )
            ),
            @ApiResponse(
                responseCode = "400",
                description = "登录失败 - loginToken无效或验证失败",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "验证失败",
                        summary = "loginToken验证失败",
                        value = "{\"success\":false,\"code\":400,\"message\":\"一键登录验证失败：token已过期\",\"data\":null}"
                    )
                )
            ),
            @ApiResponse(
                responseCode = "503",
                description = "服务不可用 - 极光认证服务未启用或配置错误",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        name = "服务未启用",
                        summary = "极光认证服务未配置",
                        value = "{\"success\":false,\"code\":503,\"message\":\"极光一键登录服务暂时不可用，请使用其他登录方式\",\"data\":null}"
                    )
                )
            ),
            @ApiResponse(
                responseCode = "429",
                description = "请求过于频繁",
                content = @Content(
                    mediaType = "application/json",
                    examples = @ExampleObject(
                        value = "{\"success\":false,\"code\":429,\"message\":\"请求过于频繁，请稍后再试\",\"data\":null}"
                    )
                )
            )
    })
    public Result<?> jiguangLogin(@Valid @RequestBody com.example.ht.user.dto.JiguangLoginDTO loginDTO) {
        try {
            // 检查极光认证服务是否可用
            com.example.ht.user.service.JiguangVerificationService jiguangService =
                applicationContext.getBean(com.example.ht.user.service.JiguangVerificationService.class);

            if (!jiguangService.isServiceAvailable()) {
                log.warn("极光认证服务未启用或配置错误");
                return Result.error(503, "极光一键登录服务暂时不可用，请使用其他登录方式");
            }

            // 调用极光一键登录服务
            com.example.ht.user.dto.JiguangLoginResponseDTO response = jiguangService.jiguangLogin(loginDTO);

            log.info("极光一键登录成功，userId: {}, isNewUser: {}",
                response.getUser().getUserId(), response.getIsNewUser());

            return Result.success(200, "登录成功", response);

        } catch (org.springframework.beans.factory.NoSuchBeanDefinitionException e) {
            log.warn("极光认证服务未启用");
            return Result.error(503, "极光一键登录服务暂时不可用，请使用其他登录方式");
        } catch (BusinessException e) {
            log.error("极光一键登录业务异常: {}", e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("极光一键登录系统异常", e);
            return Result.error(500, "登录失败，请重试或使用其他登录方式");
        }
    }

    /**
     * 修改登录密码
     *
     * @param request 修改密码请求
     * @param httpRequest HTTP请求
     * @return 修改结果
     */
//    @PostMapping("/updatePassword")
//    @Operation(summary = "修改登录密码", description = "修改用户登录密码，需要验证当前密码")
//    @ApiResponses(value = {
//        @ApiResponse(responseCode = "200", description = "密码修改成功"),
//        @ApiResponse(responseCode = "400", description = "当前密码错误或新密码不符合要求"),
//        @ApiResponse(responseCode = "401", description = "未登录")
//    })
//    public Result<?> updatePassword(
//            @Valid @RequestBody com.example.ht.user.dto.UpdatePasswordRequest request,
//            HttpServletRequest httpRequest) {
//        try {
//            // 获取当前用户ID
//            String token = httpRequest.getHeader("Authorization");
//            if (token == null || !token.startsWith("Bearer ")) {
//                return Result.error(401, "未登录");
//            }
//            token = token.substring(7);
//            String userIdStr = jwtUtil.getUserIdFromToken(token);
//            if (userIdStr == null) {
//                return Result.error(401, "token无效");
//            }
//            Long userId = Long.valueOf(userIdStr);
//
//            // 验证两次输入的新密码是否一致
//            if (!request.getNewPassword().equals(request.getConfirmPassword())) {
//                return Result.error(400, "两次输入的新密码不一致");
//            }
//
//            // 如果提供了短信验证码，先验证
//            if (request.getSmsCode() != null && !request.getSmsCode().isEmpty()) {
//                if (request.getPhone() == null || request.getPhone().isEmpty()) {
//                    return Result.error(400, "请提供手机号");
//                }
//                boolean smsValid = smsService.verifyCode(request.getPhone(), request.getSmsCode(), "RESET_PWD");
//                if (!smsValid) {
//                    return Result.error(400, "短信验证码错误或已过期");
//                }
//            }
//
//            // 调用服务层修改密码
//            com.example.ht.user.service.UserService userService =
//                applicationContext.getBean(com.example.ht.user.service.UserService.class);
//
//            boolean result = userService.updatePassword(userId, request.getCurrentPassword(), request.getNewPassword());
//
//            if (result) {
//                log.info("[修改密码] 用户 {} 密码修改成功", userId);
//                return Result.success("密码修改成功");
//            } else {
//                return Result.error(500, "密码修改失败");
//            }
//        } catch (com.example.ht.exception.BusinessException e) {
//            log.warn("[修改密码] 业务异常: {}", e.getMessage());
//            return Result.error(400, e.getMessage());
//        } catch (Exception e) {
//            log.error("[修改密码] 系统异常", e);
//            return Result.error(500, "系统错误，请稍后重试");
//        }
//    }

    /**
     * 换绑手机号
     *
     * @param request 换绑手机号请求
     * @param httpRequest HTTP请求
     * @return 换绑结果
     */
//    @PostMapping("/updatePhone")
//    @Operation(summary = "换绑手机号", description = "更换绑定的手机号，需要验证当前手机号和新手机号")
//    @ApiResponses(value = {
//        @ApiResponse(responseCode = "200", description = "手机号更换成功"),
//        @ApiResponse(responseCode = "400", description = "验证码错误或手机号已被使用"),
//        @ApiResponse(responseCode = "401", description = "未登录")
//    })
//    public Result<?> updatePhone(
//            @Valid @RequestBody com.example.ht.user.dto.UpdatePhoneRequest request,
//            HttpServletRequest httpRequest) {
//        try {
//            // 获取当前用户ID
//            String token = httpRequest.getHeader("Authorization");
//            if (token == null || !token.startsWith("Bearer ")) {
//                return Result.error(401, "未登录");
//            }
//            token = token.substring(7);
//            String userIdStr = jwtUtil.getUserIdFromToken(token);
//            if (userIdStr == null) {
//                return Result.error(401, "token无效");
//            }
//            Long userId = Long.valueOf(userIdStr);
//
//            // 获取用户服务
//            com.example.ht.user.service.UserService userService =
//                applicationContext.getBean(com.example.ht.user.service.UserService.class);
//
//            // 验证当前手机号和验证码
//            com.example.ht.user.entity.User currentUser = userService.getById(userId);
//            if (currentUser == null) {
//                return Result.error(404, "用户不存在");
//            }
//
//            if (!request.getCurrentPhone().equals(currentUser.getPhone())) {
//                return Result.error(400, "当前手机号不正确");
//            }
//
//            boolean currentSmsValid = smsService.verifyCode(
//                request.getCurrentPhone(),
//                request.getCurrentSmsCode(),
//                "LOGIN");
//            if (!currentSmsValid) {
//                return Result.error(400, "当前手机号验证码错误或已过期");
//            }
//
//            // 验证新手机号验证码
//            boolean newSmsValid = smsService.verifyCode(
//                request.getNewPhone(),
//                request.getNewSmsCode(),
//                "REGISTER");
//            if (!newSmsValid) {
//                return Result.error(400, "新手机号验证码错误或已过期");
//            }
//
//            // 更新手机号
//            boolean result = userService.updatePhone(userId, request.getNewPhone());
//
//            if (result) {
//                log.info("[换绑手机号] 用户 {} 手机号更换成功", userId);
//                return Result.success("手机号更换成功");
//            } else {
//                return Result.error(500, "手机号更换失败");
//            }
//        } catch (com.example.ht.exception.BusinessException e) {
//            log.warn("[换绑手机号] 业务异常: {}", e.getMessage());
//            return Result.error(400, e.getMessage());
//        } catch (Exception e) {
//            log.error("[换绑手机号] 系统异常", e);
//            return Result.error(500, "系统错误，请稍后重试");
//        }
//    }

    // ============ 私有方法 ============

    private UserProfileDTO buildUserProfile(User user) {
        UserProfileDTO dto = new UserProfileDTO();
        dto.setUserId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setNickname(user.getNickname());
        dto.setEmail(user.getEmail());
        dto.setWxNumber(user.getWxNumber());
        dto.setPhone(user.getPhone());
        dto.setStatus(user.getStatus());
        dto.setCreateTime(user.getCreateTime());
        dto.setUpdateTime(user.getUpdateTime());
        dto.setAvatarName(user.getAvatarName());
        dto.setGender(user.getGender());
        dto.setCountry(user.getCountry());
        dto.setProvince(user.getProvince());
        dto.setCity(user.getCity());
        dto.setIsVip(user.getIsVip());
        dto.setVipExpireTime(user.getVipExpireTime());
        dto.setMemo(user.getMemo());
        dto.setViewMode(user.getViewMode());
        return dto;
    }

    private void enrichUserViewMode(WxLoginResponse response) {
        try {
            if (response != null && response.getUser() != null) {
                Long uid = Long.valueOf(response.getUser().getUserId());
                String viewMode = sysUserPrefService.getViewMode(uid);
                response.getUser().setViewMode(viewMode);
            }
        } catch (Exception e) {
            log.warn("获取用户视图偏好失败", e);
        }
    }
}

