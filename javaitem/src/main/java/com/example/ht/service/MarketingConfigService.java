package com.example.ht.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.entity.MarketingConfig;
import com.example.ht.entity.MarketingConfigHistory;

public interface MarketingConfigService extends IService<MarketingConfig> {
    /**
     * 根据类型获取配置
     */
    MarketingConfig getByType(String type);

    /**
     * 更新配置并记录历史
     */
    boolean updateConfig(String type, String content, Integer isEnabled, String remark);

    /**
     * 获取历史记录
     */
    Page<MarketingConfigHistory> getHistory(String type, long current, long size);

    /**
     * 回滚到指定版本
     */
    boolean rollback(Long historyId);
}
