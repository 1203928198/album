package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.entity.MarketingConfig;
import com.example.ht.entity.MarketingConfigHistory;
import com.example.ht.mapper.MarketingConfigHistoryMapper;
import com.example.ht.mapper.MarketingConfigMapper;
import com.example.ht.service.MarketingConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
@RequiredArgsConstructor
public class MarketingConfigServiceImpl extends ServiceImpl<MarketingConfigMapper, MarketingConfig> implements MarketingConfigService {

    private final MarketingConfigHistoryMapper historyMapper;

    @Override
    public MarketingConfig getByType(String type) {
        return getOne(new LambdaQueryWrapper<MarketingConfig>().eq(MarketingConfig::getConfigType, type));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateConfig(String type, String content, Integer isEnabled, String remark) {
        MarketingConfig config = getByType(type);
        if (config == null) {
            config = new MarketingConfig();
            config.setConfigType(type);
            config.setConfigContent(content);
            config.setIsEnabled(isEnabled != null ? isEnabled : 1);
            config.setVersion(1);
            save(config);
        } else {
            config.setConfigContent(content);
            if (isEnabled != null) {
                config.setIsEnabled(isEnabled);
            }
            config.setVersion(config.getVersion() + 1);
            updateById(config);
        }

        // 记录历史
        MarketingConfigHistory history = new MarketingConfigHistory();
        history.setConfigId(config.getId());
        history.setConfigType(type);
        history.setConfigContent(content);
        history.setVersion(config.getVersion());
        history.setRemark(remark);
        historyMapper.insert(history);

        return true;
    }

    @Override
    public Page<MarketingConfigHistory> getHistory(String type, long current, long size) {
        Page<MarketingConfigHistory> page = new Page<>(current, size);
        return historyMapper.selectPage(page, new LambdaQueryWrapper<MarketingConfigHistory>()
                .eq(MarketingConfigHistory::getConfigType, type)
                .orderByDesc(MarketingConfigHistory::getVersion));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean rollback(Long historyId) {
        MarketingConfigHistory history = historyMapper.selectById(historyId);
        if (history == null) {
            return false;
        }

        MarketingConfig config = getById(history.getConfigId());
        if (config == null) {
            return false;
        }

        config.setConfigContent(history.getConfigContent());
        config.setVersion(config.getVersion() + 1);
        updateById(config);

        // 再次记录历史
        MarketingConfigHistory newHistory = new MarketingConfigHistory();
        newHistory.setConfigId(config.getId());
        newHistory.setConfigType(config.getConfigType());
        newHistory.setConfigContent(config.getConfigContent());
        newHistory.setVersion(config.getVersion());
        newHistory.setRemark("回滚自版本 " + history.getVersion());
        historyMapper.insert(newHistory);

        return true;
    }
}
