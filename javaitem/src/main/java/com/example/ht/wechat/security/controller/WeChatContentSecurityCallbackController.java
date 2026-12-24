package com.example.ht.wechat.security.controller;

import com.example.ht.config.WeChatMiniAppConfig;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.wechat.security.util.WeChatMessageCryptUtil;
import com.example.ht.wechat.security.util.WeChatSignatureUtil;
import com.example.ht.wechat.security.util.WeChatXmlUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/wechat/security/mediaCheckAsync")
@RequiredArgsConstructor
public class WeChatContentSecurityCallbackController {

    private static final String TRACE_TO_DOC_KEY_PREFIX = "wechat:sec:mediaCheckAsync:trace:";

    private final WeChatMiniAppConfig weChatMiniAppConfig;
    private final StringRedisTemplate redisTemplate;
    private final SysDocService sysDocService;
    private final ObjectMapper objectMapper;

    @GetMapping(value = "/callback", produces = MediaType.TEXT_PLAIN_VALUE)
    public String verifyServer(
            @RequestParam(value = "signature", required = false) String signature,
            @RequestParam(value = "timestamp", required = false) String timestamp,
            @RequestParam(value = "nonce", required = false) String nonce,
            @RequestParam(value = "echostr", required = false) String echostr,
            @RequestParam(value = "msg_signature", required = false) String msgSignature
    ) {
        String token = weChatMiniAppConfig.getServerToken();
        if (!StringUtils.hasText(token)) {
            return echostr != null ? echostr : "";
        }
        if (StringUtils.hasText(msgSignature) && StringUtils.hasText(weChatMiniAppConfig.getEncodingAesKey())) {
            boolean ok = WeChatSignatureUtil.verifyMsgSignature(token, timestamp, nonce, echostr, msgSignature);
            if (!ok) {
                return "";
            }
            try {
                return WeChatMessageCryptUtil.decrypt(weChatMiniAppConfig.getEncodingAesKey(), weChatMiniAppConfig.getAppId(), echostr);
            } catch (Exception e) {
                return "";
            }
        }

        boolean ok = WeChatSignatureUtil.verifySignature(token, timestamp, nonce, signature);
        return ok ? (echostr != null ? echostr : "") : "";
    }

    @PostMapping(value = "/callback", consumes = MediaType.ALL_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
    public String callback(HttpServletRequest request, @RequestBody(required = false) String body) {
        try {
            String timestamp = request.getParameter("timestamp");
            String nonce = request.getParameter("nonce");
            String signature = request.getParameter("signature");
            String msgSignature = request.getParameter("msg_signature");

            String token = weChatMiniAppConfig.getServerToken();
            if (StringUtils.hasText(token)) {
                boolean ok;
                if (StringUtils.hasText(msgSignature)) {
                    String encrypt = extractEncryptFromBody(body);
                    ok = StringUtils.hasText(encrypt) && WeChatSignatureUtil.verifyMsgSignature(token, timestamp, nonce, encrypt, msgSignature);
                } else {
                    ok = WeChatSignatureUtil.verifySignature(token, timestamp, nonce, signature);
                }
                if (!ok) {
                    return "success";
                }
            }

            String payload = normalizePayload(body);
            if (!StringUtils.hasText(payload)) {
                return "success";
            }

            String encrypt = extractEncryptFromBody(payload);
            if (StringUtils.hasText(encrypt) && StringUtils.hasText(weChatMiniAppConfig.getEncodingAesKey())) {
                try {
                    payload = WeChatMessageCryptUtil.decrypt(weChatMiniAppConfig.getEncodingAesKey(), weChatMiniAppConfig.getAppId(), encrypt);
                } catch (Exception e) {
                    return "success";
                }
            }

            CallbackData data = parseCallbackData(payload);
            if (data == null || !StringUtils.hasText(data.traceId)) {
                return "success";
            }

            String docIdStr = redisTemplate.opsForValue().get(TRACE_TO_DOC_KEY_PREFIX + data.traceId);
            if (!StringUtils.hasText(docIdStr)) {
                return "success";
            }
            Long docId;
            try {
                docId = Long.parseLong(docIdStr.trim());
            } catch (Exception e) {
                return "success";
            }

            boolean shouldDisable = shouldDisableDoc(data.errcode, data.suggest);
            if (shouldDisable) {
                sysDocService.markDocUnavailable(docId);
            }
            redisTemplate.delete(TRACE_TO_DOC_KEY_PREFIX + data.traceId);
            return "success";
        } catch (Exception e) {
            log.warn("内容安全回调处理异常", e);
            return "success";
        }
    }

    private boolean shouldDisableDoc(Integer errcode, String suggest) {
        if (errcode == null) {
            return true;
        }
        if (errcode != 0) {
            return true;
        }
        if (!StringUtils.hasText(suggest)) {
            return true;
        }
        String s = suggest.trim().toLowerCase();
        return !"pass".equals(s);
    }

    private String normalizePayload(String body) {
        if (!StringUtils.hasText(body)) {
            return null;
        }
        return body.trim();
    }

    private String extractEncryptFromBody(String body) {
        if (!StringUtils.hasText(body)) {
            return null;
        }
        String trimmed = body.trim();
        if (!trimmed.startsWith("<")) {
            return null;
        }
        Map<String, String> map = WeChatXmlUtil.parseToMap(trimmed);
        return map.get("Encrypt");
    }

    private CallbackData parseCallbackData(String payload) {
        if (!StringUtils.hasText(payload)) {
            return null;
        }
        String trimmed = payload.trim();
        if (trimmed.startsWith("<")) {
            Map<String, String> map = WeChatXmlUtil.parseToMap(trimmed);
            CallbackData data = new CallbackData();
            data.traceId = firstNonBlank(map.get("trace_id"), map.get("traceid"), map.get("TraceId"));
            data.errcode = parseInt(firstNonBlank(map.get("errcode"), map.get("ErrCode")));
            data.suggest = firstNonBlank(map.get("suggest"), map.get("Suggest"));
            return data;
        }
        try {
            JsonNode node = objectMapper.readTree(trimmed);
            CallbackData data = new CallbackData();
            data.traceId = textOf(node, "trace_id");
            data.errcode = intOf(node, "errcode");
            JsonNode result = node.get("result");
            if (result != null && result.has("suggest")) {
                data.suggest = result.get("suggest").asText(null);
            }
            return data;
        } catch (Exception e) {
            return null;
        }
    }

    private String textOf(JsonNode node, String field) {
        if (node == null || field == null) {
            return null;
        }
        JsonNode v = node.get(field);
        return v != null && !v.isNull() ? v.asText(null) : null;
    }

    private Integer intOf(JsonNode node, String field) {
        if (node == null || field == null) {
            return null;
        }
        JsonNode v = node.get(field);
        return v != null && v.isInt() ? v.asInt() : (v != null && v.isNumber() ? v.asInt() : null);
    }

    private Integer parseInt(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private String firstNonBlank(String... candidates) {
        if (candidates == null) {
            return null;
        }
        for (String c : candidates) {
            if (StringUtils.hasText(c)) {
                return c.trim();
            }
        }
        return null;
    }

    private static class CallbackData {
        private String traceId;
        private Integer errcode;
        private String suggest;
    }
}

