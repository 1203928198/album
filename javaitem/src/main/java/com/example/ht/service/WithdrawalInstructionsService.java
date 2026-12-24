package com.example.ht.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.dto.WithdrawalInstructionsConfigDTO;
import com.example.ht.dto.WithdrawalInstructionsPopupDTO;
import com.example.ht.mapper.WithdrawalInstructionsDisplayMapper;
import org.springframework.util.StringUtils;
import java.util.Objects;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class WithdrawalInstructionsService {
    public static final String SELF_KEY = "self_withdraw_instructions";
    public static final String COMMISSION_KEY = "commission_withdraw_instructions";
    public static final String SELF_ENABLED_KEY = "self_withdraw_popup_enabled";
    public static final String COMMISSION_ENABLED_KEY = "commission_withdraw_popup_enabled";
    public static final String SELF_FREQUENCY_KEY = "self_withdraw_popup_frequency";
    public static final String COMMISSION_FREQUENCY_KEY = "commission_withdraw_popup_frequency";
    private final SystemConfigService systemConfigService;
    private final WithdrawalInstructionsDisplayMapper displayMapper;

    public WithdrawalInstructionsPopupDTO getPopup(Long userId, int accountType) {
        String content = getInstructions(accountType);
        boolean showPopup = StringUtils.hasText(content)
                && ("ALWAYS".equals(getFrequency(accountType)) || displayMapper.countShown(userId, accountType) == 0);
        return new WithdrawalInstructionsPopupDTO(content, showPopup);
    }

    public void markShown(Long userId, int accountType) {
        String frequency = getFrequency(accountType);
        if (!"ALWAYS".equals(frequency) && StringUtils.hasText(getInstructions(accountType))) {
            displayMapper.markShown(userId, accountType, frequency);
        }
    }

    public void clearLoginShown(Long userId) {
        displayMapper.clearLoginShown(userId);
    }

    private String getFrequency(int accountType) {
        String value = systemConfigService.getConfigValueByKey(accountType == 2 ? COMMISSION_FREQUENCY_KEY : SELF_FREQUENCY_KEY);
        return value == null ? "ALWAYS" : value;
    }

    public String getInstructions(int accountType) {
        if (!isEnabled(accountType)) return "";
        return getStoredInstructions(accountType);
    }

    public WithdrawalInstructionsConfigDTO getConfig() {
        WithdrawalInstructionsConfigDTO config = new WithdrawalInstructionsConfigDTO();
        config.setSelfEnabled(isEnabled(1));
        config.setCommissionEnabled(isEnabled(2));
        config.setSelfInstructions(getStoredInstructions(1));
        config.setCommissionInstructions(getStoredInstructions(2));
        config.setSelfFrequency(getFrequency(1));
        config.setCommissionFrequency(getFrequency(2));
        return config;
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveConfig(WithdrawalInstructionsConfigDTO config) {
        WithdrawalInstructionsConfigDTO previous = getConfig();
        boolean selfChanged = !Objects.equals(previous.getSelfEnabled(), config.getSelfEnabled())
                || !Objects.equals(previous.getSelfInstructions(), config.getSelfInstructions())
                || !Objects.equals(previous.getSelfFrequency(), config.getSelfFrequency());
        boolean commissionChanged = !Objects.equals(previous.getCommissionEnabled(), config.getCommissionEnabled())
                || !Objects.equals(previous.getCommissionInstructions(), config.getCommissionInstructions())
                || !Objects.equals(previous.getCommissionFrequency(), config.getCommissionFrequency());
        upsert(SELF_KEY, config.getSelfInstructions());
        upsert(COMMISSION_KEY, config.getCommissionInstructions());
        upsert(SELF_ENABLED_KEY, config.getSelfEnabled().toString());
        upsert(COMMISSION_ENABLED_KEY, config.getCommissionEnabled().toString());
        upsert(SELF_FREQUENCY_KEY, config.getSelfFrequency());
        upsert(COMMISSION_FREQUENCY_KEY, config.getCommissionFrequency());
        if (selfChanged) displayMapper.clearType(1);
        if (commissionChanged) displayMapper.clearType(2);
    }

    private boolean isEnabled(int accountType) {
        String key = accountType == 2 ? COMMISSION_ENABLED_KEY : SELF_ENABLED_KEY;
        return !"false".equalsIgnoreCase(systemConfigService.getConfigValueByKey(key));
    }

    private String getStoredInstructions(int accountType) {
        String value = systemConfigService.getConfigValueByKey(accountType == 2 ? COMMISSION_KEY : SELF_KEY);
        if (value != null) return value;
        return accountType == 2
                ? "1. 佣金提现将直接打款至您的微信零钱\n2. 单笔提现金额不能低于0.1元\n3. 提现申请提交后一般即时到账\n4. 提现申请提交后不可撤销，请确认无误后操作"
                : "1. 自营提现将打款至您绑定的银行卡\n2. 提现申请预计1-3个工作日内处理完成\n3. 单笔提现金额不能低于0.1元\n4. 每日最多可提现3次，节假日顺延";
    }

    private void upsert(String key, String value) {
        SystemConfig item = systemConfigService.getOne(
                new LambdaQueryWrapper<SystemConfig>().eq(SystemConfig::getConfigKey, key));
        if (item == null) {
            item = new SystemConfig();
            item.setConfigKey(key);
            item.setConfigValue(value);
            item.setCreateTime(LocalDateTime.now());
            item.setUpdateTime(LocalDateTime.now());
            if (!systemConfigService.addSystemConfig(item)) throw new IllegalStateException("保存提现说明配置失败: " + key);
        } else {
            item.setConfigValue(value);
            item.setUpdateTime(LocalDateTime.now());
            if (!systemConfigService.updateSystemConfig(item)) throw new IllegalStateException("更新提现说明配置失败: " + key);
        }
    }
}
