package com.example.ht.wechat.mini;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import org.springframework.util.StringUtils;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MoveMiniNotificationConfig {
    private boolean enabled;
    private String templateId = "";
    private String dateField = "time2";
    private String textField = "thing4";

    public void validate() {
        if (!enabled) return;
        if (!StringUtils.hasText(templateId)) throw new IllegalArgumentException("请填写订阅消息模板 ID");
        if (dateField == null || !dateField.matches("time[1-9][0-9]*"))
            throw new IllegalArgumentException("通知日期字段名应为 time 加数字，例如 time2");
        if (textField == null || !textField.matches("thing[1-9][0-9]*"))
            throw new IllegalArgumentException("通知文案字段名应为 thing 加数字，例如 thing4");
    }
}
