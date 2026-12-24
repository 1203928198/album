package com.example.ht.payment.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;

/** Shared source allow-list and replay controls for Huifu callbacks. */
@Slf4j
@Component
@RequiredArgsConstructor
public class HuifuCallbackSecurityService {
    private static final String REPLAY_KEY_PREFIX = "payment:huifu:callback:replay:";
    private final StringRedisTemplate stringRedisTemplate;

    @Value("${payment.huifu.callback.allowed-ips:127.0.0.1,::1}")
    private String allowedIps;
    @Value("${payment.huifu.callback.trusted-proxy-ips:}")
    private String trustedProxyIps;
    @Value("${payment.huifu.callback.replay-ttl-seconds:86400}")
    private long replayTtlSeconds;

    /** Only trusted reverse proxies can supply the forwarded client address. */
    public boolean isAllowedSource(HttpServletRequest request) {
        String remoteIp = normalizeIp(request.getRemoteAddr());
        String clientIp = matchesAny(remoteIp, trustedProxyIps) ? firstForwardedIp(request) : remoteIp;
        if (!StringUtils.hasText(clientIp)) {
            clientIp = remoteIp;
        }
        boolean allowed = matchesAny(clientIp, allowedIps);
        if (!allowed) {
            log.warn("Rejected Huifu callback from non-allowlisted source: {}", clientIp);
        }
        return allowed;
    }

    /**
     * Atomically records a verified callback. Duplicate payloads return false;
     * Redis failures propagate so callback handling fails closed.
     */
    public boolean markFirstOccurrence(String callbackType, String verifiedPayload) {
        if (!StringUtils.hasText(callbackType) || !StringUtils.hasText(verifiedPayload)) {
            throw new IllegalArgumentException("callback type and payload are required");
        }
        String key = REPLAY_KEY_PREFIX + sha256(callbackType + "|" + verifiedPayload);
        try {
            Boolean first = stringRedisTemplate.opsForValue().setIfAbsent(
                    key, "1", Math.max(1L, replayTtlSeconds), TimeUnit.SECONDS);
            if (first == null) {
                throw new IllegalStateException("Redis did not return a replay-guard result");
            }
            return first;
        } catch (RuntimeException ex) {
            log.error("Huifu callback replay guard unavailable; rejecting callback", ex);
            throw ex;
        }
    }

    private String firstForwardedIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            String[] values = forwarded.split(",");
            if (values.length > 0 && StringUtils.hasText(values[0])) {
                return normalizeIp(values[0].trim());
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        return StringUtils.hasText(realIp) ? normalizeIp(realIp.trim()) : null;
    }

    private boolean matchesAny(String ip, String configuredRules) {
        if (!StringUtils.hasText(ip) || !StringUtils.hasText(configuredRules)) {
            return false;
        }
        for (String rule : StringUtils.commaDelimitedListToStringArray(configuredRules)) {
            String trimmedRule = rule == null ? null : rule.trim();
            if (!StringUtils.hasText(trimmedRule)) {
                continue;
            }
            if (ip.equals(normalizeIp(trimmedRule)) || matchesCidr(ip, trimmedRule)) {
                return true;
            }
        }
        return false;
    }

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
        } catch (Exception ex) {
            log.warn("Ignoring invalid Huifu callback IP rule: {}", rule);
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

    private String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to calculate callback replay fingerprint", ex);
        }
    }
}