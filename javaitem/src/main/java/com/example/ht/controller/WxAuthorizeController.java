package com.example.ht.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.ht.config.WechatScanLoginVO;
import com.example.ht.common.Result;
import com.example.ht.config.WxOpenConfigDTO;
import com.example.ht.config.WxOpenConfigVO;
import com.example.ht.config.service.WxOpenConfigService;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.WeChatService;
import com.example.ht.util.JwtUtil;
import com.example.ht.util.DiceBearUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 微信开放平台扫码登录控制器（多域名支持）
 * <p>
 * 作为微信 Web 端扫码登录的统一入口，支持多租户域名场景：
 * <ol>
 *   <li>租户站点将用户重定向到 {@code /api/wx/authorize?redirect=租户域名}</li>
 *   <li>本接口验证域名白名单后，302 跳转到微信开放平台扫码页</li>
 *   <li>用户扫码授权后，微信回调 {@code /api/wx/callback}</li>
 *   <li>回调接口换取 openid 并签名，302 跳转回租户域名</li>
 * </ol>
 * </p>
 *
 * @author ht
 * @since 2026-06-03
 */
@Slf4j
@Controller
@RequestMapping("/wx")
@RequiredArgsConstructor
public class WxAuthorizeController {

    private static final String WX_OAUTH_URL = "https://open.weixin.qq.com/connect/qrconnect";
    private static final String WX_ACCESS_TOKEN_URL = "https://api.weixin.qq.com/sns/oauth2/access_token";

    private final com.example.ht.service.WithdrawalInstructionsService withdrawalInstructionsService;
    private final WxOpenConfigService wxOpenConfigService;
    private final UserMapper userMapper;
    private final com.example.ht.user.service.UserRegistrationService registrationService;
    private final JwtUtil jwtUtil;
    private final WeChatService weChatService;
    private final StringRedisTemplate stringRedisTemplate;
    private final DiceBearUtil diceBearUtil;

    /**
     * 获取前端微信扫码登录配置
     * <p>
     * 公开接口，无需登录。仅返回前端扫码流程所需的三个字段：
     * signKey、authEntryUrl、authCallbackUrl。
     * 不暴露 appSecret 等敏感信息。
     * </p>
     *
     * @return 前端微信扫码登录配置
     */
    @ResponseBody
    @GetMapping("/config")
    public WechatScanLoginVO getScanLoginConfig() {
        WxOpenConfigVO vo = wxOpenConfigService.getConfig();
        WxOpenConfigDTO config = vo.getConfig();
        WechatScanLoginVO result = WechatScanLoginVO.from(config);
        log.debug("返回前端扫码登录配置: authEntryUrl={}", result.getAuthEntryUrl());
        return result;
    }

    /**
     * 获取微信小程序 URL Scheme（用于 H5 手机浏览器跳转微信小程序）
     * <p>
     * 公开接口，无需登录。每次请求实时调用微信 API 生成新的 URL Scheme，
     * access_token 由后端 Redis 缓存自动管理。
     * 环境版本（develop / trial / release）由管理端 /admin/urlscheme-config 控制。
     * </p>
     *
     * @param path  可选，小程序页面路径，默认使用配置的 defaultPagePath
     * @param query 可选，页面参数
     * @return urlScheme 字符串，如 weixin://dl/business/?t=xxx
     */
    @ResponseBody
    @GetMapping("/urlScheme")
    public Result<Map<String, String>> getUrlScheme(
            @RequestParam(required = false) String path,
            @RequestParam(required = false) String query) {
        try {
            String openlink = weChatService.generateUrlScheme(path, query);
            if (openlink != null && !openlink.isEmpty()) {
                Map<String, String> data = new HashMap<>();
                data.put("urlScheme", openlink);
                log.info("获取URL Scheme成功，openlink: {}", openlink);
                return Result.success(data);
            } else {
                log.error("获取URL Scheme失败：微信API返回空");
                return Result.error(500, "获取跳转链接失败");
            }
        } catch (Exception e) {
            log.error("获取URL Scheme异常", e);
            return Result.error(500, "获取跳转链接失败");
        }
    }

