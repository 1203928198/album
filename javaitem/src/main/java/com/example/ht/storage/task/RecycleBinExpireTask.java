package com.example.ht.storage.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.storage.entity.StorageRecycleBin;
import com.example.ht.storage.mapper.RecycleBinMapper;
import com.example.ht.storage.service.UserStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 回收站过期自动清理定时任务
 * 每天凌晨4点执行，永久删除已过期（超过30天）的回收站记录及其对应的COS文件
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecycleBinExpireTask {

    private final RecycleBinMapper recycleBinMapper;
    private final UserStorageService storageService;

    @Scheduled(cron = "0 0 4 * * ?")
    public void cleanupExpiredRecycleBinItems() {
        log.info("【回收站过期清理】开始执行");

        // 查询进入回收站超过30天的记录
        LocalDateTime threshold = LocalDateTime.now().minusDays(30);
        List<StorageRecycleBin> expiredItems = recycleBinMapper.selectList(
                new LambdaQueryWrapper<StorageRecycleBin>()
                        .le(StorageRecycleBin::getCreateTime, threshold)
        );

        if (expiredItems.isEmpty()) {
            log.info("【回收站过期清理】没有过期的回收站记录");
            return;
        }

        log.info("【回收站过期清理】发现{}条过期记录", expiredItems.size());

        // 按用户分组处理
        Map<Long, List<StorageRecycleBin>> userGroups = expiredItems.stream()
                .collect(Collectors.groupingBy(StorageRecycleBin::getUserId));

        int totalCleaned = 0;
        int failCount = 0;

        for (Map.Entry<Long, List<StorageRecycleBin>> entry : userGroups.entrySet()) {
            Long userId = entry.getKey();
            List<Long> recycleBinIds = entry.getValue().stream()
                    .map(StorageRecycleBin::getId)
                    .collect(Collectors.toList());

            try {
                // 调用永久删除（会删除COS文件 + 物理删除sys_doc + 删除回收站记录）
                storageService.permanentDelete(userId, recycleBinIds);
                totalCleaned += recycleBinIds.size();
                log.info("【回收站过期清理】用户{}清理{}条过期记录", userId, recycleBinIds.size());
            } catch (Exception e) {
                failCount += recycleBinIds.size();
                log.error("【回收站过期清理】用户{}清理失败", userId, e);
            }
        }

        log.info("【回收站过期清理】执行完毕: 总计{}条, 成功{}条, 失败{}条",
                expiredItems.size(), totalCleaned, failCount);
    }
}
