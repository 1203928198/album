package com.example.ht.statement.task;

import com.example.ht.statement.service.DailyStatementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 自营每日对账单定时任务
 *
 * <p>执行规则：
 * <ul>
 *   <li>cron = "0 0 * * * ?"：每小时整点执行一次；</li>
 *   <li>生成时间点由 system_config 的 {@code daily_statement_hour} 动态控制（小时，0-23，默认 2 点），
 *       改配置立即生效、无需重启；</li>
 *   <li>当前小时早于配置小时则直接跳过（debug 日志），
 *       因此每天在配置时间点之后第一次整点执行时，生成"前一天"的对账单
 *       （例如配置 2 点 → 02:00 生成昨天，服务在 09:00 才启动也能在 10:00 补生成）；</li>
 *   <li>某天已生成过的对账单不会重复生成（generateForDateIfAbsent）；</li>
 *   <li>整段逻辑 try/catch，任何异常只记 error，绝不向上抛出影响调度线程，
 *       避免一次异常导致该任务被后续调度跳过。</li>
 * </ul>
 *
 * <p>手工补/重生成请调用管理端接口 {@code POST /admin/daily-statement/generate}。
 *
 * @author ht
 * @since 2026-09-11
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DailyStatementTask {

    private final DailyStatementService dailyStatementService;

    /**
     * 每小时整点检查一次：到达配置小时之后生成前一天的自营对账单
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void generateDailyStatements() {
        try {
            int hour = dailyStatementService.getStatementHour();
            int currentHour = LocalTime.now().getHour();
            if (currentHour < hour) {
                log.debug("未到自营对账单生成时间（配置 {} 点，当前 {} 点），本次跳过", hour, currentHour);
                return;
            }

            LocalDate statDate = LocalDate.now().minusDays(1);
            int count = dailyStatementService.generateForDateIfAbsent(statDate);
            log.info("自营每日对账单任务执行完毕：statDate={}, 本次生成用户数={}", statDate, count);
        } catch (Exception e) {
            log.error("自营每日对账单任务执行失败", e);
        }
    }
}
