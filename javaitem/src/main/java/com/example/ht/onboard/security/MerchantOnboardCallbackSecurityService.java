package com.example.ht.onboard.security;

import com.alibaba.fastjson.JSONObject;
import com.example.ht.util.MerUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 商户进件回调（{@code /callback/merchant/onboard/**}）来源校验。
 *
 * <p>背景：该路径在 {@code SimpleSecurityConfig} 中为 permitAll（汇付异步通知无法携带登录态），
 * 历史上回调入参未做任何校验，任何人只要知道 URL 就能伪造 wxConfig/busiResult 等通知，
 * 篡改商户绑定与业务开通状态（58 号“商户绑定一直卡在绑定中”的诱因之一）。</p>
 *
 * <p>加固策略（全部通过配置开关，默认保持历史兼容，不会打死汇付真实回调）：</p>
 * <ol>
 *   <li>IP 白名单（{@code allowed-ips}，支持单 IP 与 CIDR）：默认空 = 不校验；
 *       配置后仅放行白名单来源，转发头仅在来源为 {@code trusted-proxy-ips} 时才被信任，避免伪造 XFF 绕过。</li>
 *   <li>共享密钥（{@code shared-secret}）：默认空 = 不校验；配置后要求请求头
 *       {@code X-Onboard-Callback-Token} 或表单参数 {@code callback_token}/{@code callback_secret} 与之匹配（常量时间比较）。</li>
 *   <li>RSA 验签（{@code require-sign}）：默认 false = 兼容模式。为 true 时回调必须携带 {@code sign} 且能用
 *       {@code mer.rsaPublicKey} 验签通过，否则拒绝（与 {@code HuifuCallbackController} 同一验签口径）。
 *       兼容模式下若回调携带 sign 会尝试验签并记录日志，但验签不通过时放行，避免因签名串口径差异打断真实回调。</li>
 * </ol>
 *
 * <p>三者都未配置时会输出 warn 提示，便于运维发现“裸奔”状态。</p>
 *
 * @since 修复：商户进件回调无验签/无来源校验
 */
@Slf4j
@Component
public class MerchantOnboardCallbackSecurityService {

    /** 共享密钥请求头名 */
    private static final String SECRET_HEADER = "X-Onboard-Callback-Token";
    /** 共享密钥表单参数名（任选其一） */
    private static final String[] SECRET_PARAMS = {"callback_token", "callback_secret"};

    @Value("${merchant.onboard.callback.allowed-ips:}")
    private String allowedIps;

    @Value("${merchant.onboard.callback.trusted-proxy-ips:}")
    private String trustedProxyIps;

    @Value("${merchant.onboard.callback.shared-secret:}")
    private String sharedSecret;

    @Value("${merchant.onboard.callback.require-sign:false}")
    private boolean requireSign;

    /** 复用汇付渠道公钥（与支付回调同一密钥），未配置时无法验签 */
    @Value("${mer.rsaPublicKey:}")
    private String rsaPublicKey;

    /** 未配置任何校验时的 warn 限流（每小时最多一次，避免回调频繁刷日志） */
    private final AtomicLong lastUnprotectedWarnAt = new AtomicLong(0L);
    private static final long UNPROTECTED_WARN_INTERVAL_MS = 60 * 60 * 1000L;

    /**
     * 校验回调来源合法性；返回 false 时调用方必须直接返回失败，不得进入业务处理。
     *
     * @param request    原始请求（用于取来源 IP 与请求头）
     * @param requestObj 已解析的回调参数
     * @param notifyName 回调名称（仅用于日志）
     * @return true = 允许处理
     */
    public boolean verifyCallback(HttpServletRequest request, JSONObject requestObj, String notifyName) {
        // 1. IP 白名单
        if (StringUtils.hasText(allowedIps)) {
            String clientIp = resolveClientIp(request);
            if (!matchesAny(clientIp, allowedIps)) {
                log.warn("[进件回调安全] 来源 IP 不在白名单，拒绝: notify={}, ip={}, remoteAddr={}",
                        notifyName, clientIp, request == null ? null : request.getRemoteAddr());
                return false;
            }
        }

        // 2. 共享密钥
        if (StringUtils.hasText(sharedSecret)) {
            String presented = extractSharedSecret(request, requestObj);
            if (!secretEquals(sharedSecret, presented)) {
                log.warn("[进件回调安全] 共享密钥校验失败，拒绝: notify={}, ip={}",
                        notifyName, request == null ? null : request.getRemoteAddr());
                return false;
            }
        }

        // 3. 签名（兼容模式 / 强制模式）
        String sign = firstNonBlank(requestObj == null ? null : requestObj.getString("sign"),
                requestObj == null ? null : requestObj.getString("signature"));
        if (StringUtils.hasText(sign)) {
            boolean verified = verifySignature(request, requestObj, sign);
            if (verified) {
                log.info("[进件回调安全] 签名校验通过: notify={}", notifyName);
            } else if (requireSign) {
                log.warn("[进件回调安全] 签名校验失败（require-sign=true，拒绝）: notify={}, ip={}",
                        notifyName, request == null ? null : request.getRemoteAddr());
                return false;
            } else {
                // 兼容模式：签名串口径可能与本地实现不一致（例如汇付对 data 做了 URL 编码/字段排序），
                // 为避免打死真实回调这里放行，但必须留痕，便于运维切换到 require-sign=true 或 IP 白名单。
                log.warn("[进件回调安全] 回调携带 sign 但本地验签未通过，当前按兼容模式放行: notify={}；"
                        + "建议配置 merchant.onboard.callback.allowed-ips 或确认签名口径后开启 require-sign", notifyName);
            }
        } else if (requireSign) {
            log.warn("[进件回调安全] require-sign=true 但回调未携带 sign，拒绝: notify={}", notifyName);
            return false;
        }

        // 4. 未配置任何校验时提示
        warnIfUnprotected(notifyName);
        return true;
    }

    /** 三种校验都未配置时提示（限流） */
    private void warnIfUnprotected(String notifyName) {
        if (StringUtils.hasText(allowedIps) || StringUtils.hasText(sharedSecret) || requireSign) {
            return;
        }
        long now = System.currentTimeMillis();
        long last = lastUnprotectedWarnAt.get();
        if (now - last >= UNPROTECTED_WARN_INTERVAL_MS && lastUnprotectedWarnAt.compareAndSet(last, now)) {
            log.warn("[进件回调安全] 未配置任何来源校验（allowed-ips / shared-secret / require-sign 均为空），"
                    + "回调按兼容模式放行: notify={}；生产环境建议至少配置 IP 白名单", notifyName);
        }
    }

    /**
     * 验签：与支付回调一致，使用 SHA256WithRSA 校验报文主体（依次尝试 data/resp_data 原文、URL 解码后原文、
     * 以及解析后再序列化的 JSON）。
     */
    private boolean verifySignature(HttpServletRequest request, JSONObject requestObj, String sign) {
        if (!StringUtils.hasText(rsaPublicKey)) {
            log.warn("[进件回调安全] 未配置 mer.rsaPublicKey，无法验签");
            return false;
        }
        // 候选待签名串
        String rawData = request == null ? null : request.getParameter("data");
        if (!StringUtils.hasText(rawData)) {
            rawData = request == null ? null : request.getParameter("resp_data");
        }
        if (!StringUtils.hasText(rawData) && requestObj != null) {
            Object dataValue = requestObj.get("data");
            rawData = dataValue == null ? null : String.valueOf(dataValue);
        }
        if (!StringUtils.hasText(rawData)) {
            return false;
        }

        if (tryVerify(rawData, sign)) {
            return true;
        }
        if (rawData.contains("%")) {
            try {
                String decoded = URLDecoder.decode(rawData, StandardCharsets.UTF_8.name());
                if (!decoded.equals(rawData) && tryVerify(decoded, sign)) {
                    return true;
                }
            } catch (Exception e) {
                log.debug("[进件回调安全] data URL 解码失败: {}", e.getMessage());
            }
        }
        // 兜底：解析后按 fastjson 默认序列化（覆盖“平台签名的是 JSON 对象本身”的口径）
        try {
            JSONObject parsed = JSONObject.parseObject(rawData);
            if (parsed != null && !parsed.isEmpty() && tryVerify(parsed.toJSONString(), sign)) {
                return true;
            }
        } catch (Exception e) {
            log.debug("[进件回调安全] data 解析失败: {}", e.getMessage());
        }
        return false;
    }

    private boolean tryVerify(String data, String sign) {
        try {
            return MerUtil.verify(data, rsaPublicKey, sign);
        } catch (Exception e) {
            log.debug("[进件回调安全] 验签异常: {}", e.getMessage());
            return false;
        }
    }

    private String extractSharedSecret(HttpServletRequest request, JSONObject requestObj) {
        String fromHeader = request == null ? null : request.getHeader(SECRET_HEADER);
        if (StringUtils.hasText(fromHeader)) {
            return fromHeader.trim();
        }
        if (requestObj != null) {
            for (String name : SECRET_PARAMS) {
                String value = requestObj.getString(name);
                if (StringUtils.hasText(value)) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    /** 常量时间比较，避免时序侧信道 */
    private boolean secretEquals(String expected, String actual) {
        if (!StringUtils.hasText(actual)) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    /** 仅当直连来源是可信代理时才采信转发头，否则使用 remoteAddr */
    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String remoteIp = normalizeIp(request.getRemoteAddr());
        if (matchesAny(remoteIp, trustedProxyIps)) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (StringUtils.hasText(forwarded)) {
                String[] values = forwarded.split(",");
                if (values.length > 0 && StringUtils.hasText(values[0])) {
                    return normalizeIp(values[0].trim());
                }
            }
            String realIp = request.getHeader("X-Real-IP");
            if (StringUtils.hasText(realIp)) {
                return normalizeIp(realIp.trim());
            }
        }
        return remoteIp;
    }

    private boolean matchesAny(String ip, String configuredRules) {
        if (!StringUtils.hasText(ip) || !StringUtils.hasText(configuredRules)) {
            return false;
        }
        for (String rule : StringUtils.commaDelimitedListToStringArray(configuredRules)) {
            if (!StringUtils.hasText(rule)) {
                continue;
            }
            String trimmed = rule.trim();
            if (ip.equals(normalizeIp(trimmed)) || matchesCidr(ip, trimmed)) {
                return true;
            }
        }
        return false;
    }

    /** 与 HuifuCallbackSecurityService 相同的 CIDR 匹配口径 */
    private boolean matchesCidr(String ip, String rule) {
        int slash = rule.indexOf('/');
        if (slash <= 0 || slash == rule.length() - 1) {
            return false;
        }
        try {
            byte[] address = InetAddress.getByName(ip).getAddress();
            byte[] network = InetAddress.getByName(rule.substring(0, slash).trim()).getAddress();
            int prefixLength = Integer.parseInt(rule.substring(slash + 1).trim());
            if (address.length != network.length || prefixLength < 0 || prefixLength > address.length * 8) {
                return false;
            }
            int fullBytes = prefixLength / 8;
            int remainingBits = prefixLength % 8;
            for (int i = 0; i < fullBytes; i++) {
                if (address[i] != network[i]) {
                    return false;
                }
            }
            if (remainingBits == 0) {
                return true;
            }
            int mask = 0xFF << (8 - remainingBits);
            return (address[fullBytes] & mask) == (network[fullBytes] & mask);
        } catch (Exception e) {
            log.warn("[进件回调安全] 忽略非法 IP 规则: {}", rule);
            return false;
        }
    }

    private String normalizeIp(String ip) {
        if (!StringUtils.hasText(ip)) {
            return ip;
        }
        String normalized = ip.trim();
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            normalized = normalized.substring(1, normalized.length() - 1);
        }
        return normalized.startsWith("::ffff:") ? normalized.substring("::ffff:".length()) : normalized;
    }

    private String firstNonBlank(String first, String second) {
        return StringUtils.hasText(first) ? first : second;
    }
}
