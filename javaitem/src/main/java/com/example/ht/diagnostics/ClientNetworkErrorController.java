package com.example.ht.diagnostics;

import com.example.ht.common.Result;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import javax.validation.Valid;
import javax.validation.constraints.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 客户端请求失败的旁路诊断；仅输出固定字段，不保存请求正文或凭据。 */
@RestController
@RequestMapping("/public/client-network-errors")
public class ClientNetworkErrorController {
    private static final Logger LOG = LoggerFactory.getLogger(ClientNetworkErrorController.class);
    private static final Pattern URL = Pattern.compile("https?://[^\\s'\"<>]+", Pattern.CASE_INSENSITIVE);
    private final ObjectMapper json;

    public ClientNetworkErrorController(ObjectMapper json) { this.json = json; }

    @lombok.Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Batch {
        @Valid @NotEmpty @Size(max = 10)
        public List<@NotNull NetworkError> events;
    }

    @lombok.Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class NetworkError {
        @NotBlank @Size(max = 96) public String requestId;
        @Size(max = 64) public String sessionId;
        @Size(max = 128) public String host;
        @NotBlank @Size(max = 512) public String path;
        @Size(max = 16) public String method;
        @NotBlank @Size(max = 512) public String error;
        @Size(max = 512) public String page;
        @Size(max = 64) public String version;
        @Size(max = 32) public String envVersion;
        public Boolean toastEnabled;
        @javax.validation.constraints.Pattern(regexp = "foreground|background|unknown") public String startedState;
        @javax.validation.constraints.Pattern(regexp = "foreground|background|unknown") public String failedState;
        @Min(0) @Max(599) public Integer statusCode;
        @Min(0) public Long startedAt;
        @Min(0) public Long failedAt;
        @Min(0) public Long durationMs;
        @Min(0) public Long lastShowAt;
        @Min(0) public Long lastHideAt;
    }

    @PostMapping
    public Result<Boolean> receive(@Valid @RequestBody Batch batch) throws JsonProcessingException {
        for (NetworkError event : batch.events) {
            ObjectNode entry = json.valueToTree(event);
            entry.put("path", pathOnly(event.path));
            entry.put("page", pathOnly(event.page));
            entry.put("error", sanitizeError(event.error));
            // 客户端时间保留用于前后台关联；另记服务端收到时间，不混为失败时刻。
            entry.put("receivedAt", System.currentTimeMillis());
            LOG.warn("CLIENT_NETWORK_ERROR {}", json.writeValueAsString(entry));
        }
        return Result.success(true);
    }

    private static String pathOnly(String value) {
        return value == null ? "" : value.split("[?#]", 2)[0].replaceFirst("(?i)^https?://[^/]+", "");
    }

    private static String sanitizeError(String value) {
        Matcher matcher = URL.matcher(value);
        StringBuffer sanitized = new StringBuffer();
        while (matcher.find()) {
            String url = matcher.group().split("[?#]", 2)[0].replaceFirst("(?i)(https?://)[^/@]+@", "$1");
            matcher.appendReplacement(sanitized, Matcher.quoteReplacement(url));
        }
        matcher.appendTail(sanitized);
        return sanitized.toString().replaceAll("(?i)Bearer\\s+\\S+", "Bearer [redacted]")
                .replaceAll("(?i)\\b(token|password|authorization|cookie|secret)\\s*[:=]\\s*[^\\s,;]+", "$1=[redacted]");
    }
}
