package com.example.ht.util;

import cn.hutool.core.util.StrUtil;
import com.example.ht.newdata.service.SystemConfigService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT工具类
 */
@Slf4j
@Component
public class JwtUtil {

    public static final String TOKEN_TYPE_CLAIM = "tokenType";
    public static final String ADMIN_TOKEN_TYPE = "ADMIN";

    /**
     * 管理端登录时长配置键（存在 system_config 表，单位：毫秒）。
     *
     * <p>需求48「管理端登录时效改成永久 + 管理端配置登录时长并显示」：
     * 管理端「系统设置」里配置该项后，新签发的管理端 token 按该时长过期；
     * 前端只读展示的「管理端登录时长（当前生效）」也来自这条配置。</p>
     *
     * <p>取值口径：正整数（毫秒）；{@code 0} 或 {@code -1} 表示永久（= 100 年，见
     * {@link #DEFAULT_ADMIN_LOGIN_EXPIRE_MS}）；非法或小于 {@link #MIN_ADMIN_LOGIN_EXPIRE_MS}
     * 的值会被忽略并 log.warn，然后回落到 yml 的 {@code jwt.admin-expiration}。</p>
     */
    public static final String ADMIN_LOGIN_EXPIRE_CONFIG_KEY = "admin_login_expire_ms";

    /** 管理端登录时长的最小合法值（1 分钟）：比它更小的配置视为误配置，忽略并回落。 */
    public static final long MIN_ADMIN_LOGIN_EXPIRE_MS = 60_000L;

    /**
     * 管理端登录时长的代码默认值，同时也是「永久」的表达方式：100 年。
     * （100 * 365 * 24 * 60 * 60 * 1000 毫秒，与 yml {@code jwt.admin-expiration} 取值一致，
     * 与甲方「管理端登录时效改成永久」的要求一致。）
     */
    public static final long DEFAULT_ADMIN_LOGIN_EXPIRE_MS = 3_153_600_000_000L;

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private Long expiration;

    @Value("${jwt.admin-expiration:3153600000000}")
    private Long adminExpiration;

    /**
     * system_config 读取入口（可选项、懒解析）。
     *
     * <p>为什么用 ObjectProvider 而不是直接 {@code @Autowired SystemConfigService}：
     * JwtUtil 是 {@code @Component} 单例、被安全过滤器链与大量 Service 依赖，构造期直接注入
     * SystemConfigService（MyBatis-Plus ServiceImpl，带 AOP 切面代理）容易引入启动期循环依赖；
     * ObjectProvider 只在真正签发管理端 token 时解析一次该 Bean，既绕开循环依赖，
     * 也让 {@code new JwtUtil()} 的单元测试（无 Spring 上下文）保持可用（此时为 null → 回落 yml/默认值）。</p>
     */
    @Autowired(required = false)
    private ObjectProvider<SystemConfigService> systemConfigServiceProvider;

    @Autowired(required = false)
    private ObjectProvider<com.example.ht.user.service.UserSessionVersionService> sessionVersionProvider;

    private long currentUserVersion(String userId) {
        com.example.ht.user.service.UserSessionVersionService service = sessionVersionProvider == null
                ? null : sessionVersionProvider.getIfAvailable();
        return service == null ? 0L : service.currentVersion(userId);
    }

    private boolean sessionMatches(Claims claims) {
        if (ADMIN_TOKEN_TYPE.equals(claims.get(TOKEN_TYPE_CLAIM))) return true;
        String userId = claims.get("userId", String.class);
        if (!StrUtil.isNotBlank(userId)) return false;
        Object version = claims.get("authVersion");
        long issuedVersion = version == null ? 0L : ((Number) version).longValue();
        return issuedVersion == currentUserVersion(userId);
    }

    /**
     * 生成JWT token（使用默认过期时间）
     */
    public String generateToken(String openid, String userId) {
        return generateToken(openid, userId, expiration);
    }

    /**
     * 生成JWT token（指定过期时间，单位：毫秒）
     */
    public String generateToken(String openid, String userId, long expirationMs) {
        return generateToken(openid, userId, expirationMs, Collections.emptyMap());
    }

