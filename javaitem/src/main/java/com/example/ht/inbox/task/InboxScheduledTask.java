package com.example.ht.inbox.task;

import com.example.ht.inbox.service.InboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 信箱定时任务
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InboxScheduledTask {

    private final InboxService inboxService;

    /**
     * 每天凌晨清理过期消息
     */
    @Scheduled(cron = "0 0 0 * * ?")
    public void cleanExpiredItems() {
        log.info("开始清理过期消息");
        int count = inboxService.cleanExpiredItems();
        log.info("清理完成，共清理 {} 条过期消息", count);
    }
}