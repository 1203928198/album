package com.example.ht.shopstat.task;

import com.example.ht.shopstat.alert.ShopStatAlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 店铺统计告警巡检任务。
 *
 * <p>每分钟检查一次业务队列堆积、死信队列积压与 ES 统计链路健康，
 * 超阈值由 {@link ShopStatAlertService} 冷却节流后打 ERROR 日志告警。
 * 每日漂移店铺数告警由对账逻辑在对账完成后同步触发。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShopStatAlertTask {

    private final ShopStatAlertService alertService;

    @Scheduled(fixedDelay = 60000)
    public void monitor() {
        alertService.checkMqBacklog();
        alertService.checkDeadQueue();
        alertService.checkEsHealth();
    }
}