    private String generateToken(String openid, String userId, long expirationMs,
                                 Map<String, Object> additionalClaims) {
        Map<String, Object> claims = new HashMap<>();
        // 如果openid为空，使用userId作为替代，确保token验证通过
        String effectiveOpenid = StrUtil.isNotBlank(openid) ? openid : "phone_user_" + userId;
        claims.put("openid", effectiveOpenid);
        claims.put("userId", userId);
        if (additionalClaims != null && !additionalClaims.isEmpty()) {
            claims.putAll(additionalClaims);
        }
        if (!ADMIN_TOKEN_TYPE.equals(claims.get(TOKEN_TYPE_CLAIM))) {
            claims.put("authVersion", currentUserVersion(userId));
        }

        return Jwts.builder()
                .setClaims(claims)
                .setSubject(effectiveOpenid)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expirationMs))
                .signWith(SignatureAlgorithm.HS256, secret)
                .compact();
    }

    /**
     * 生成管理员JWT token（按 {@link #resolveAdminLoginExpireMs()} 解析出的时长签发）。
     *
     * <p><b>改配置只对新登录生效</b>：过期时长在签发这一刻被写进 token 的 {@code exp}，
     * 之后修改 {@link #ADMIN_LOGIN_EXPIRE_CONFIG_KEY} 或 yml 都不会影响已经在用的 token，
     * 也不会造成已登录用户被踢下线；要让新时长生效必须重新登录。</p>
     */
    public String generateAdminToken(String openid, String userId) {
        return generateToken(openid, userId, resolveAdminLoginExpireMs(),
                Collections.singletonMap(TOKEN_TYPE_CLAIM, ADMIN_TOKEN_TYPE));
    }

    /**
     * 解析管理端登录时长（毫秒）—— 唯一解析入口，签发与展示共用，保证口径一致。
     *
     * <p>读取优先级：
     * <ol>
     *   <li>{@code system_config} 表里 {@link #ADMIN_LOGIN_EXPIRE_CONFIG_KEY} 的值（复用现有
     *       {@link SystemConfigService#getConfigValueByKey(String)}，该方法在
     *       {@code SystemConfigServiceCacheAspect} 上有 5 分钟缓存，所以改库后最长 5 分钟生效）；</li>
     *   <li>yml 的 {@code jwt.admin-expiration}（当前 3153600000000ms ≈ 100 年）；</li>
     *   <li>代码默认值 {@link #DEFAULT_ADMIN_LOGIN_EXPIRE_MS}（同样 100 年 = 永久）。</li>
     * </ol>
     *
     * <p>取值口径：{@code 0} / {@code -1} 表示永久，换算为 100 年；非法值（空串、非数字、&lt;
     * {@link #MIN_ADMIN_LOGIN_EXPIRE_MS}）忽略并 log.warn 后回落下一优先级。
     *
     * <p><b>本方法保证不抛异常</b>（DB 不可用、类型异常等一律兜底到 yml/默认值），
     * 因为它的调用点在管理端登录主链路上，任何异常都不能让登录失败。
     *
     * @return 本次签发生效的时长（毫秒），恒为正整数
     */
    public long resolveAdminLoginExpireMs() {
        try {
            Long fromDb = parseConfiguredAdminLoginExpireMs(
                    readAdminLoginExpireFromSystemConfig(), "system_config." + ADMIN_LOGIN_EXPIRE_CONFIG_KEY);
            if (fromDb != null) {
                log.info("[admin-login-expire] 采用 system_config.{}={}ms",
                        ADMIN_LOGIN_EXPIRE_CONFIG_KEY, fromDb);
                return fromDb;
            }
        } catch (Exception e) {
            // 读库失败（连接异常、表不存在等）：不能影响登录，回落 yml
            log.warn("[admin-login-expire] 读取 system_config.{} 失败，回落到 jwt.admin-expiration：{}",
                    ADMIN_LOGIN_EXPIRE_CONFIG_KEY, e.getMessage());
        }

        Long fromYml = parseConfiguredAdminLoginExpireMs(
                adminExpiration == null ? null : String.valueOf(adminExpiration), "jwt.admin-expiration");
        if (fromYml != null) {
            return fromYml;
        }
        log.warn("[admin-login-expire] system_config 与 jwt.admin-expiration 均不可用，使用代码默认值（永久 {}ms）",
                DEFAULT_ADMIN_LOGIN_EXPIRE_MS);
        return DEFAULT_ADMIN_LOGIN_EXPIRE_MS;
    }

    /**
     * 读取 system_config 里管理端登录时长的原始字符串；未注入/无该项时返回 null。
     */
    private String readAdminLoginExpireFromSystemConfig() {
        if (systemConfigServiceProvider == null) {
            return null;
        }
        SystemConfigService systemConfigService = systemConfigServiceProvider.getIfAvailable();
        if (systemConfigService == null) {
            return null;
        }
        return systemConfigService.getConfigValueByKey(ADMIN_LOGIN_EXPIRE_CONFIG_KEY);
    }

    /**
     * 校验并归一化一个配置原始值。
     *
     * @param rawValue 原始配置值（可能是 null / 空串 / 非数字）
     * @param source   仅用于日志的配置来源描述
     * @return 生效毫秒数；返回 null 表示「未配置或非法」，调用方应回落下一优先级
     */
    private Long parseConfiguredAdminLoginExpireMs(String rawValue, String source) {
        if (StrUtil.isBlank(rawValue)) {
            // 未配置：静默回落（这是常态，不算异常配置）
            return null;
        }
        long value;
        try {
            value = Long.parseLong(rawValue.trim());
        } catch (NumberFormatException e) {
            log.warn("[admin-login-expire] {} 的值不是整数（{}），已忽略并回落到下一优先级", source, rawValue);
            return null;
        }
        if (value == 0L || value == -1L) {
            // 永久
            return DEFAULT_ADMIN_LOGIN_EXPIRE_MS;
        }
        if (value < MIN_ADMIN_LOGIN_EXPIRE_MS) {
            log.warn("[admin-login-expire] {}={}ms 小于最小值 {}ms，视为误配置，已忽略并回落到下一优先级",
                    source, value, MIN_ADMIN_LOGIN_EXPIRE_MS);
            return null;
        }
        return value;
    }

    /**
     * 读取已签发 token 的过期时间戳（毫秒，epoch）。
     *
     * <p>口径与 {@code DevAuthController#devLogin} 返回的 {@code expireAt} 一致；
     * 值直接取自 token 的 {@code exp}，因此与前端自行解析 JWT 得到的 exp 完全相同。
     * 解析失败返回 null（不抛异常），供登录响应「有则补、无则忽略」使用。
     *
     * @param token 已签发的 JWT
     * @return 过期时间戳（毫秒），失败返回 null
     */
    public Long getTokenExpireAt(String token) {
        try {
            Date expirationDate = getExpirationDateFromToken(token);
            return expirationDate == null ? null : expirationDate.getTime();
        } catch (Exception e) {
            log.warn("[admin-login-expire] 解析 token 过期时间失败，登录响应将不带 expireAt：{}", e.getMessage());
            return null;
        }
    }

    public Date getTokenIssuedAt(String token) {
        return getClaimFromToken(token, "iat", Date.class);
    }

    public boolean isAdminToken(String token) {
        try {
            return ADMIN_TOKEN_TYPE.equals(getClaimFromToken(token, TOKEN_TYPE_CLAIM, String.class));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 从token中获取openid
     */
    public String getOpenidFromToken(String token) {
        return getClaimFromToken(token, "openid", String.class);
    }

    /**
     * 从token中获取用户ID
     */
    public String getUserIdFromToken(String token) {
        Claims claims = Jwts.parser().setSigningKey(secret).parseClaimsJws(token).getBody();
        if (!sessionMatches(claims)) throw new IllegalArgumentException("登录状态已失效，请重新登录");
        return claims.get("userId", String.class);
    }

    public long getUserSessionVersion(String token) {
        Number version = getClaimFromToken(token, "authVersion", Number.class);
        return version == null ? 0L : version.longValue();
    }

    /**
     * 从请求中获取用户ID
     */
    public Long getUserIdFromRequest(HttpServletRequest request) {
        try {
            String token = extractTokenFromRequest(request);
            if (token == null) return null;

            String userIdStr = getUserIdFromToken(token);
            return userIdStr != null ? Long.parseLong(userIdStr) : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从请求中提取token
     */
    public String extractTokenFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    /**
     * 验证token是否有效
     */
    public Boolean validateToken(String token) {
        try {
            if (StrUtil.isBlank(token)) {
                return false;
            }

            Claims claims = Jwts.parser()
                    .setSigningKey(secret)
                    .parseClaimsJws(token)
                    .getBody();

            // 检查是否过期
            if (claims.getExpiration().before(new Date())) {
                return false;
            }

            // userId 是登录态识别的唯一必填字段；openid 仅对微信登录场景有意义
            String userId = claims.get("userId", String.class);
            return StrUtil.isNotBlank(userId) && sessionMatches(claims);

        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            log.warn("Token已过期: {}", e.getMessage());
            return false;
        } catch (io.jsonwebtoken.MalformedJwtException e) {
            log.warn("Token格式错误: {}", e.getMessage());
            return false;
        } catch (io.jsonwebtoken.SignatureException e) {
            log.warn("Token签名验证失败: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            log.warn("Token验证失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 验证token并返回详细结果
     */
    public TokenValidationResult validateTokenWithDetails(String token) {
        try {
            if (StrUtil.isBlank(token)) {
                return new TokenValidationResult(false, "Token为空", "EMPTY_TOKEN");
            }

            Claims claims = Jwts.parser()
                    .setSigningKey(secret)
                    .parseClaimsJws(token)
                    .getBody();

            // 检查是否过期
            if (claims.getExpiration().before(new Date())) {
                return new TokenValidationResult(false, "Token已过期", "TOKEN_EXPIRED");
            }

            // 检查必要字段
            String userId = claims.get("userId", String.class);
            if (StrUtil.isBlank(userId)) {
                return new TokenValidationResult(false, "Token缺少用户信息", "MISSING_USER_ID");
            }

            if (!sessionMatches(claims)) return new TokenValidationResult(false, "密码已重置，请重新登录", "SESSION_REVOKED");
            return new TokenValidationResult(true, "验证成功", "SUCCESS");

        } catch (io.jsonwebtoken.ExpiredJwtException e) {
            return new TokenValidationResult(false, "Token已过期", "TOKEN_EXPIRED");
        } catch (io.jsonwebtoken.MalformedJwtException e) {
            return new TokenValidationResult(false, "Token格式错误", "MALFORMED_TOKEN");
        } catch (io.jsonwebtoken.SignatureException e) {
            return new TokenValidationResult(false, "Token签名验证失败", "INVALID_SIGNATURE");
        } catch (Exception e) {
            return new TokenValidationResult(false, "Token验证异常: " + e.getMessage(), "UNKNOWN_ERROR");
        }
    }

    /**
     * 从token中获取指定声明
     */
    private <T> T getClaimFromToken(String token, String claimName, Class<T> claimType) {
        Claims claims = Jwts.parser()
                .setSigningKey(secret)
                .parseClaimsJws(token)
                .getBody();
        return claims.get(claimName, claimType);
    }

    /**
     * Token验证结果类
     */
    public static class TokenValidationResult {
        private final boolean valid;
        private final String message;
        private final String errorCode;

        public TokenValidationResult(boolean valid, String message, String errorCode) {
            this.valid = valid;
            this.message = message;
            this.errorCode = errorCode;
        }

        public boolean isValid() { return valid; }
        public String getMessage() { return message; }
        public String getErrorCode() { return errorCode; }
    }

    /**
     * 从token中获取过期时间
     */
    public Date getExpirationDateFromToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .setSigningKey(secret)
                    .parseClaimsJws(token)
                    .getBody();
            return claims.getExpiration();
        } catch (Exception e) {
            log.warn("获取token过期时间失败: {}", e.getMessage());
            throw new IllegalArgumentException("无法获取token过期时间", e);
        }
    }
}
