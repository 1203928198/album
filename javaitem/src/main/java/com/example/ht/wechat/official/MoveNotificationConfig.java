package com.example.ht.wechat.official;
import lombok.Data;
import java.util.LinkedHashMap;
import java.util.Map;
@Data
public class MoveNotificationConfig {
 private boolean enabled;
 private String appId;
 private String appSecret;
 private String originalId;
 private String callbackToken;
 private String encodingAesKey;
 private String internalToken;
 private String javaitemBaseUrl = "http://127.0.0.1:9999/api";
 private String templateId;
 private String url;
 private String miniProgramAppId;
 private String miniProgramPagePath;
 private Map<String,String> fields = new LinkedHashMap<>();
}
