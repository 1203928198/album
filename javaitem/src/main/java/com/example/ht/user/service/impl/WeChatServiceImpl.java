package com.example.ht.user.service.impl;


import com.example.ht.config.UrlSchemeConfigService;
import com.example.ht.config.WeChatMiniAppConfig;
import com.example.ht.config.WxConfig;
import com.example.ht.user.service.WeChatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class WeChatServiceImpl implements WeChatService {

    private final RestTemplate restTemplate;
    private final WeChatMiniAppConfig weChatConfig;
    private final UrlSchemeConfigService urlSchemeConfigService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final WxConfig wxConfig;

    // Redis Key 前缀
    private static final String ACCESS_TOKEN_KEY = "wechat:miniapp:access_token:";
    private static final String URLSCHEME_ACCESS_TOKEN_KEY = "wechat:urlscheme:access_token:";
    private static final String SESSION_KEY_PREFIX = "wechat:session:";

    @Override
    public byte[] generateWxaCodeUnlimited(String scene, String page, Integer width,
                                           Boolean autoColor, Map<String, Object> lineColor) {
        try {
            // 1. 获取Access Token
            String accessToken = getAccessToken();
            if (accessToken == null) {
                log.error("获取微信Access Token失败");
                return null;
            }

            // 2. 构造请求URL
            String url = String.format("https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token=%s", accessToken);

            // 3. 构造请求参数
            Map<String, Object> params = new HashMap<>();
            params.put("scene", scene);
            params.put("page", page != null ? page : weChatConfig.getDefaultPagePath());
            params.put("width", width != null ? width : weChatConfig.getQrCodeWidth());
            params.put("auto_color", autoColor != null ? autoColor : false);
            params.put("is_hyaline", weChatConfig.getIsHyaline());

            // ✅ 添加环境版本参数
            String envVersion = weChatConfig.getEnvVersion();
            if (envVersion != null && !envVersion.isEmpty()) {
                params.put("env_version", envVersion); // develop, trial, release
            }

            if (lineColor != null) {
                params.put("line_color", lineColor);
            }

            // 4. 发送请求
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(params, headers);

            ResponseEntity<byte[]> response = restTemplate.postForEntity(url, request, byte[].class);

            // 5. 处理响应
            if (response.getStatusCode() == HttpStatus.OK) {
                byte[] result = response.getBody();

                // 检查是否是错误JSON（微信API错误时返回JSON）
                if (result != null && result.length > 0) {
                    try {
                        String resultStr = new String(result);
                        if (resultStr.contains("errcode")) {
                            JsonNode errorNode = objectMapper.readTree(resultStr);
                            int errcode = errorNode.get("errcode").asInt();
                            String errmsg = errorNode.get("errmsg").asText();
                            log.error("生成小程序码失败，errcode: {}, errmsg: {}", errcode, errmsg);

                            // 处理特定的错误码
                            if (errcode == 40001) {
                                // access_token无效，清除缓存
                                clearAccessTokenCache();
                            }
                            return null;
                        }
                    } catch (Exception e) {
                        // 不是JSON，说明是图片数据
                        log.info("生成小程序码成功，scene: {}, page: {}, 图片大小: {} bytes",
                                scene, page, result.length);
                        return result;
                    }
                }
                return result;
            } else {
                log.error("HTTP请求失败，状态码: {}", response.getStatusCode());
                return null;
            }

        } catch (Exception e) {
            log.error("生成小程序码异常，scene: {}, page: {}", scene, page, e);
            return null;
        }
    }

    @Override
    public String getAccessToken() {
        String redisKey = ACCESS_TOKEN_KEY + weChatConfig.getAppId();

        try {
            // 1. 从Redis获取缓存的Access Token
            String cachedToken = redisTemplate.opsForValue().get(redisKey);
            if (cachedToken != null) {
                return cachedToken;
            }

            // 2. 从微信API获取新的Access Token
            String url = String.format(
                    "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                    weChatConfig.getAppId(), weChatConfig.getAppSecret()
            );

            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode jsonNode = objectMapper.readTree(response.getBody());

                if (jsonNode.has("access_token")) {
                    String accessToken = jsonNode.get("access_token").asText();
                    int expiresIn = jsonNode.get("expires_in").asInt();

                    // 3. 缓存Access Token，提前5分钟过期
                    int cacheSeconds = Math.max(expiresIn - 300, 60);
                    redisTemplate.opsForValue().set(
                            redisKey,
                            accessToken,
                            cacheSeconds,
                            TimeUnit.SECONDS
                    );

                    log.info("获取微信Access Token成功，有效期: {}秒", expiresIn);
                    return accessToken;
                } else {
                    log.error("获取Access Token失败: {}", jsonNode.toString());
                }
            }
        } catch (Exception e) {
            log.error("获取微信Access Token异常", e);
        }

        return null;
    }

    @Override
    public String generateWxaCodeBase64(String scene, String page) {
        try {
            byte[] qrCodeBytes = generateWxaCodeUnlimited(scene, page, null, false, null);
            if (qrCodeBytes != null) {
                return java.util.Base64.getEncoder().encodeToString(qrCodeBytes);
            }
        } catch (Exception e) {
            log.error("生成base64格式小程序码失败", e);
        }
        return null;
    }

    @Override
    public String getUserPhoneNumber(String code) {
        try {
            String accessToken = getAccessToken();
            if (accessToken == null) {
                return null;
            }

            String url = String.format("https://api.weixin.qq.com/wxa/business/getuserphonenumber?access_token=%s", accessToken);

            Map<String, String> params = new HashMap<>();
            params.put("code", code);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> request = new HttpEntity<>(params, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode jsonNode = objectMapper.readTree(response.getBody());
                int errcode = jsonNode.get("errcode").asInt();
                if (errcode == 0) {
                    JsonNode phoneInfo = jsonNode.get("phone_info");
                    if (phoneInfo != null && phoneInfo.has("phoneNumber")) {
                        return phoneInfo.get("phoneNumber").asText();
                    }
                }
            }
        } catch (Exception e) {
            log.error("获取用户手机号异常", e);
        }
        return null;
    }

    @Override
    public Map<String, Object> getOpenIdByCode(String code) {
        try {
            String url = String.format(
                    "https://api.weixin.qq.com/sns/jscode2session?appid=%s&secret=%s&js_code=%s&grant_type=authorization_code",
                    weChatConfig.getAppId(), weChatConfig.getAppSecret(), code
            );

            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode jsonNode = objectMapper.readTree(response.getBody());

                Map<String, Object> result = new HashMap<>();
                if (jsonNode.has("openid")) {
                    result.put("openid", jsonNode.get("openid").asText());
                }
                if (jsonNode.has("session_key")) {
                    result.put("session_key", jsonNode.get("session_key").asText());
                }
                if (jsonNode.has("unionid")) {
                    result.put("unionid", jsonNode.get("unionid").asText());
                }
                if (jsonNode.has("errcode")) {
                    result.put("errcode", jsonNode.get("errcode").asInt());
                }
                if (jsonNode.has("errmsg")) {
                    result.put("errmsg", jsonNode.get("errmsg").asText());
                }

                return result;
            }
        } catch (Exception e) {
            log.error("获取openid异常", e);
        }
        return null;
    }

    @Override
    public Map<String, Object> getServiceOpenIdByCode(String code) {
        if (!StringUtils.hasText(code)) {
            return null;
        }
        if (wxConfig == null
                || !StringUtils.hasText(wxConfig.getServiceAppid())
                || !StringUtils.hasText(wxConfig.getServiceAppSecret())) {
            log.error("[服务号OAuth] wx.service-appid/secret 未配置，无法换取服务号openid");
            return null;
        }
        try {
            String url = UriComponentsBuilder
                    .fromHttpUrl("https://api.weixin.qq.com/sns/oauth2/access_token")
                    .queryParam("appid", wxConfig.getServiceAppid())
                    .queryParam("secret", wxConfig.getServiceAppSecret())
                    .queryParam("code", code)
                    .queryParam("grant_type", "authorization_code")
                    .toUriString();
            log.info("[服务号OAuth] 换取openid: appid={}, code={}", wxConfig.getServiceAppid(), code);
            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            if (response.getStatusCode() != HttpStatus.OK || response.getBody() == null) {
                log.error("[服务号OAuth] 微信接口无响应");
                return null;
            }
            JsonNode jsonNode = objectMapper.readTree(response.getBody());
            if (jsonNode.has("errcode") && jsonNode.get("errcode").asInt() != 0) {
                log.error("[服务号OAuth] 失败: errcode={}, errmsg={}",
                        jsonNode.path("errcode").asInt(), jsonNode.path("errmsg").asText());
                return null;
            }
            Map<String, Object> result = new HashMap<>();
            if (jsonNode.has("openid")) {
                result.put("openid", jsonNode.get("openid").asText());
            }
            if (jsonNode.has("unionid")) {
                result.put("unionid", jsonNode.get("unionid").asText());
            }
            if (jsonNode.has("access_token")) {
                result.put("access_token", jsonNode.get("access_token").asText());
            }
            return result;
        } catch (Exception e) {
            log.error("[服务号OAuth] 换取openid异常", e);
            return null;
        }
    }

    @Override
    public boolean checkSession(String openId, String sessionKey) {
        try {
            // 可以从Redis中检查session_key是否存在且未过期
            String redisKey = SESSION_KEY_PREFIX + openId;
            String cachedSessionKey = redisTemplate.opsForValue().get(redisKey);
            return cachedSessionKey != null && cachedSessionKey.equals(sessionKey);
        } catch (Exception e) {
            log.error("检查登录态异常", e);
            return false;
        }
    }

    /**
     * 清除Access Token缓存
     */
    @Override
    public void clearAccessTokenCache() {
        String redisKey = ACCESS_TOKEN_KEY + weChatConfig.getAppId();
        redisTemplate.delete(redisKey);
        log.info("已清除Access Token缓存");
    }

    /**
     * 生成小程序 URL Link（可在微信内外打开小程序）
     * 调用微信接口: POST https://api.weixin.qq.com/wxa/generate_urllink
     *
     * @param path  小程序页面路径
     * @param query 页面参数
     * @return URL Link 字符串；失败返回 null
     */
    @Override
    public String generateUrlLink(String path, String query) {
        try {
            String pagePath = path != null ? path : weChatConfig.getDefaultPagePath();
            String pageQuery = query != null ? query : "";
            String envVersion = weChatConfig.getEnvVersion();
            if (envVersion == null || envVersion.isEmpty()) envVersion = "release";
            String linkCacheKey = "wechat:miniapp:url_link:" + weChatConfig.getAppId() + ":" + envVersion
                    + ":" + cn.hutool.crypto.SecureUtil.sha256(pagePath + "\n" + pageQuery);
            String cachedLink = redisTemplate.opsForValue().get(linkCacheKey);
            if (cachedLink != null && !cachedLink.isEmpty()) return cachedLink;

            String accessToken = getAccessToken();
            if (accessToken == null) {
                log.error("生成URL Link失败：获取Access Token失败");
                return null;
            }

            String url = String.format("https://api.weixin.qq.com/wxa/generate_urllink?access_token=%s", accessToken);

            Map<String, Object> params = new HashMap<>();
            params.put("path", pagePath);
            params.put("query", pageQuery);
            params.put("is_expire", true);
            params.put("expire_type", 1);
            params.put("expire_interval", 30);
            params.put("env_version", envVersion);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(params, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode jsonNode = objectMapper.readTree(response.getBody());
                int errcode = jsonNode.has("errcode") ? jsonNode.get("errcode").asInt() : 0;

                if (errcode == 0 && jsonNode.has("url_link")) {
                    String urlLink = jsonNode.get("url_link").asText();
                    if (urlLink.isEmpty()) return null;
                    // 提前一天刷新，避免把即将失效的链接继续分享出去。
                    redisTemplate.opsForValue().set(linkCacheKey, urlLink, 29, TimeUnit.DAYS);
                    log.info("生成URL Link成功，path: {}, envVersion: {}", pagePath, envVersion);
                    return urlLink;
                } else {
                    String errmsg = jsonNode.has("errmsg") ? jsonNode.get("errmsg").asText() : "未知错误";
                    log.error("生成URL Link失败，errcode: {}, errmsg: {}", errcode, errmsg);

                    if (errcode == 40001) {
                        clearAccessTokenCache();
                    }
                }
            } else {
                log.error("生成URL Link HTTP请求失败，状态码: {}", response.getStatusCode());
            }
        } catch (Exception e) {
            log.error("生成URL Link异常，path: {}, query: {}", path, query, e);
        }
        return null;
    }

    /**
     * 生成小程序 URL Scheme（用于 H5 手机浏览器跳转微信小程序）
     * 调用微信接口: POST https://api.weixin.qq.com/wxa/generatescheme
     * <p>
     * 环境版本从 Redis 配置 {@code wx:urlscheme:config} 读取，默认 {@code develop}。
     * </p>
     *
     * @param path  小程序页面路径
     * @param query 页面参数
     * @return URL Scheme 字符串（weixin://dl/business/?t=xxx）；失败返回 null
     */
    @Override
    public String generateUrlScheme(String path, String query) {
        try {
            String accessToken = getUrlSchemeAccessToken();
            if (accessToken == null) {
                log.error("生成URL Scheme失败：获取Access Token失败");
                return null;
            }

            String url = String.format("https://api.weixin.qq.com/wxa/generatescheme?access_token=%s", accessToken);

            // 构造 jump_wxa 参数
            Map<String, Object> jumpWxa = new HashMap<>();
            jumpWxa.put("path", path != null ? path : weChatConfig.getDefaultPagePath());
            jumpWxa.put("query", query != null ? query : "");

            // envVersion：从 Redis 配置读取
            String version = urlSchemeConfigService.getEnvVersion();
            if (version != null && !version.isEmpty()) {
                jumpWxa.put("env_version", version);
            }

            Map<String, Object> params = new HashMap<>();
            params.put("jump_wxa", jumpWxa);
            // 不设置过期（每次前端请求时实时生成）
            params.put("is_expire", false);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(params, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode jsonNode = objectMapper.readTree(response.getBody());
                int errcode = jsonNode.has("errcode") ? jsonNode.get("errcode").asInt() : 0;

                if (errcode == 0 && jsonNode.has("openlink")) {
                    String openlink = jsonNode.get("openlink").asText();
                    log.info("生成URL Scheme成功，path: {}, query: {}, openlink: {}", path, query, openlink);
                    return openlink;
                } else {
                    String errmsg = jsonNode.has("errmsg") ? jsonNode.get("errmsg").asText() : "未知错误";
                    log.error("生成URL Scheme失败，errcode: {}, errmsg: {}", errcode, errmsg);

                    if (errcode == 40001) {
                        clearAccessTokenCache();
                        redisTemplate.delete(URLSCHEME_ACCESS_TOKEN_KEY + urlSchemeConfigService.getAppId());
                    }
                }
            } else {
                log.error("生成URL Scheme HTTP请求失败，状态码: {}", response.getStatusCode());
            }
        } catch (Exception e) {
            log.error("生成URL Scheme异常，path: {}, query: {}", path, query, e);
        }
        return null;
    }

    /**
     * 获取 URL Scheme 专用的 Access Token（使用独立的 appId/appSecret 和 Redis 缓存 key）
     */
    private String getUrlSchemeAccessToken() {
        String appId = urlSchemeConfigService.getAppId();
        String redisKey = URLSCHEME_ACCESS_TOKEN_KEY + appId;
        try {
            String cachedToken = redisTemplate.opsForValue().get(redisKey);
            if (cachedToken != null) {
                return cachedToken;
            }
            String url = String.format(
                    "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                    appId, urlSchemeConfigService.getAppSecret()
            );
            ResponseEntity<String> response = restTemplate.getForEntity(url, String.class);
            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                JsonNode jsonNode = objectMapper.readTree(response.getBody());
                if (jsonNode.has("access_token")) {
                    String accessToken = jsonNode.get("access_token").asText();
                    int expiresIn = jsonNode.get("expires_in").asInt();
                    int cacheSeconds = Math.max(expiresIn - 300, 60);
                    redisTemplate.opsForValue().set(redisKey, accessToken, cacheSeconds, TimeUnit.SECONDS);
                    log.info("URL Scheme 获取 Access Token 成功，有效期: {}秒", expiresIn);
                    return accessToken;
                } else {
                    log.error("URL Scheme 获取 Access Token 失败: {}", jsonNode.toString());
                }
            }
        } catch (Exception e) {
            log.error("URL Scheme 获取 Access Token 异常", e);
        }
        return null;
    }
}
