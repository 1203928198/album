package com.example.ht.storage.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.storage.entity.StorageAutoCleanupConfig;
import com.example.ht.storage.mapper.AutoCleanupConfigMapper;
import com.example.ht.storage.service.UserStorageService;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 自动清理定时任务
 * 每天凌晨3点执行，检查需要自动清理的用户
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoCleanupTask {

    private final AutoCleanupConfigMapper configMapper;
    private final UserStorageService storageService;

    @Scheduled(cron = "0 0 3 * * ?")
    public void executeAutoCleanup() {
        log.info("开始执行自动清理任务");

        List<StorageAutoCleanupConfig> configs = configMapper.selectList(
                new LambdaQueryWrapper<StorageAutoCleanupConfig>()
                        .eq(StorageAutoCleanupConfig::getEnabled, true)
        );

        int successCount = 0;
        int failCount = 0;

        for (StorageAutoCleanupConfig config : configs) {
            try {
                // 检查是否到达清理间隔
                if (config.getLastCleanupTime() != null) {
                    LocalDateTime nextCleanup = config.getLastCleanupTime()
                            .plusDays(config.getCleanupIntervalDays());
                    if (LocalDateTime.now().isBefore(nextCleanup)) {
                        continue;
                    }
                }

                List<Long> excludeIds = null;
                if (config.getExcludeProductIds() != null) {
                    excludeIds = JSONUtil.toList(config.getExcludeProductIds(), Long.class);
                }

                // 按类别清理（新配置）；类别为空时走旧逻辑（按保留月数清理图文），保持存量兼容
                List<String> categories = null;
                if (config.getCleanupCategories() != null && !config.getCleanupCategories().isEmpty()) {
                    try {
                        categories = JSONUtil.toList(config.getCleanupCategories(), String.class);
                    } catch (Exception e) {
                        log.warn("用户 {} 定时清理类别解析失败，回退旧逻辑", config.getUserId(), e);
                    }
                }

                if (categories != null && !categories.isEmpty()) {
                    int noViewMonths = config.getNoViewMonths() != null ? config.getNoViewMonths() : 6;
                    storageService.oneClickCleanupByCategories(
                            config.getUserId(), categories, noViewMonths, excludeIds);
                } else {
                    storageService.oneClickCleanup(
                            config.getUserId(),
                            config.getRetainMonths(),
                            excludeIds
                    );
                }

                // 更新最后清理时间
                config.setLastCleanupTime(LocalDateTime.now());
                configMapper.updateById(config);

                successCount++;
                log.info("用户 {} 自动清理完成", config.getUserId());
            } catch (Exception e) {
                failCount++;
                log.error("用户 {} 自动清理失败", config.getUserId(), e);
            }
        }

        log.info("自动清理任务执行完毕: 总计{}个用户, 成功{}, 失败{}", configs.size(), successCount, failCount);
    }
}