    /**
     * H5 浏览器轮询登录状态
     * <p>
     * H5 浏览器跳转微信小程序登录后，通过此接口轮询获取登录结果。
     * 小程序端调用 wxLogin 时传入 h5State，后端将 token 缓存到 Redis，
     * 此接口从 Redis 读取并返回。读取成功后立即删除，防止重复消费。
     * </p>
     *
     * @param state H5 端生成的随机标识
     * @return status=ok 时附带 token 和 user；status=pending 表示尚未登录
     */
    @ResponseBody
    @GetMapping("/h5-status")
    public Result<Map<String, Object>> h5Status(@RequestParam String state) {
        try {
            String redisKey = "h5_login:" + state;
            String json = stringRedisTemplate.opsForValue().get(redisKey);

            if (json == null || json.isEmpty()) {
                Map<String, Object> result = new HashMap<>();
                result.put("status", "pending");
                return Result.success(result);
            }

            // 取出后立即删除，防止重复消费
            stringRedisTemplate.delete(redisKey);

            JSONObject cached = JSONUtil.parseObj(json);
            Map<String, Object> result = new HashMap<>();
            result.put("status", "ok");
            result.put("token", cached.getStr("token"));
            result.put("user", cached.get("user"));

            log.info("H5登录状态查询成功，state: {}", state);
            return Result.success(result);

        } catch (Exception e) {
            log.error("H5登录状态查询异常，state: {}", state, e);
            Map<String, Object> result = new HashMap<>();
            result.put("status", "error");
            return Result.error(500, "查询登录状态失败");
        }
    }

    /**
     * 微信扫码登录入口
     * <p>
     * 验证重定向域名是否在允许列表中，通过后 302 跳转到微信开放平台扫码页。
     * </p>
     *
     * @param redirect 租户域名（扫码完成后要回跳的域名）
     * @param response HTTP 响应
     */
    @GetMapping("/authorize")
    public void authorize(@RequestParam String redirect, HttpServletResponse response) throws IOException {
        WxOpenConfigVO vo = wxOpenConfigService.getConfig();
        WxOpenConfigDTO config = vo.getConfig();

        if (config.getEnableScanLogin() == null || !config.getEnableScanLogin()) {
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write("<!DOCTYPE html><html><body><h2>扫码登录功能未启用</h2></body></html>");
            return;
        }

        if (!config.getAllowedRedirectHosts().contains(redirect)) {
            log.warn("非法的重定向域名: {}, 允许列表: {}", redirect, config.getAllowedRedirectHosts());
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write("<!DOCTYPE html><html><body><h2>非法的重定向域名</h2></body></html>");
            return;
        }

        String callbackUrl = config.getCallbackUrl();
        if (StrUtil.isBlank(callbackUrl)) {
            log.error("回调地址未配置");
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write("<!DOCTYPE html><html><body><h2>回调地址未配置</h2></body></html>");
            return;
        }

        String wechatUrl = WX_OAUTH_URL
                + "?appid=" + URLEncoder.encode(config.getAppId(), StandardCharsets.UTF_8.name())
                + "&redirect_uri=" + URLEncoder.encode(callbackUrl, StandardCharsets.UTF_8.name())
                + "&response_type=code"
                + "&scope=snsapi_login"
                + "&state=" + URLEncoder.encode(redirect, StandardCharsets.UTF_8.name())
                + "#wechat_redirect";

        log.info("重定向到微信扫码页: redirect={}, state={}", redirect, redirect);
        response.sendRedirect(wechatUrl);
    }

