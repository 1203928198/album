package com.example.ht.user.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.common.ErrorCode;
import com.example.ht.config.WxConfig;
import com.example.ht.dto.Admin.AccountLoginRequest;
import com.example.ht.dto.WxLoginRequest.WxUserInfo;
import com.example.ht.dto.WxLoginRequest;
import com.example.ht.dto.WxLoginResponse;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.dto.UserProfileDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.WxAuthService;
import com.example.ht.util.JwtUtil;
import com.example.ht.util.DiceBearUtil;

import com.example.ht.sms.service.SmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;


/**
 * 认证服务实现类
 * 职责：处理所有登录认证相关逻辑
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxAuthServiceImpl implements WxAuthService {

    private final com.example.ht.service.WithdrawalInstructionsService withdrawalInstructionsService;
    private final WxConfig wxConfig;
    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final com.example.ht.user.service.UserRegistrationService registrationService;
    private final PasswordEncoder passwordEncoder;
    private final SmsService smsService;
    private final StringRedisTemplate stringRedisTemplate;
    private final DiceBearUtil diceBearUtil;

    // ============ 微信登录相关方法 ============

    @Override
    @Transactional
    public WxLoginResponse wxLogin(WxLoginRequest request) {
        try {
            // 1. 获取微信openid
            if (StrUtil.isBlank(request.getCode())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "微信登录code不能为空");
            }
            JSONObject wxResponse = getWxSessionInfo(request.getCode());
            String openid = wxResponse.getStr("openid");
            String unionid = wxResponse.getStr("unionid");


            if (StrUtil.isBlank(openid)) {
                throw new BusinessException(ErrorCode.WX_LOGIN_FAILED, "获取微信openid失败");
            }

            // 2. 查找或创建用户（静默登录允许自动注册，昵称默认“微信用户”）
            User user = findOrCreateWxUser(openid, unionid, request.getUserInfo(), request.getFxUserId());

            // 3. 生成JWT token
            String token = generateLoginToken(user);

            // 3.5 H5 登录回传：如果带了 h5State，缓存 token 到 Redis
            if (StrUtil.isNotBlank(request.getH5State())) {
                cacheH5LoginResult(request.getH5State(), token, user);
            }

            // 4. 构建响应
            return buildLoginResponse(token, user);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("微信登录异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "微信登录失败");
        }
    }

    @Override
    @Transactional
    public WxLoginResponse appWxLogin(WxLoginRequest request) {
        try {
            String openid = request.getOpenid();
            String unionid = request.getUnionid();

            // 1. 如果没有openid，则尝试通过code换取
            if (StrUtil.isBlank(openid)) {
                if (StrUtil.isBlank(request.getCode())) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "微信登录凭证(code或openid)不能为空");
                }
                log.info("微信APP登录请求: code={}", request.getCode());
                JSONObject wxResponse = getWxAppSessionInfo(request.getCode());
                openid = wxResponse.getStr("openid");
                unionid = wxResponse.getStr("unionid");
            } else {
                log.info("微信APP登录请求: 直接使用openid={}", openid);
            }

            if (StrUtil.isBlank(openid)) {
                throw new BusinessException(ErrorCode.WX_LOGIN_FAILED, "获取微信openid失败");
            }

            // 2. 查找或创建用户
            User user = findOrCreateWxUser(openid, unionid, request.getUserInfo(), request.getFxUserId());

            // 3. 生成JWT token
            String token = generateLoginToken(user);

            // 4. 构建响应
            return buildLoginResponse(token, user);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("微信APP登录异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "微信APP登录失败");
        }
    }

    @Override
    @Transactional
    public WxLoginResponse serviceWxLogin(WxLoginRequest request) {
        try {
            String openid = request.getOpenid();
            String unionid = request.getUnionid();
            WxUserInfo userinfo = request.getUserInfo();

            // 1. 如果没有openid，则尝试通过code换取
            if (StrUtil.isBlank(unionid)) {
                if (StrUtil.isBlank(request.getCode())) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "微信服务号登录凭证(code)不能为空");
                }
                log.info("微信服务号登录请求: code={}", request.getCode());
                JSONObject wxResponse = getWxServiceSessionInfo(request.getCode());
                openid = wxResponse.getStr("openid");
                unionid = wxResponse.getStr("unionid");
                if (wxResponse.containsKey("userInfo")) {
                    JSONObject userinfoObj = (JSONObject) wxResponse.getObj("userInfo");
                    userinfo = new WxUserInfo();
                    userinfo.setNickName(userinfoObj.getStr("nickName"));
                    userinfo.setAvatarUrl(userinfoObj.getStr("avatarUrl"));
                    userinfo.setGender(userinfoObj.getInt("gender"));
                    userinfo.setCountry(userinfoObj.getStr("country"));
                    userinfo.setProvince(userinfoObj.getStr("province"));
                    userinfo.setCity(userinfoObj.getStr("city"));
                }
            } else {
                log.info("微信服务号登录请求: 直接使用unionid={}", unionid);
            }

            if (StrUtil.isBlank(openid)) {
                throw new BusinessException(ErrorCode.WX_LOGIN_FAILED, "获取微信openid失败");
            }

            // 2. 查找或创建用户（服务号登录会把服务号 openid 同步到用户 openid，供 H5 收款码支付）
            User user = findOrCreateWxUser(openid, unionid, userinfo, request.getFxUserId());

            // 3. 生成JWT token
            String token = generateLoginToken(user);

            // 4. 构建响应
            return buildLoginResponse(token, user);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("微信服务号登录异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "微信服务号登录失败");
        }
    }

    @Override
    @Transactional
    public WxLoginResponse webWxLogin(WxLoginRequest request) {
        try {
            if (StrUtil.isBlank(request.getCode())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "微信网站应用登录凭证(code)不能为空");
            }
            log.info("微信网站应用登录请求: code={}", request.getCode());

            // 1. 通过code获取access_token和openid
            JSONObject wxResponse = getWxWebSessionInfo(request.getCode());
            String openid = wxResponse.getStr("openid");
            String unionid = wxResponse.getStr("unionid");

            if (StrUtil.isBlank(openid)) {
                throw new BusinessException(ErrorCode.WX_LOGIN_FAILED, "获取微信openid失败");
            }

            // 2. 查找或创建用户
            User user = findOrCreateWxUser(openid, unionid, request.getUserInfo(), request.getFxUserId());

            // 3. 生成JWT token
            String token = generateLoginToken(user);

            // 4. 构建响应
            return buildLoginResponse(token, user);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("微信网站应用登录异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "微信网站应用登录失败");
        }
    }

    /**
     * 获取微信会话信息
     */
    private JSONObject getWxSessionInfo(String code) {
        String url = UriComponentsBuilder.fromHttpUrl(wxConfig.getLoginUrl())
                .queryParam("appid", wxConfig.getAppid())
                .queryParam("secret", wxConfig.getAppSecret())
                .queryParam("js_code", code)
                .queryParam("grant_type", "authorization_code")
                .toUriString();

        log.info("小程序登录请求微信接口: appid={}, code={}", wxConfig.getAppid(), code);
        String response = HttpUtil.get(url);
        JSONObject jsonResponse = JSONUtil.parseObj(response);

        if (jsonResponse.containsKey("errcode") && jsonResponse.getInt("errcode") != 0) {
            int errcode = jsonResponse.getInt("errcode");
            String errmsg = jsonResponse.getStr("errmsg");
            // 微信原始 errmsg 是英文（如 "invalid appsecret, rid: xxxx"），只写日志，不原样抛给客户端。
            log.error("小程序登录调用微信 jscode2session 失败: errcode={}, errmsg={}, 使用凭证 wx.appid={}",
                    errcode, errmsg, wxConfig.getAppid());
            throw new BusinessException(ErrorCode.WX_LOGIN_FAILED, describeMiniAppAuthError(errcode));
        }

        return jsonResponse;
    }

    /**
     * 把微信小程序登录接口（jscode2session）的错误码翻译成小程序端可直接展示的中文提示。
     * <p>
     * 平台隔离说明：小程序登录用的是 yml 的 {@code wx.appid} / {@code wx.app-secret}（见
     * {@link #getWxSessionInfo(String)}），与 H5 扫码登录用的 URL Scheme 凭证
     * （{@code system_config.wechat_pay_config_appid} + {@code miniapp_app_secret}，见
     * {@code UrlSchemeConfigServiceImpl}）是<b>两套独立配置</b>，互不覆盖。两套配置只要有一处
     * appid 与 appsecret 不配对，微信就会返回 40125 invalid appsecret，此时客户端拿到的不应是
     * 微信的英文原文。
     * </p>
     *
     * @param errcode 微信返回的 errcode
     * @return 面向用户的中文提示
     */
    private String describeMiniAppAuthError(int errcode) {
        switch (errcode) {
            // 40125 invalid appsecret / 40013 invalid appid / 40001 invalid credential：
            // 都属于「服务器端小程序凭证配置不配对」，用户重试无用，需要运维改配置。
            case 40125:
            case 40013:
            case 40001:
                return "微信登录暂时不可用（小程序凭证配置异常），请稍后重试或联系客服";
            // 40029 invalid code / 40163 code been used：授权码过期或已使用，用户重试即可。
            case 40029:
            case 40163:
                return "微信授权已过期，请重新点击微信登录";
            case 45011:
                return "操作过于频繁，请稍后再试";
            default:
                return "微信登录失败，请稍后重试";
        }
    }

    /**
     * 获取微信APP登录会话信息
     */
    private JSONObject getWxAppSessionInfo(String code) {
        // APP登录使用 sns/oauth2/access_token 接口
        String url = UriComponentsBuilder.fromHttpUrl("https://api.weixin.qq.com/sns/oauth2/access_token")
                .queryParam("appid", wxConfig.getAppAppid())
                .queryParam("secret", wxConfig.getAppAppSecret())
                .queryParam("code", code)
                .queryParam("grant_type", "authorization_code")
                .toUriString();

        log.info("APP登录请求微信接口: appid={}, code={}", wxConfig.getAppAppid(), code);
        String response = HttpUtil.get(url);
        JSONObject jsonResponse = JSONUtil.parseObj(response);

        if (jsonResponse.containsKey("errcode") && jsonResponse.getInt("errcode") != 0) {
            log.error("微信APP登录失败: {}", response);
            throw new BusinessException(ErrorCode.WX_LOGIN_FAILED,
                    "微信APP登录失败: " + jsonResponse.getStr("errmsg"));
        }

        return jsonResponse;
    }

    /**
     * 获取微信服务号登录会话信息
     */
    private JSONObject getWxServiceSessionInfo(String code) {
        // 服务号登录使用 sns/oauth2/access_token 接口
        String url = UriComponentsBuilder.fromHttpUrl("https://api.weixin.qq.com/sns/oauth2/access_token")
                .queryParam("appid", wxConfig.getServiceAppid())
                .queryParam("secret", wxConfig.getServiceAppSecret())
                .queryParam("code", code)
                .queryParam("grant_type", "authorization_code")
                .toUriString();

        log.info("服务号登录请求微信接口: appid={}, code={}", wxConfig.getServiceAppid(), code);
        log.info("服务号登录请求微信接口: {}", url);
        String response = HttpUtil.get(url);
        JSONObject jsonResponse = JSONUtil.parseObj(response);

        if (jsonResponse.containsKey("errcode") && jsonResponse.getInt("errcode") != 0) {
            log.error("微信服务号登录失败: {}", response);
            throw new BusinessException(ErrorCode.WX_LOGIN_FAILED,
                    "微信服务号登录失败: " + jsonResponse.getStr("errmsg"));
        }

        // 有 unionid 时 从 https://api.weixin.qq.com/sns/userinfo 获取获取用户信息
        if (jsonResponse.containsKey("unionid") && StrUtil.isNotBlank(jsonResponse.getStr("unionid"))) {
            String accessToken = jsonResponse.getStr("access_token");
            String openid = jsonResponse.getStr("openid");
            String url2 = UriComponentsBuilder.fromHttpUrl("https://api.weixin.qq.com/sns/userinfo")
                    .queryParam("access_token", accessToken)
                    .queryParam("openid", openid)
                    .toUriString();
            log.info("服务号拉取用户信息请求微信接口: access_token={}, openid={}", accessToken, openid);
            log.info("服务号拉取用户信息请求微信接口: {}", url2);
            String response2 = HttpUtil.get(url2);
            JSONObject jsonResponse2 = JSONUtil.parseObj(response2);

            if (jsonResponse2.containsKey("errcode") && jsonResponse2.getInt("errcode") != 0) {
                log.error("微信服务号拉取用户信息失败: {}", response2);
                throw new BusinessException(ErrorCode.WX_LOGIN_FAILED,
                        "微信服务号拉取用户信息失败: " + jsonResponse2.getStr("errmsg"));
            }

            // 生成 用户信息 WxLoginRequest.WxUserInfo
            WxLoginRequest.WxUserInfo wxUserInfo = new WxLoginRequest.WxUserInfo();
            wxUserInfo.setNickName(jsonResponse2.getStr("nickname"));
            wxUserInfo.setAvatarUrl(jsonResponse2.getStr("headimgurl"));
            wxUserInfo.setGender(jsonResponse2.getInt("sex"));
            wxUserInfo.setCountry(jsonResponse2.getStr("country"));
            wxUserInfo.setProvince(jsonResponse2.getStr("province"));
            wxUserInfo.setCity(jsonResponse2.getStr("city"));
            jsonResponse.set("userInfo", wxUserInfo);
        }

        return jsonResponse;
    }

    /**
     * 获取微信网站应用扫码登录会话信息
     */
    private JSONObject getWxWebSessionInfo(String code) {
        String url = UriComponentsBuilder.fromHttpUrl("https://api.weixin.qq.com/sns/oauth2/access_token")
                .queryParam("appid", wxConfig.getWebAppid())
                .queryParam("secret", wxConfig.getWebAppSecret())
                .queryParam("code", code)
                .queryParam("grant_type", "authorization_code")
                .toUriString();

        log.info("网站应用登录请求微信接口: appid={}, code={}", wxConfig.getWebAppid(), code);
        String response = HttpUtil.get(url);
        JSONObject jsonResponse = JSONUtil.parseObj(response);

        if (jsonResponse.containsKey("errcode") && jsonResponse.getInt("errcode") != 0) {
            log.error("微信网站应用登录失败: {}", response);
            throw new BusinessException(ErrorCode.WX_LOGIN_FAILED,
                    "微信网站应用登录失败: " + jsonResponse.getStr("errmsg"));
        }

        // 无 unionid 时通过 userinfo 接口拉取
        if (!jsonResponse.containsKey("unionid") || StrUtil.isBlank(jsonResponse.getStr("unionid"))) {
            String accessToken = jsonResponse.getStr("access_token");
            String openid = jsonResponse.getStr("openid");
            String url2 = UriComponentsBuilder.fromHttpUrl("https://api.weixin.qq.com/sns/userinfo")
                    .queryParam("access_token", accessToken)
                    .queryParam("openid", openid)
                    .toUriString();
            log.info("网站应用拉取用户信息请求微信接口: access_token={}, openid={}", accessToken, openid);
            String response2 = HttpUtil.get(url2);
            JSONObject jsonResponse2 = JSONUtil.parseObj(response2);

            if (jsonResponse2.containsKey("errcode") && jsonResponse2.getInt("errcode") != 0) {
                log.error("微信网站应用拉取用户信息失败: {}", response2);
                throw new BusinessException(ErrorCode.WX_LOGIN_FAILED,
                        "微信网站应用拉取用户信息失败: " + jsonResponse2.getStr("errmsg"));
            }

            if (jsonResponse2.containsKey("unionid") && StrUtil.isNotBlank(jsonResponse2.getStr("unionid"))) {
                jsonResponse.set("unionid", jsonResponse2.getStr("unionid"));
            }
        }

        return jsonResponse;
    }

    /**
     * 查找或创建微信用户
     */
    private User findOrCreateWxUser(String openid, String unionid, WxLoginRequest.WxUserInfo userInfo, Integer FxUserId) {
        log.info("微信登录查找用户开始: openid={}, unionid={}", openid, unionid);
        User user = null;

        // 1. 优先通过 unionid 查找（跨应用唯一标识）
        if (StrUtil.isNotBlank(unionid)) {
            user = userMapper.selectByUnionid(unionid);
            if (user != null) {
                log.info("【匹配成功】通过 unionid 找到用户: userId={}, nickname={}, 原openid={}", 
                        user.getId(), user.getNickname(), user.getOpenid());
            }
        }

        // 2. 如果没有 unionid 或没找到，再通过 openid 查找（兼容旧数据）
        if (user == null && StrUtil.isNotBlank(openid)) {
            user = userMapper.selectByOpenid(openid);
            if (user != null) {
                log.info("【匹配成功】通过 openid 找到用户: userId={}, nickname={}, 原unionid={}", 
                        user.getId(), user.getNickname(), user.getUnionid());
            }
        }

        if (user == null) {
            log.info("【未匹配】未找到现有用户，准备创建新账号");
            user = createWxUser(openid, unionid, userInfo, FxUserId);
        } else {
            // 4. 找到了现有用户，同步更新关联信息
            boolean needsUpdate = false;

            // 无论之前是否有 unionid，只要微信返回了且不一致，就更新为最新的（处理旧数据重置）
            if (StrUtil.isNotBlank(unionid) && !unionid.equals(user.getUnionid())) {
                log.info("同步更新用户 unionid: userId={}, oldUnionid={}, newUnionid={}", 
                        user.getId(), user.getUnionid(), unionid);
                user.setUnionid(unionid);
                needsUpdate = true;
            }

            // 更新 openid（确保当前端的后续登录能匹配；收款码 H5 依赖服务号 openid）
            if (StrUtil.isNotBlank(openid) && !openid.equals(user.getOpenid())) {
                log.info("同步更新用户 openid: userId={}, oldOpenid={}, newOpenid={}",
                        user.getId(), user.getOpenid(), openid);
                user.setOpenid(openid);
                needsUpdate = true;
            }

            if (needsUpdate) {
                user.setUpdateTime(LocalDateTime.now());
                userMapper.updateById(user);
            }
        }
        return user;
    }

    /**
     * 创建微信用户
     */
    private User createWxUser(String openid, String unionid, WxLoginRequest.WxUserInfo userInfo,Integer FxUserId) {
        User user = new User();
        user.setOpenid(openid);
        user.setUnionid(unionid);
        user.setUsername(generateUniqueWxUsername(openid));
        user.setNickname(userInfo != null ? userInfo.getNickName() : "微信用户");
        // 生成 DiceBear 头像（用 userId 作为种子，头像永久不变）
        user.setAvatarUrl(diceBearUtil.userAvatar(openid));
        user.setGender(userInfo != null ? userInfo.getGender() : 0);
        user.setCountry(userInfo != null ? userInfo.getCountry() : "");
        user.setProvince(userInfo != null ? userInfo.getProvince() : "");
        user.setCity(userInfo != null ? userInfo.getCity() : "");
        user.setStatus(1);
        user.setIsVip(0);
        user.setViewMode("buy");
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        user.setSuperiorUserId(FxUserId);


        user = registrationService.createOrFind(user);
        log.info("创建新微信用户: openid={}, userId={}, avatarUrl={}", openid, user.getId(), user.getAvatarUrl());
        return user;
    }

    /**
     * 更新微信用户信息
     */
    private User updateWxUserInfo(User user, WxLoginRequest.WxUserInfo userInfo) {
        if (userInfo == null) {
            return user;
        }

        boolean needsUpdate = false;


        if (userInfo.getGender() != null && !userInfo.getGender().equals(user.getGender())) {
            user.setGender(userInfo.getGender());
            needsUpdate = true;
        }

        if (needsUpdate) {
            user.setUpdateTime(LocalDateTime.now());
            userMapper.updateById(user);
            log.info("更新微信用户信息: userId={}", user.getId());
        }

        return user;
    }

    // ============ 账号密码登录相关方法 ============

    @Override
    @Transactional
    public WxLoginResponse accountLogin(AccountLoginRequest request) {
        try {
            // 1. 参数校验
            validateAccountLoginRequest(request);

            // 2. 查找用户
            User user = findUserByAccount(request.getAccount());
            if (user == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND, "账号不存在");
            }

            // 3. 验证密码 - 添加详细日志
            user = userMapper.selectForPasswordLogin(user.getId());
            if (user == null) throw new BusinessException(400, "账号状态已变化，请重试");
            log.info("开始验证密码，用户ID: {}", user.getId());
            if (!validatePassword(request.getPassword(), user.getPassword())) {
                log.warn("密码验证失败，用户ID: {}", user.getId());
                throw new BusinessException(ErrorCode.BAD_REQUEST, "密码错误");
            }

            // 4. 检查用户状态
            checkUserStatus(user);

            // 5. 生成token并返回
            // 管理端登录时效为永久：管理员账号（admin/root/administrator）签发 ADMIN 长时效 token，其余用户维持默认时效
            String token = isAdminAccountName(user.getUsername()) || isAdminAccountName(request.getAccount())
                    ? jwtUtil.generateAdminToken(user.getOpenid(), user.getId().toString())
                    : generateUserToken(user);
            withdrawalInstructionsService.clearLoginShown(user.getId());
            return buildLoginResponse(token, user);

        } catch (BusinessException e) {
            // 业务异常直接抛出
            throw e;
        } catch (Exception e) {
            log.error("账号登录系统异常", e);
            // 这里应该抛出业务异常而不是系统异常，避免前端显示系统错误
            throw new BusinessException(ErrorCode.BAD_REQUEST, "登录失败，请检查账号密码");
        }
    }

    /**
     * 是否为后台管理员账号（与 PermissionService 的管理员账号名单保持一致）
     */
    private boolean isAdminAccountName(String name) {
        if (!StringUtils.hasText(name)) {
            return false;
        }
        String lower = name.trim().toLowerCase();
        return "admin".equals(lower) || "root".equals(lower) || "administrator".equals(lower);
    }

    /**
     * 验证账号登录请求参数
     */
    private void validateAccountLoginRequest(AccountLoginRequest request) {
        if (!StringUtils.hasText(request.getAccount())) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "账号不能为空");
        }
        if (!StringUtils.hasText(request.getPassword())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "密码不能为空");
        }
    }

    /**
     * 根据账号查找用户（支持用户名、手机号、邮箱）
     */
    private User findUserByAccount(String account) {
        // 优先按手机号查找
        User user = userMapper.selectByPhone(account);
        if (user != null) {
            return user;
        }

        // 按邮箱查找
        user = userMapper.selectByEmail(account);
        if (user != null) {
            return user;
        }

        // 按用户名查找
        return userMapper.selectByUsername(account);
    }

    // ============ 手机号快捷登录相关方法 ============
    @Override
    @Transactional
    public WxLoginResponse phoneQuickLogin(String phone, String smsCode) {
        // 1. 参数校验
        if (!StringUtils.hasText(phone)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "手机号不能为空");
        }
        if (!StringUtils.hasText(smsCode)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "验证码不能为空");
        }

        // 2. 验证短信验证码
        boolean valid = smsService.verifyCode(phone, smsCode, "LOGIN");
        if (!valid) {
            throw new BusinessException(ErrorCode.SMS_CODE_ERROR, "验证码错误或已过期");
        }

        // 3. 查找用户
        User user = userMapper.selectByPhone(phone);

        // 4. 已注册用户直接登录，未注册手机号自动创建新用户后登录
        boolean isNewUser = false;
        if (user == null) {
            PhoneRegistration registration = registerPhoneUser(phone);
            user = registration.user;
            isNewUser = registration.created;
        } else {
            // 5. 检查用户状态
            checkUserStatus(user);
        }

        // 6. 生成token并返回
        String token = generateLoginToken(user);
        WxLoginResponse response = buildLoginResponse(token, user);
        response.setIsNewUser(isNewUser);
        return response;
    }

    /**
     * 注册新手机用户
     */
    private User registerNewUserByPhone(String phone) {
        return registerPhoneUser(phone).user;
    }

    private PhoneRegistration registerPhoneUser(String phone) {
        User user = new User();
        user.setPhone(phone);
        user.setUsername(generateUniquePhoneUsername(phone));
        user.setNickname("用户_" + phone.substring(7));
        user.setAvatarUrl(diceBearUtil.userAvatar(phone));
        user.setPassword(passwordEncoder.encode(generateRandomInitialPassword()));
        user.setStatus(1);
        user.setIsVip(0);
        user.setViewMode("buy");
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());

        User registered = registrationService.createOrFind(user);
        // createOrFind 插入成功返回传入实例；并发复用账号时返回已有实例。
        // 使用现有注册结果判定，不新增查库，也不把并发命中的老账号当作新账号。
        boolean created = registered == user;
        log.info("手机号注册结果: userId={}, created={}", registered.getId(), created);
        return new PhoneRegistration(registered, created);
    }

    private static final class PhoneRegistration {
        private final User user;
        private final boolean created;

        private PhoneRegistration(User user, boolean created) {
            this.user = user;
            this.created = created;
        }
    }

    private String generateRandomInitialPassword() {
        return "PHONE_INIT_" + UUID.randomUUID().toString().replace("-", "");
    }

    // ============ 通用方法 ============

    /**
     * H5 登录回传：将 token 和用户信息缓存到 Redis
     * H5 浏览器通过 /wx/h5-status?state=xxx 拉取
     */
    private void cacheH5LoginResult(String h5State, String token, User user) {
        try {
            String redisKey = "h5_login:" + h5State;
            WxLoginResponse response = buildLoginResponse(token, user);
            String json = JSONUtil.toJsonStr(response);
            stringRedisTemplate.opsForValue().set(redisKey, json, 300, TimeUnit.SECONDS);
            log.info("H5登录结果已缓存，state: {}, redisKey: {}", h5State, redisKey);
        } catch (Exception e) {
            log.error("H5登录结果缓存失败，state: {}", h5State, e);
        }
    }

    /**
     * 生成用户token
     */
    private String generateLoginToken(User user) {
        String token = generateUserToken(user);
        withdrawalInstructionsService.clearLoginShown(user.getId());
        return token;
    }

    private String generateUserToken(User user) {
        // 直接使用 JwtUtil 生成，它已经处理了 openid 为空的情况
        return jwtUtil.generateToken(user.getOpenid(), user.getId().toString());
    }

    /**
     * 构建登录响应
     */
    private WxLoginResponse buildLoginResponse(String token, User user) {
        WxLoginResponse response = new WxLoginResponse();
        response.setToken(token);
        response.setUser(convertToUserProfileDTO(user));
        return response;
    }

    /**
     * 转换User实体为UserProfileDTO
     */
    private UserProfileDTO convertToUserProfileDTO(User user) {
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
        dto.setAvatarUrl(user.getAvatarUrl());
        dto.setOpenid(user.getOpenid());
        dto.setUnionid(user.getUnionid());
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

    /**
     * 检查用户状态
     */
    private void checkUserStatus(User user) {
        if (user.getStatus() == 0) {
            throw new BusinessException(ErrorCode.USER_DISABLED, "账号已被禁用");
        }
        if (user.getDeleted() != null && user.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "账号不存在");
        }
    }

    /**
     * 生成微信用户名
     */
    private String generateWxUsername(String openid) {
        String seed = (openid == null ? "" : openid) + UUID.randomUUID().toString().replace("-", "");
        if (seed.length() > 12) {
            seed = seed.substring(seed.length() - 12);
        }
        return "wx_" + seed;
    }

    /**
     * 生成唯一的微信用户名（最多尝试3次避免重复）
     */
    private String generateUniqueWxUsername(String openid) {
        final int MAX_LENGTH = 16;
        int maxRetries = 3;
        for (int i = 0; i < maxRetries; i++) {
            String username = generateWxUsername(openid);
            // 每次重试追加不同的随机后缀
            if (i > 0) {
                String suffix = "_" + (int)(Math.random() * 10000);
                // 截断基础用户名，确保加上后缀后不超过16字符
                int baseMaxLen = MAX_LENGTH - suffix.length();
                if (username.length() > baseMaxLen) {
                    username = username.substring(0, baseMaxLen);
                }
                username = username + suffix;
            }
            // 截断到最大长度
            if (username.length() > MAX_LENGTH) {
                username = username.substring(0, MAX_LENGTH);
            }
            // 检查用户名是否已存在
            User existingUser = userMapper.selectByUsername(username);
            if (existingUser == null) {
                return username;
            }
            log.warn("用户名 {} 已存在，尝试重新生成 (第{}次)", username, i + 1);
        }
        // 3次都失败，用时间戳兜底，确保不超过16字符
        String suffix = "_" + System.currentTimeMillis() % 100000;
        String base = generateWxUsername(openid);
        int baseMaxLen = MAX_LENGTH - suffix.length();
        if (base.length() > baseMaxLen) {
            base = base.substring(0, baseMaxLen);
        }
        String fallback = base + suffix;
        log.warn("3次生成用户名均重复，使用兜底用户名: {}", fallback);
        return fallback;
    }

    /**
     * 生成手机用户名
     */
    private String generatePhoneUsername(String phone) {
        return "p" + phone;
    }

    /**
     * 生成唯一的手机用户名，避免多个手机号尾号相同导致重复。
     */
    private String generateUniquePhoneUsername(String phone) {
        final int maxRetries = 5;
        String base = generatePhoneUsername(phone);
        for (int i = 0; i < maxRetries; i++) {
            String candidate = i == 0 ? base : base + "_" + (1000 + (int) (Math.random() * 9000));
            User existingUser = userMapper.selectByUsername(candidate);
            if (existingUser == null) {
                return candidate;
            }
            log.warn("手机号快捷登录生成的用户名已存在，尝试重试: {}", candidate);
        }
        String fallback = "p_" + phone.substring(phone.length() - 4) + "_" + (System.currentTimeMillis() % 100000);
        log.warn("手机号快捷登录用户名多次重复，使用兜底用户名: {}", fallback);
        return fallback;
    }

    // ============ Token相关方法 ============

    @Override
    public boolean validateToken(String token) {
        try {
            if (StrUtil.isBlank(token)) {
                return false;
            }
            return jwtUtil.validateToken(token);
        } catch (Exception e) {
            log.error("Token验证异常", e);
            return false;
        }
    }

    @Override
    public String refreshToken(String token) {
        try {
            if (StrUtil.isBlank(token)) {
                throw new BusinessException(ErrorCode.TOKEN_MISSING, "Token不能为空");
            }

            // 验证旧token
            if (!jwtUtil.validateToken(token)) {
                throw new BusinessException(ErrorCode.TOKEN_INVALID, "Token无效");
            }

            // 从token中获取用户信息
            String userId = jwtUtil.getUserIdFromToken(token);
            User user = userMapper.selectById(Long.valueOf(userId));
            if (user == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND, "用户不存在");
            }

            // 生成新token
            return generateUserToken(user);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Token刷新异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Token刷新失败");
        }
    }

    @Override
    public boolean validatePassword(String rawPassword, String encodedPassword) {
        boolean result = passwordEncoder.matches(rawPassword, encodedPassword);
        log.info("密码验证结果: {}", result);
        return result;
    }

    @Override
    @Transactional
    public WxLoginResponse wxPhoneQuickLogin(String code, String encryptedData, String iv) {
        try {
            log.info("开始微信手机号快捷登录，code: {}", code);

            // 1. 通过code获取sessionKey（复用现有方法）
            JSONObject wxResponse = getWxSessionInfo(code);
            String sessionKey = wxResponse.getStr("session_key");
            String openid = wxResponse.getStr("openid");

            if (StrUtil.isBlank(sessionKey)) {
                throw new BusinessException(ErrorCode.WX_LOGIN_FAILED, "获取session_key失败");
            }

            // 2. 解密手机号
            String phoneNumber = decryptWxPhoneNumber(encryptedData, sessionKey, iv);
            log.info("解密手机号成功: {}", phoneNumber);

            // 3. 验证手机号格式
            if (!isValidPhoneNumber(phoneNumber)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "手机号格式不正确");
            }

            // 4. 查找或创建用户（优先使用手机号查找）
            User user = userMapper.selectByPhone(phoneNumber);
            if (user == null) {
                log.info("新用户注册，手机号: {}", phoneNumber);
                user = registerNewUserByPhone(phoneNumber);

                // 如果获取到了openid，可以关联到用户
                if (StrUtil.isNotBlank(openid)) {
                    associateWxOpenid(user, openid, wxResponse.getStr("unionid"));
                }
            } else {
                log.info("现有用户登录，用户ID: {}, 手机号: {}", user.getId(), phoneNumber);
                
                // 现有用户登录时，同步更新或重置微信关联信息（openid 和 unionid）
                if (StrUtil.isNotBlank(openid)) {
                    associateWxOpenid(user, openid, wxResponse.getStr("unionid"));
                }
            }

            // 5. 检查用户状态
            checkUserStatus(user);

            // 6. 生成token
            String token = generateLoginToken(user);

            // 7. 构建响应
            WxLoginResponse response = buildLoginResponse(token, user);

            log.info("微信手机号快捷登录成功，用户ID: {}", user.getId());
            return response;

        } catch (BusinessException e) {
            log.warn("微信手机号快捷登录业务异常: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("微信手机号快捷登录系统异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "微信登录系统异常");
        }
    }

    /**
     * 解密微信手机号
     */
    private String decryptWxPhoneNumber(String encryptedData, String sessionKey, String iv) {
        try {
            // Base64解码
            byte[] keyBytes = Base64.getDecoder().decode(sessionKey);
            byte[] ivBytes = Base64.getDecoder().decode(iv);
            byte[] encryptedBytes = Base64.getDecoder().decode(encryptedData);

            // 初始化AES解密器
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS7Padding");
            SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
            IvParameterSpec ivSpec = new IvParameterSpec(ivBytes);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec);

            // 解密
            byte[] decryptedBytes = cipher.doFinal(encryptedBytes);
            String decryptedData = new String(decryptedBytes, StandardCharsets.UTF_8);

            // 解析JSON获取手机号
            JSONObject jsonObject = JSONUtil.parseObj(decryptedData);
            String phoneNumber = jsonObject.getStr("phoneNumber");
            String purePhoneNumber = jsonObject.getStr("purePhoneNumber");
            String countryCode = jsonObject.getStr("countryCode");

            if (StrUtil.isBlank(phoneNumber)) {
                throw new BusinessException(ErrorCode.WX_API_ERROR, "解密后未获取到手机号");
            }

            log.info("解密手机号成功: countryCode={}, purePhoneNumber={}, phoneNumber={}",
                    countryCode, purePhoneNumber, phoneNumber);

            // 返回纯手机号（不带国家码）
            return StrUtil.isNotBlank(purePhoneNumber) ? purePhoneNumber : phoneNumber;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("解密微信手机号失败", e);
            throw new BusinessException(ErrorCode.WX_API_ERROR, "手机号解密失败");
        }
    }

    /**
     * 关联微信openid到用户
     */
    private void associateWxOpenid(User user, String openid, String unionid) {
        try {
            boolean needsUpdate = false;
            
            // 检查 openid 是否变化
            if (StrUtil.isNotBlank(openid) && !openid.equals(user.getOpenid())) {
                user.setOpenid(openid);
                needsUpdate = true;
            }
            
            // 强制同步 unionid
            if (StrUtil.isNotBlank(unionid) && !unionid.equals(user.getUnionid())) {
                user.setUnionid(unionid);
                needsUpdate = true;
            }
            
            if (needsUpdate) {
                user.setUpdateTime(LocalDateTime.now());
                userMapper.updateById(user);
                log.info("用户ID: {} 同步微信关联信息: openid={}, unionid={}", user.getId(), openid, unionid);
            }
        } catch (Exception e) {
            log.warn("关联微信信息失败，用户ID: {}", user.getId(), e);
        }
    }

    /**
     * 验证手机号格式
     */
    private boolean isValidPhoneNumber(String phoneNumber) {
        if (StrUtil.isBlank(phoneNumber)) {
            return false;
        }
        // 简单的手机号格式验证
        return phoneNumber.matches("^1[3-9]\\d{9}$");
    }

    public Long getUserIdFromToken(String token) {
        try {
            if (StrUtil.isBlank(token)) {
                throw new BusinessException(ErrorCode.TOKEN_MISSING, "Token不能为空");
            }

            String userIdStr = jwtUtil.getUserIdFromToken(token);
            if (StrUtil.isBlank(userIdStr)) {
                throw new BusinessException(ErrorCode.TOKEN_INVALID, "Token中未包含用户ID");
            }

            return Long.parseLong(userIdStr);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("从Token获取用户ID异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "获取用户信息失败");
        }
    }
}
