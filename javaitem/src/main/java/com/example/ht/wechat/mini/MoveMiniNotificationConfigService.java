package com.example.ht.wechat.mini;

import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.mapper.SystemConfigMapper;
import com.example.ht.newdata.service.SystemConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.Collections;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MoveMiniNotificationConfigService {
    public static final String KEY = "move_mini_notify_config";
    private final SystemConfigMapper mapper;
    private final SystemConfigService configs;
    private final ObjectMapper json;

    private ObjectNode stored() {
        SystemConfig row = mapper.findByConfigKey(KEY);
        if (row == null || !StringUtils.hasText(row.getConfigValue())) return json.createObjectNode();
        try { return (ObjectNode) json.readTree(row.getConfigValue()); }
        catch (Exception e) { throw new IllegalStateException("小程序搬家通知配置格式无效", e); }
    }
    public MoveMiniNotificationConfig get() {
        try { return json.treeToValue(stored(), MoveMiniNotificationConfig.class); }
        catch (Exception e) { throw new IllegalStateException("小程序搬家通知配置读取失败", e); }
    }
    public String internalToken() { return stored().path("internalToken").asText(""); }

    @Transactional(rollbackFor = Exception.class)
    public void save(MoveMiniNotificationConfig config) {
        if (config == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "配置不能为空");
        if (config.getTemplateId() != null) config.setTemplateId(config.getTemplateId().trim());
        if (config.getDateField() != null) config.setDateField(config.getDateField().trim());
        if (config.getTextField() != null) config.setTextField(config.getTextField().trim());
        try { config.validate(); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage()); }
        String token = internalToken();
        if (!StringUtils.hasText(token)) token = UUID.randomUUID().toString() + UUID.randomUUID();
        ObjectNode value = json.valueToTree(config);
        // 服务间凭据由后台生成，不返回管理端或小程序。
        value.put("internalToken", token);
        SystemConfig row = new SystemConfig();
        row.setConfigKey(KEY); row.setName("小程序搬家通知配置"); row.setGroupData(40);
        row.setConfigValue(value.toString());
        if (!configs.updateSystemConfigBatch(Collections.singletonList(row)))
            throw new IllegalStateException("小程序搬家通知配置保存失败");
    }
}
