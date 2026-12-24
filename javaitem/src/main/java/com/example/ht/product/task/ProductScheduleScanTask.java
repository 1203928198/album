package com.example.ht.product.task;

import com.example.ht.product.service.ProductScheduleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 商品定时上下架扫描任务（50.1-7）
 *
 * <p>每 30 秒扫描 sys_product_schedule 中到期待执行记录并执行上/下架
 * （动作执行体复用既有批量上/下架，含 docIndex/shop_stat/ES(Canal) 联动）。
 * Spring @Scheduled 开关沿用全局 app.scheduling.enabled（默认 true，
 * 见 SchedulingConfig），多实例并发安全由单条任务"条件认领"保证。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductScheduleScanTask {

    /** 单轮最多处理任务数 */
    private static final int SCAN_LIMIT = 100;

    private final ProductScheduleService productScheduleService;

    @Scheduled(fixedDelay = 30_000, initialDelay = 20_000)
    public void scanDueSchedules() {
        try {
            List<Long> dueIds = productScheduleService.findDueScheduleIds(SCAN_LIMIT);
            if (dueIds == null || dueIds.isEmpty()) {
                return;
            }
            log.info("[定时上下架] 本轮发现 {} 条到期待执行任务", dueIds.size());
            for (Long scheduleId : dueIds) {
                try {
                    productScheduleService.executeOne(scheduleId);
                } catch (Exception e) {
                    // 单条失败已回滚为待执行，下轮自动重试；不影响其余任务
                    log.warn("[定时上下架] 单条执行失败 scheduleId={}（下轮自动重试）", scheduleId, e);
                }
            }
        } catch (Exception e) {
            log.error("[定时上下架] 扫描任务异常", e);
        }
    }
}
