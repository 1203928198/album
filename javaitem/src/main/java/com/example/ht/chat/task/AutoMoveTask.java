package com.example.ht.chat.task;

import com.example.ht.chat.service.AutoMoveService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * @ClassName AutoMoveTask
 * @Description TODO
 * @Author xiaguqian
 * @Date 2026/4/30 21:06
 * @Version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoMoveTask {
    private final AutoMoveService autoMoveService;
    /**
     *@Author xiaguqian
     *@Date 2026/4/30 21:02
     * 自动搬家定时扫描由 moving-house 的 AutoMoveScanScheduler 统一负责。
     * 此处保留旧方法，不再注册定时任务，避免两个服务扫描同一批任务。
     *@Description TODO
     */
    public void checkAutoMoveTask() {
        try {
            autoMoveService.autoMove();
        } catch (Exception e) {
            log.error("自动搬家任务检查失败",e);
        }
    }
}
