package com.example.ht.wechat.security.impl;

import com.example.ht.user.service.WeChatService;
import com.example.ht.wechat.security.WeChatContentSecurityService;
import com.example.ht.wechat.security.dto.WeChatMediaCheckAsyncRequest;
import com.example.ht.wechat.security.dto.WeChatMediaCheckAsyncResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class WeChatContentSecurityServiceImpl implements WeChatContentSecurityService {

    private static final String TRACE_TO_DOC_KEY_PREFIX = "wechat:sec:mediaCheckAsync:trace:";
    private static final Duration TRACE_TO_DOC_TTL = Duration.ofHours(2);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;
    private final WeChatService weChatService;

    @Async("taskExecutor")
    @Override
    public void submitImageCheckAsync(Long docId, String mediaUrl, String openid, Integer scene) {
        if (docId == null) {
            return;
        }
        if (!StringUtils.hasText(mediaUrl) || !mediaUrl.startsWith("http")) {
            return;
        }
        if (!StringUtils.hasText(openid)) {
            log.warn("跳过内容安全审核：openid 为空，docId={}", docId);
            return;
        }

        Integer resolvedScene = scene != null ? scene : 1;
        WeChatMediaCheckAsyncRequest requestBody = new WeChatMediaCheckAsyncRequest();
        requestBody.setMediaUrl(mediaUrl);
        requestBody.setMediaType(2);
        requestBody.setScene(resolvedScene);
        requestBody.setOpenid(openid);

        WeChatMediaCheckAsyncResponse resp = callOnce(requestBody, false);
        if (resp == null) {
            return;
        }
        if (resp.getErrcode() != null && (resp.getErrcode() == 40001 || resp.getErrcode() == 40014 || resp.getErrcode() == 42001)) {
            weChatService.clearAccessTokenCache();
            resp = callOnce(requestBody, true);
        }

        if (resp == null) {
            return;
        }
        if (resp.getErrcode() != null && resp.getErrcode() == 0 && StringUtils.hasText(resp.getTraceId())) {
            redisTemplate.opsForValue().set(TRACE_TO_DOC_KEY_PREFIX + resp.getTraceId(), String.valueOf(docId), TRACE_TO_DOC_TTL);
        } else {
            log.warn("内容安全异步任务提交失败，docId={}, errcode={}, errmsg={}", docId, resp.getErrcode(), resp.getErrmsg());
        }
    }

    /**
     * 微信图片同步检测（立即返回是否违规）
     * 返回 true = 合规 / false = 违规
     */
    public boolean syncCheckImage(String imageUrl) {
        try {
            // 微信图片安全校验接口（同步版）
            String url = "https://api.weixin.qq.com/wxa/img_sec_check?access_token=" + weChatService.getAccessToken();

            // 下载图片转字节流
            byte[] imageBytes = restTemplate.getForObject(imageUrl, byte[].class);
            ByteArrayResource resource = new ByteArrayResource(imageBytes) {
                @Override
                public String getFilename() {
                    return "image.jpg";
                }
            };

            MultiValueMap<String, Object> map = new LinkedMultiValueMap<>();
            map.add("media", resource);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(map, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(url, request, Map.class);
            Map<String, Object> body = response.getBody();

            if (body == null) return false;
            Integer errcode = (Integer) body.get("errcode");

            // 87014 = 含有敏感内容
            if (errcode != null && errcode == 87014) {
                log.error("微信同步检测违规：errcode={}", errcode);
                return false;
            }
            return true;
        } catch (Exception e) {
            log.error("微信图片同步检测异常", e);
            return false;
        }
    }

    private WeChatMediaCheckAsyncResponse callOnce(WeChatMediaCheckAsyncRequest requestBody, boolean isRetry) {
        try {
            String accessToken = weChatService.getAccessToken();
            if (!StringUtils.hasText(accessToken)) {
                return null;
            }

            String url = String.format("https://api.weixin.qq.com/wxa/media_check_async?access_token=%s", accessToken);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<WeChatMediaCheckAsyncRequest> entity = new HttpEntity<>(requestBody, headers);

            String raw = restTemplate.postForObject(url, entity, String.class);
            if (!StringUtils.hasText(raw)) {
                return null;
            }
            WeChatMediaCheckAsyncResponse resp = objectMapper.readValue(raw, WeChatMediaCheckAsyncResponse.class);
            if (Boolean.TRUE.equals(isRetry)) {
                log.info("内容安全异步任务提交重试完成，errcode={}, traceId={}", resp.getErrcode(), resp.getTraceId());
            }
            return resp;
        } catch (Exception e) {
            log.warn("内容安全异步任务提交异常", e);
            return null;
        }
    }
}

