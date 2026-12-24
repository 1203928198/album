package com.example.ht.chat.task;

import com.example.ht.chat.service.ChatConnectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 聊天连接维护定时任务
 * 负责心跳超时检测和ACK记录清理
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatConnectionMaintenanceTask {
    
    private final ChatConnectionService connectionService;
    
    /**
     * 每30秒执行一次心跳超时检测
     * 检测超过90秒未心跳的连接并强制断开
     */
    @Scheduled(cron = "0/30 * * * * ?")
    public void processHeartbeatTimeout() {
        try {
            connectionService.processHeartbeatTimeout();
            log.debug("心跳超时检测任务执行完成");
        } catch (Exception e) {
            log.error("心跳超时检测任务执行失败", e);
        }
    }
    
    /**
     * 每10分钟执行一次ACK记录清理
     * 清理超过10分钟的过期ACK记录
     */
    @Scheduled(cron = "0 0/10 * * * ?")
    public void cleanupExpiredAckRecords() {
        try {
            connectionService.cleanupExpiredAckRecords();
            log.debug("ACK记录清理任务执行完成");
        } catch (Exception e) {
            log.error("ACK记录清理任务执行失败", e);
        }
    }
}