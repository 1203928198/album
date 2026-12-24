package com.example.ht.security;

import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.mapper.AdministratorMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AdminLoginAccessService {
    private final AdministratorMapper administratorMapper;
    private final ObjectMapper objectMapper;

    @Value("${admin.access.region-api-url:https://ipinfo.io/%s/json}")
    private String regionApiUrl;

    @Value("${admin.access.region-api-token:}")
    private String regionApiToken;

    @Value("${admin.access.region-api-timeout-ms:3000}")
    private int timeoutMs;

    public void check(Integer adminId, HttpServletRequest request) {
        Administrator administrator = administratorMapper.selectById(adminId);
        if (administrator == null) throw new BusinessException(403, "管理员账号不存在");
        String ip = resolveIp(request);
        if (StringUtils.hasText(administrator.getIpRestriction())
                && split(administrator.getIpRestriction()).stream().noneMatch(rule -> matchesIp(ip, rule))) {
            throw new BusinessException(403, "当前IP不在该管理员允许登录的IP范围内");
        }
        if (StringUtils.hasText(administrator.getRegionRestriction())) {
            String location = resolveRegion(ip);
            boolean allowed = split(administrator.getRegionRestriction()).stream()
                    .anyMatch(value -> matchesRegion(location, value));
            if (!allowed) throw new BusinessException(403, "当前IP所在地区不在该管理员允许登录的地区范围内");
        }
    }

    private String resolveRegion(String ip) {
        if (isPrivateOrLoopback(ip)) return "本地 内网 local private";
        HttpURLConnection connection = null;
        try {
            String encodedIp = URLEncoder.encode(ip, StandardCharsets.UTF_8.name());
            String endpoint = regionApiUrl.replace("{ip}", encodedIp).replace("%s", encodedIp);
            if (StringUtils.hasText(regionApiToken)) {
                endpoint += (endpoint.contains("?") ? "&" : "?") + "token="
                        + URLEncoder.encode(regionApiToken, StandardCharsets.UTF_8.name());
            }
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setConnectTimeout(timeoutMs);
            connection.setReadTimeout(timeoutMs);
            connection.setRequestMethod("GET");
            if (connection.getResponseCode() < 200 || connection.getResponseCode() >= 300) {
                throw new IllegalStateException("HTTP " + connection.getResponseCode());
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                JsonNode root = objectMapper.readTree(reader);
                JsonNode geo = root.has("geo") ? root.get("geo") : root;
                return text(geo, "country") + " " + text(geo, "country_code") + " "
                        + text(geo, "region") + " " + text(geo, "region_code") + " " + text(geo, "city");
            }
        } catch (Exception e) {
            throw new BusinessException(503, "暂时无法确认当前IP所属地区，请联系系统管理员");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? "" : value.asText("");
    }

    static boolean matchesIp(String ip, String rule) {
        String trimmed = rule.trim();
        if (trimmed.contains("*")) {
            return ip.matches(trimmed.replace(".", "\\.").replace("*", "[0-9a-fA-F:]*"));
        }
        if (!trimmed.contains("/")) return ip.equalsIgnoreCase(trimmed);
        try {
            String[] parts = trimmed.split("/", 2);
            byte[] address = InetAddress.getByName(ip).getAddress();
            byte[] network = InetAddress.getByName(parts[0]).getAddress();
            if (address.length != network.length) return false;
            int bits = Integer.parseInt(parts[1]);
            int maxBits = address.length * 8;
            if (bits < 0 || bits > maxBits) return false;
            BigInteger mask = BigInteger.ONE.shiftLeft(maxBits).subtract(BigInteger.ONE)
                    .xor(BigInteger.ONE.shiftLeft(maxBits - bits).subtract(BigInteger.ONE));
            return new BigInteger(1, address).and(mask).equals(new BigInteger(1, network).and(mask));
        } catch (Exception ignored) {
            return false;
        }
    }

    static boolean matchesRegion(String resolvedLocation, String configuredRegion) {
        String location = normalizeRegion(resolvedLocation);
        String configured = normalizeRegion(configuredRegion);
        if (!configured.isEmpty() && location.contains(configured)) return true;
        String pinyin = normalizeRegion(toPinyin(stripAdministrativeSuffix(configuredRegion)));
        return !pinyin.isEmpty() && location.contains(pinyin);
    }

    private static String toPinyin(String value) {
        if (!StringUtils.hasText(value)) return "";
        HanyuPinyinOutputFormat format = new HanyuPinyinOutputFormat();
        format.setCaseType(HanyuPinyinCaseType.LOWERCASE);
        format.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
        format.setVCharType(HanyuPinyinVCharType.WITH_V);
        StringBuilder result = new StringBuilder();
        for (char character : value.toCharArray()) {
            try {
                String[] values = PinyinHelper.toHanyuPinyinStringArray(character, format);
                result.append(values == null || values.length == 0 ? character : values[0]);
            } catch (Exception ignored) {
                result.append(character);
            }
        }
        return result.toString();
    }

    private static String stripAdministrativeSuffix(String value) {
        if (value == null) return "";
        return value.trim().replaceAll("(特别行政区|壮族自治区|回族自治区|维吾尔自治区|自治区|自治州|地区|省|市|区|县)$", "");
    }

    private static String normalizeRegion(String value) {
        if (value == null) return "";
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u4e00-\\u9fff]", "");
    }

    private static List<String> split(String value) {
        List<String> result = new ArrayList<>();
        for (String item : value.split("[,，;；\\r\\n]+")) {
            if (StringUtils.hasText(item)) result.add(item.trim());
        }
        return result;
    }

    private static String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) return forwarded.split(",")[0].trim();
        String real = request.getHeader("X-Real-IP");
        return StringUtils.hasText(real) ? real.trim() : request.getRemoteAddr();
    }

    private static boolean isPrivateOrLoopback(String ip) {
        try {
            InetAddress address = InetAddress.getByName(ip);
            return address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress();
        } catch (Exception ignored) {
            return false;
        }
    }
}