    /**
     * 微信扫码登录回调
     * <p>
     * 微信开放平台在用户授权后回调此接口，携带 code 和 state（state 中存储了租户域名）。
     * 后端用 code 换取 openid，使用 signKey 签名后，302 跳转回租户域名。
     * </p>
     *
     * @param code     微信返回的授权码
     * @param state    微信透传的 state（即租户域名）
     * @param response HTTP 响应
     */
    @GetMapping("/callback")
    public void callback(@RequestParam String code,
                         @RequestParam(required = false) String state,
                         HttpServletResponse response) throws IOException {
        WxOpenConfigVO vo = wxOpenConfigService.getConfig();
        WxOpenConfigDTO config = vo.getConfig();

        // 1. 用 code 换取 openid
        JSONObject wxResponse;
        try {
            String url = "https://api.weixin.qq.com/sns/oauth2/access_token"
                    + "?appid=" + URLEncoder.encode(config.getAppId(), StandardCharsets.UTF_8.name())
                    + "&secret=" + URLEncoder.encode(config.getAppSecret(), StandardCharsets.UTF_8.name())
                    + "&code=" + URLEncoder.encode(code, StandardCharsets.UTF_8.name())
                    + "&grant_type=authorization_code";

            String respBody = HttpUtil.get(url);
            wxResponse = JSONUtil.parseObj(respBody);

            if (wxResponse.containsKey("errcode") && wxResponse.getInt("errcode") != 0) {
                // 微信原始 errmsg 是英文（如 "invalid appsecret, rid: xxxx"），只写日志，不渲染给 H5 用户。
                // 平台隔离：这里用的是「微信开放平台/网站应用」凭证（wx.open.app-id / app-secret），
                // 与小程序登录（wx.appid / app-secret）、H5 跳小程序（system_config: wechat_pay_config_appid /
                // miniapp_app_secret）分别是三套互不覆盖的配置，报错文案也必须按端给出可操作指引。
                int errcode = wxResponse.getInt("errcode");
                log.error("微信开放平台换取 access_token 失败: errcode={}, body={}", errcode, respBody);
                String tip;
                if (errcode == 40125 || errcode == 40013 || errcode == 40001) {
                    tip = "微信扫码登录暂时不可用（网站应用凭证配置异常），请改用手机号登录；管理员请核对 wx.open.app-id / wx.open.app-secret";
                } else if (errcode == 40029 || errcode == 40163) {
                    tip = "微信授权已过期，请返回上一页重新扫码";
                } else {
                    tip = "微信扫码登录失败，请返回上一页重试或改用手机号登录";
                }
                response.setContentType("text/html;charset=UTF-8");
                response.getWriter().write("<!DOCTYPE html><html><body><h2>" + tip + "</h2></body></html>");
                return;
            }
        } catch (Exception e) {
            log.error("调用微信开放平台接口异常", e);
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write("<!DOCTYPE html><html><body><h2>微信登录服务异常</h2></body></html>");
            return;
        }

        String openid = wxResponse.getStr("openid");
        if (StrUtil.isBlank(openid)) {
            log.error("微信开放平台返回的 openid 为空: {}", wxResponse);
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write("<!DOCTYPE html><html><body><h2>获取 openid 失败</h2></body></html>");
            return;
        }

        // 1.5 拉取 unionid（不同应用 openid 不同，需用 unionid 关联同一用户）
        String unionid = wxResponse.getStr("unionid");
        if (StrUtil.isBlank(unionid)) {
            String accessToken = wxResponse.getStr("access_token");
            try {
                String userinfoUrl = "https://api.weixin.qq.com/sns/userinfo"
                        + "?access_token=" + URLEncoder.encode(accessToken, StandardCharsets.UTF_8.name())
                        + "&openid=" + URLEncoder.encode(openid, StandardCharsets.UTF_8.name());
                String userinfoResp = HttpUtil.get(userinfoUrl);
                JSONObject userinfoJson = JSONUtil.parseObj(userinfoResp);
                if (!userinfoJson.containsKey("errcode") || userinfoJson.getInt("errcode") == 0) {
                    unionid = userinfoJson.getStr("unionid");
                }
            } catch (Exception e) {
                log.warn("拉取 unionid 失败: {}", e.getMessage());
            }
        }

        // 2. 通过 openid + unionid 查找或创建用户，获取 userId 并生成 JWT
        Long userId = findOrCreateUserIdByOpenid(openid, unionid);
        String token = jwtUtil.generateToken(openid, String.valueOf(userId));
            withdrawalInstructionsService.clearLoginShown(userId);
        long timestamp = System.currentTimeMillis() / 1000;

        // 3. 构建待签名参数串并签名（按 key 字典序排序，与前端一致）
        String signKey = config.getSignKey();
        String paramStr = "openId=" + openid
                + "&timestamp=" + timestamp
                + "&token=" + token;

        log.info("签名参数串: {}", paramStr);
        log.info("签名密钥前8位: {}", signKey != null && signKey.length() >= 8 ? signKey.substring(0, 8) : signKey);

        String sign = "";
        if (StrUtil.isNotBlank(signKey)) {
            sign = DigestUtil.md5Hex(paramStr + "&key=" + signKey);
            log.info("生成签名(MD5): {}", sign);
        }

        // 4. 302 跳转到租户域名 /subpages/login/weixinReturn
        if (StrUtil.isBlank(state)) {
            log.warn("state 为空，无法重定向回租户域名");
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write("<!DOCTYPE html><html><body><h2>缺少 state 参数，无法确定回跳域名</h2></body></html>");
            return;
        }

        String redirectUrl = "https://" + state
                + "/subpages/login/weixinReturn"
                + "?openId=" + URLEncoder.encode(openid, StandardCharsets.UTF_8.name())
                + "&token=" + URLEncoder.encode(token, StandardCharsets.UTF_8.name())
                + "&timestamp=" + timestamp;
        if (StrUtil.isNotBlank(sign)) {
            redirectUrl += "&sign=" + URLEncoder.encode(sign, StandardCharsets.UTF_8.name());
        }

        log.info("微信扫码登录成功，重定向到 weixinReturn: openid={}, userId={}, redirect={}", openid, userId, state);
        response.sendRedirect(redirectUrl);
    }

