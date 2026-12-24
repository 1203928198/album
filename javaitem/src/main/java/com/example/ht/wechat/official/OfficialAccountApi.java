package com.example.ht.wechat.official;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.*;

@Component
public class OfficialAccountApi {
    private final OfficialAccountProperties properties;
    private final RestTemplate http;
    private final ObjectMapper json;
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.data.redis.core.StringRedisTemplate redis;
    private String cachedToken;
    private String cachedCredentials;
    private String tokenCacheKey;
    private long expiresAt;

    public OfficialAccountApi(OfficialAccountProperties properties, RestTemplateBuilder builder, ObjectMapper json) {
        this.properties=properties;
        this.http=builder.setConnectTimeout(Duration.ofSeconds(2)).setReadTimeout(Duration.ofSeconds(3)).build();
        this.json=json;
    }

    private String base() { return properties.getApiBaseUrl().replaceAll("/+$", ""); }

    private synchronized String accessToken() {
        String appId=properties.getAppId(), secret=properties.getAppSecret();
        if (!StringUtils.hasText(appId) || !StringUtils.hasText(secret))throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"公众号AppID/AppSecret未配置");
        String credentials=org.springframework.util.DigestUtils.md5DigestAsHex((appId+"\n"+secret).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        tokenCacheKey="wechat:official:access-token:"+credentials;
        if(redis!=null){String token=redis.opsForValue().get(tokenCacheKey);if(StringUtils.hasText(token))return token;}
        else if(credentials.equals(cachedCredentials) && StringUtils.hasText(cachedToken) && System.currentTimeMillis()<expiresAt)return cachedToken;
        JsonNode result=read(http.getForObject(base()+"/cgi-bin/token?grant_type=client_credential&appid={id}&secret={secret}",String.class,appId,secret));
        check(result);
        String token=result.path("access_token").asText();
        long seconds=result.path("expires_in").asLong();
        if (!StringUtils.hasText(token) || seconds<=60) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"微信返回的公众号令牌无效");
        if(redis!=null)redis.opsForValue().set(tokenCacheKey,token,Duration.ofSeconds(seconds-60));
        cachedCredentials=credentials;cachedToken=token; expiresAt=System.currentTimeMillis()+(seconds-60)*1000;
        return token;
    }

    public JsonNode userInfo(String openId) {
        JsonNode result=read(http.getForObject(base()+"/cgi-bin/user/info?access_token={token}&openid={id}&lang=zh_CN",String.class,accessToken(),openId));
        check(result);
        return result;
    }

    public JsonNode send(String openId, OfficialTemplateMessage message) {
        Map<String,Object> payload=new LinkedHashMap<>();
        payload.put("touser",openId);payload.put("template_id",message.getTemplateId());payload.put("data",message.getData());
        if(StringUtils.hasText(message.getUrl()))payload.put("url",message.getUrl());
        if(message.getMiniprogram()!=null && !message.getMiniprogram().isEmpty())payload.put("miniprogram",message.getMiniprogram());
        HttpHeaders headers=new HttpHeaders();headers.setContentType(MediaType.APPLICATION_JSON);
        JsonNode result=read(http.postForObject(base()+"/cgi-bin/message/template/send?access_token={token}",new HttpEntity<>(payload,headers),String.class,accessToken()));
        // 缺少errcode或msgid也不能认定发送成功；超时不自动重发，避免重复通知。
        if (!result.has("errcode")) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"微信消息响应缺少结果码");
        check(result);
        if(!result.has("msgid"))throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"微信消息响应缺少消息编号");
        return result;
    }

    private JsonNode read(String body) {
        try { JsonNode result=json.readTree(body); if(result==null || !result.isObject())throw new IllegalArgumentException();return result; }
        catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"微信公众号响应格式无效");}
    }
    private void check(JsonNode result) {
        int code=result.path("errcode").asInt(0);
        if(code!=0){
            if(code==40001 || code==40014 || code==42001){synchronized(this){cachedToken=null;expiresAt=0;if(redis!=null && tokenCacheKey!=null)redis.delete(tokenCacheKey);}}
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"微信公众号接口失败，errcode="+code);
        }
    }
}
