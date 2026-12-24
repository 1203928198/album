package com.example.ht.push.config;

import com.example.ht.config.JiguangPushProperties;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.mapper.SystemConfigMapper;
import com.example.ht.newdata.service.SystemConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;

@Service
@RequiredArgsConstructor
public class JiguangPushConfigService {

    public static final String KEY = "jiguang_push_config";
    private static final String MASK = "****";

    private final SystemConfigMapper mapper;
    private final SystemConfigService configs;
    private final ObjectMapper json;
    private final JiguangPushProperties ymlProperties;

    public JiguangPushConfig load() {
        SystemConfig row = mapper.findByConfigKey(KEY);
        if (row == null || !StringUtils.hasText(row.getConfigValue())) {
            return fromYml();
        }
        try {
            JiguangPushConfig stored = json.readValue(row.getConfigValue(), JiguangPushConfig.class);
            if (stored == null) {
                return fromYml();
            }
            if (!StringUtils.hasText(stored.getApiUrl())) {
                stored.setApiUrl("https://api.jpush.cn/v3/push");
            }
            return stored;
        } catch (Exception e) {
            throw new IllegalStateException("极光推送配置格式无效", e);
        }
    }

    public JiguangPushConfig getForAdmin() {
        JiguangPushConfig c = load();
        if (StringUtils.hasText(c.getMasterSecret())) {
            c.setMasterSecret(MASK);
        }
        return c;
    }

    public JiguangPushConfig effective() {
        SystemConfig row = mapper.findByConfigKey(KEY);
        JiguangPushConfig cfg = (row == null || !StringUtils.hasText(row.getConfigValue()))
                ? fromYml() : load();
        if (!StringUtils.hasText(cfg.getAppKey()) && ymlProperties != null) {
            cfg.setAppKey(ymlProperties.getAppKey());
        }
        if (!StringUtils.hasText(cfg.getMasterSecret()) && ymlProperties != null) {
            cfg.setMasterSecret(ymlProperties.getMasterSecret());
        }
        if (!StringUtils.hasText(cfg.getApiUrl())) {
            cfg.setApiUrl(ymlProperties != null && StringUtils.hasText(ymlProperties.getApiUrl())
                    ? ymlProperties.getApiUrl() : "https://api.jpush.cn/v3/push");
        }
        return cfg;
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(JiguangPushConfig incoming) {
        if (incoming == null) {
            throw new BusinessException(400, "配置不能为空");
        }
        JiguangPushConfig old = load();
        if (MASK.equals(incoming.getMasterSecret())) {
            incoming.setMasterSecret(old.getMasterSecret());
        }
        if (incoming.getAppKey() != null) {
            incoming.setAppKey(incoming.getAppKey().trim());
        }
        if (incoming.getMasterSecret() != null) {
            incoming.setMasterSecret(incoming.getMasterSecret().trim());
        }
        if (incoming.getApiUrl() != null) {
            incoming.setApiUrl(incoming.getApiUrl().trim());
        }
        if (!StringUtils.hasText(incoming.getApiUrl())) {
            incoming.setApiUrl("https://api.jpush.cn/v3/push");
        }
        if (incoming.isEnabled() && (!StringUtils.hasText(incoming.getAppKey())
                || !StringUtils.hasText(incoming.getMasterSecret()))) {
            throw new BusinessException(400, "启用极光推送时请填写 AppKey 和 MasterSecret");
        }
        SystemConfig row = new SystemConfig();
        row.setConfigKey(KEY);
        row.setName("极光推送配置");
        row.setGroupData(18);
        row.setConfigDesc("APP 极光推送开关与 API 参数");
        try {
            row.setConfigValue(json.writeValueAsString(incoming));
        } catch (Exception e) {
            throw new IllegalStateException("极光推送配置序列化失败", e);
        }
        if (!configs.updateSystemConfigBatch(Collections.singletonList(row))) {
            throw new IllegalStateException("极光推送配置保存失败");
        }
    }

    private JiguangPushConfig fromYml() {
        JiguangPushConfig c = new JiguangPushConfig();
        if (ymlProperties == null) {
            return c;
        }
        c.setEnabled(ymlProperties.isEnabled());
        c.setAppKey(ymlProperties.getAppKey() == null ? "" : ymlProperties.getAppKey());
        c.setMasterSecret(ymlProperties.getMasterSecret() == null ? "" : ymlProperties.getMasterSecret());
        c.setApiUrl(StringUtils.hasText(ymlProperties.getApiUrl())
                ? ymlProperties.getApiUrl() : "https://api.jpush.cn/v3/push");
        return c;
    }
}
