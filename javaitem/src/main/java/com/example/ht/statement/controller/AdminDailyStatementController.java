package com.example.ht.statement.controller;

import com.example.ht.common.Result;
import com.example.ht.statement.service.DailyStatementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

/**
 * 管理端 - 自营每日对账单接口
 *
 * <p>接口清单：
 * <ul>
 *   <li>GET  /admin/daily-statement/list?userId=&amp;startDate=&amp;endDate=&amp;page=1&amp;size=10</li>
 *   <li>GET  /admin/daily-statement/hour</li>
 *   <li>POST /admin/daily-statement/generate?date=yyyy-MM-dd（date 为空则生成昨天）</li>
 * </ul>
 *
 * <p>说明：本控制器沿用 {@code /admin/statistics/dashboard} 的做法，不接入 AdminPermissionUtil 权限校验。
 *
 * @author ht
 * @since 2026-09-11
 */
@Slf4j
@RestController
@RequestMapping("/admin/daily-statement")
@RequiredArgsConstructor
public class AdminDailyStatementController {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final DailyStatementService dailyStatementService;

    /**
     * 对账单分页列表
     *
     * @param userId    用户ID（可选）
     * @param startDate 起始账期 yyyy-MM-dd（可选）
     * @param endDate   结束账期 yyyy-MM-dd（可选）
     * @param page      页码，默认 1
     * @param size      每页条数，默认 10（上限 100）
     */
    @GetMapping("/list")
    public Result<Map<String, Object>> list(@RequestParam(required = false) Long userId,
                                            @RequestParam(required = false) String startDate,
                                            @RequestParam(required = false) String endDate,
                                            @RequestParam(defaultValue = "1") Integer page,
                                            @RequestParam(defaultValue = "10") Integer size) {
        log.info("查询自营每日对账单列表，userId={}, startDate={}, endDate={}, page={}, size={}",
                userId, startDate, endDate, page, size);
        try {
            int safePage = page == null ? 1 : page;
            int safeSize = size == null ? 10 : size;
            Map<String, Object> data =
                    dailyStatementService.listStatements(userId, startDate, endDate, safePage, safeSize);
            return Result.success(data);
        } catch (Exception e) {
            log.error("查询自营每日对账单列表失败，userId={}, startDate={}, endDate={}", userId, startDate, endDate, e);
            return Result.error("查询自营每日对账单列表失败：" + e.getMessage());
        }
    }

    /**
     * 查询当前配置的对账单生成小时（0-23，默认 2）
     */
    @GetMapping("/hour")
    public Result<Map<String, Object>> hour() {
        try {
            int hour = dailyStatementService.getStatementHour();
            log.info("查询自营对账单生成时间配置：{} 点", hour);
            Map<String, Object> data = new HashMap<String, Object>(4);
            data.put("hour", hour);
            return Result.success(data);
        } catch (Exception e) {
            log.error("查询自营对账单生成时间配置失败", e);
            return Result.error("查询自营对账单生成时间配置失败：" + e.getMessage());
        }
    }

    /**
     * 手工（重）生成某日对账单
     *
     * @param date 对账日期 yyyy-MM-dd，为空则生成昨天
     */
    @PostMapping("/generate")
    public Result<Map<String, Object>> generate(@RequestParam(required = false) String date) {
        LocalDate statDate;
        if (date == null || date.trim().isEmpty()) {
            statDate = LocalDate.now().minusDays(1);
        } else {
            try {
                statDate = LocalDate.parse(date.trim(), DATE_FORMATTER);
            } catch (DateTimeParseException e) {
                log.warn("手工生成自营对账单失败：日期格式非法，date={}", date);
                return Result.error("日期格式非法，请使用 yyyy-MM-dd");
            }
        }

        log.info("手工生成自营每日对账单，statDate={}", statDate);
        try {
            int count = dailyStatementService.generateForDate(statDate);
            Map<String, Object> data = new HashMap<String, Object>(4);
            data.put("date", statDate.toString());
            data.put("count", count);
            return Result.success(data);
        } catch (Exception e) {
            log.error("手工生成自营对账单失败，statDate={}", statDate, e);
            return Result.error("手工生成自营对账单失败：" + e.getMessage());
        }
    }
}
