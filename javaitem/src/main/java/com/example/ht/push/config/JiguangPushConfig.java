package com.example.ht.push.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * 管理端可配的极光推送参数（落 system_config.jiguang_push_config）。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class JiguangPushConfig {
    private boolean enabled;
    private String appKey = "";
    private String masterSecret = "";
    private String apiUrl = "https://api.jpush.cn/v3/push";
}