    /**
     * 通过 openid + unionid 查找或创建用户，返回 userId
     * <p>
     * 优先通过 unionid 匹配现有用户（跨应用），其次通过 openid，都未命中才创建新用户。
     * </p>
     */
    private Long findOrCreateUserIdByOpenid(String openid, String unionid) {
        // 1. 优先通过 unionid 查找（跨应用唯一标识，解决网站/小程序 openid 不一致问题）
        if (StrUtil.isNotBlank(unionid)) {
            User user = userMapper.selectByUnionid(unionid);
            if (user != null) {
                log.info("通过 unionid 找到已存在用户: userId={}, oldOpenid={}, newOpenid={}",
                        user.getId(), user.getOpenid(), openid);
                // 如果 openid 变了，更新
                if (!openid.equals(user.getOpenid())) {
                    user.setOpenid(openid);
                    user.setUpdateTime(LocalDateTime.now());
                    userMapper.updateById(user);
                    log.info("更新用户 openid: userId={}, {}", user.getId(), openid);
                }
                return user.getId();
            }
        }

        // 2. 通过 openid 查找
        User user = userMapper.selectByOpenid(openid);
        if (user != null) {
            log.info("通过 openid 找到已存在用户: userId={}", user.getId());
            // 补充 unionid
            if (StrUtil.isNotBlank(unionid) && !unionid.equals(user.getUnionid())) {
                user.setUnionid(unionid);
                user.setUpdateTime(LocalDateTime.now());
                userMapper.updateById(user);
            }
            return user.getId();
        }

        // 3. 创建新用户
        user = new User();
        user.setOpenid(openid);
        user.setUnionid(unionid);
        user.setUsername("wx_" + (openid.length() > 8 ? openid.substring(openid.length() - 8) : openid));
        user.setNickname("微信用户");
        user.setAvatarUrl(diceBearUtil.userAvatar(openid));
        user.setGender(0);
        user.setStatus(1);
        user.setIsVip(0);
        user.setViewMode("buy");
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        user = registrationService.createOrFind(user);
        log.info("创建新微信用户: openid={}, unionid={}, userId={}", openid, unionid, user.getId());
        return user.getId();
    }
}
