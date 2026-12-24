package com.example.ht.statement.service.impl;

import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.statement.entity.DailyStatement;
import com.example.ht.statement.mapper.DailyStatementMapper;
import com.example.ht.statement.service.DailyStatementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 自营每日对账单 Service 实现
 *
 * <p>生成流程（每个自营账户用户一条对账单）：
 * <ol>
 *   <li>取 wallet_account(account_type=1, status=1) 的自营账户用户；</li>
 *   <li>时间窗口取 [date 00:00, date+1 00:00)，用一条聚合 SQL 取成交额/成交单数/退款/成本/充值/提现/佣金/商品销售收入；</li>
 *   <li>取钱包快照（待结算 / 已结算待打款）；</li>
 *   <li>派生 profitAmount = goodsAmount - costAmount、
 *       fundInAmount = 充值 + 佣金 + 商品销售收入、fundOutAmount = 提现 + 退款、
 *       fundAdjustAmount = 资金加 - 资金减；</li>
 *   <li>按 (user_id, account_type, stat_date) 幂等 upsert。</li>
 * </ol>
 *
 * <p>资金类数据源已按 2026-09 真库体检换源（transaction_record 在本系统只有 21 行测试数据）：
 * 充值读 recharge_record、提现读 withdraw_record、佣金读 commission_record、退款读 refund_order、
 * 商品销售收入读 payment_order，详见 {@code DailyStatementMapper.xml} 顶部口径说明。
 *
 * <p>金额一律保留 2 位小数（HALF_UP）；金额单位统一为元。
 *
 * @author ht
 * @since 2026-09-11
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DailyStatementServiceImpl implements DailyStatementService {

    /** 自营账户类型（wallet_account.account_type = 1） */
    private static final int SELF_ACCOUNT_TYPE = 1;

    /** 对账单结算状态：0-待结算 */
    private static final int SETTLEMENT_STATUS_PENDING = 0;

    /** 每页最大条数，防止管理端一次拉全表 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 分页默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 账期入参格式 */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final DailyStatementMapper dailyStatementMapper;

    private final SystemConfigService systemConfigService;

    /** 生成时间配置异常告警只打一次（整点任务每小时执行，避免刷日志） */
    private final AtomicBoolean hourConfigWarned = new AtomicBoolean(false);

    @Override
    public int generateForDate(LocalDate date) {
        if (date == null) {
            log.warn("生成自营每日对账单失败：对账日期为空");
            return 0;
        }

        long startMillis = System.currentTimeMillis();
        LocalDateTime startTime = date.atStartOfDay();
        LocalDateTime endTime = date.plusDays(1).atStartOfDay();

        List<Long> userIds = dailyStatementMapper.selectSelfAccountUserIds();
        if (userIds == null || userIds.isEmpty()) {
            log.info("自营每日对账单生成结束：无自营账户用户，statDate={}", date);
            return 0;
        }

        int successCount = 0;
        int failCount = 0;
        for (Long userId : userIds) {
            if (userId == null) {
                continue;
            }
            try {
                DailyStatement statement = buildStatement(userId, date, startTime, endTime);
                // 说明：ON DUPLICATE KEY UPDATE 命中且数值未变化时受影响行数为 0，
                // 因此只要未抛异常即视为生成成功，避免重复执行时把成功误记成 0 条。
                dailyStatementMapper.upsertStatement(statement);
                successCount++;
            } catch (Exception e) {
                // 单个用户失败不影响整天生成
                failCount++;
                log.warn("生成自营对账单失败，跳过该用户：userId={}, statDate={}", userId, date, e);
            }
        }

        log.info("自营每日对账单生成结束：statDate={}, 自营用户数={}, 成功={}, 失败={}, 耗时={}ms",
                date, userIds.size(), successCount, failCount, System.currentTimeMillis() - startMillis);
        return successCount;
    }

    @Override
    public int generateForDateIfAbsent(LocalDate date) {
        if (date == null) {
            log.warn("生成自营每日对账单失败：对账日期为空");
            return 0;
        }

        Long existing = dailyStatementMapper.countStatements(null, date, date, 0, 1);
        if (existing != null && existing > 0) {
            log.info("自营对账单已存在，跳过生成：statDate={}, 已存在条数={}", date, existing);
            return 0;
        }

        // 多实例并发时这里可能同时判定"不存在"，但 upsert + 唯一键保证结果仍然幂等
        return generateForDate(date);
    }

    @Override
    public Map<String, Object> listStatements(Long userId, String startDate, String endDate, int page, int size) {
        int safePage = page < 1 ? 1 : page;
        int safeSize;
        if (size < 1) {
            safeSize = DEFAULT_PAGE_SIZE;
        } else {
            safeSize = Math.min(size, MAX_PAGE_SIZE);
        }

        LocalDate start = parseDate(startDate, "startDate");
        LocalDate end = parseDate(endDate, "endDate");
        int offset = (safePage - 1) * safeSize;

        Long totalValue = dailyStatementMapper.countStatements(userId, start, end, offset, safeSize);
        long total = totalValue == null ? 0L : totalValue;

        List<Map<String, Object>> list;
        if (total > 0) {
            List<Map<String, Object>> rows = dailyStatementMapper.selectStatementPage(userId, start, end, offset, safeSize);
            list = rows == null ? new ArrayList<Map<String, Object>>() : rows;
        } else {
            list = Collections.emptyList();
        }

        Map<String, Object> result = new HashMap<String, Object>(8);
        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("list", list);
        return result;
    }

    @Override
    public int getStatementHour() {
        String configValue = null;
        try {
            configValue = systemConfigService.getConfigValueByKey(DailyStatementService.CONFIG_KEY_STATEMENT_HOUR);
            if (configValue == null || configValue.trim().isEmpty()) {
                warnHourConfigOnce(configValue, null);
                return DailyStatementService.DEFAULT_STATEMENT_HOUR;
            }
            int hour = Integer.parseInt(configValue.trim());
            if (hour < 0 || hour > 23) {
                warnHourConfigOnce(configValue, null);
                return DailyStatementService.DEFAULT_STATEMENT_HOUR;
            }
            return hour;
        } catch (Exception e) {
            warnHourConfigOnce(configValue, e);
            return DailyStatementService.DEFAULT_STATEMENT_HOUR;
        }
    }

    // ==================== 内部方法 ====================

    /**
     * 组装单个用户某一天的对账单实体
     */
    private DailyStatement buildStatement(Long userId, LocalDate date,
                                          LocalDateTime startTime, LocalDateTime endTime) {
        List<Map<String, Object>> rows =
                dailyStatementMapper.selectStatementSourceRows(userId, startTime, endTime);
        Map<String, Object> source = (rows == null || rows.isEmpty()) ? null : rows.get(0);
        Map<String, Object> wallet = dailyStatementMapper.selectWalletSnapshot(userId);

        BigDecimal orderAmount = toAmount(valueOf(source, "orderAmount"));
        BigDecimal goodsAmount = toAmount(valueOf(source, "goodsAmount"));
        BigDecimal costAmount = toAmount(valueOf(source, "costAmount"));
        BigDecimal refundAmount = toAmount(valueOf(source, "refundAmount"));
        BigDecimal rechargeAmount = toAmount(valueOf(source, "rechargeAmount"));
        BigDecimal withdrawAmount = toAmount(valueOf(source, "withdrawAmount"));
        BigDecimal commissionAmount = toAmount(valueOf(source, "commissionAmount"));
        BigDecimal goodsIncomeAmount = toAmount(valueOf(source, "goodsIncomeAmount"));
        BigDecimal pendingSettlementAmount = toAmount(valueOf(wallet, "pendingSettlementAmount"));
        BigDecimal settledAmount = toAmount(valueOf(wallet, "settledAmount"));

        // 利润 = 商品成交额(order_item 口径) - 拿货价成本；成本高于成交额时为负，如实记录
        BigDecimal profitAmount = goodsAmount.subtract(costAmount).setScale(2, RoundingMode.HALF_UP);
        // 资金加 = 充值 + 佣金 + 商品销售收入（账户级流入合计，口径与管理端/卖家端一致）
        BigDecimal fundInAmount = rechargeAmount.add(commissionAmount).add(goodsIncomeAmount)
                .setScale(2, RoundingMode.HALF_UP);
        // 资金减 = 提现 + 退款
        BigDecimal fundOutAmount = withdrawAmount.add(refundAmount).setScale(2, RoundingMode.HALF_UP);
        // 资金加减 = 资金加 - 资金减
        BigDecimal fundAdjustAmount = fundInAmount.subtract(fundOutAmount).setScale(2, RoundingMode.HALF_UP);
        log.debug("对账单资金分量: userId={}, 充值={}, 佣金={}, 商品销售收入={}, 提现={}, 退款={}",
                userId, rechargeAmount, commissionAmount, goodsIncomeAmount, withdrawAmount, refundAmount);

        DailyStatement statement = new DailyStatement();
        statement.setStatDate(date);
        statement.setUserId(userId);
        statement.setAccountType(SELF_ACCOUNT_TYPE);
        statement.setOrderAmount(orderAmount);
        statement.setOrderCount(toInt(valueOf(source, "orderCount")));
        statement.setRefundAmount(refundAmount);
        statement.setCostAmount(costAmount);
        statement.setProfitAmount(profitAmount);
        statement.setRechargeAmount(rechargeAmount);
        statement.setWithdrawAmount(withdrawAmount);
        statement.setCommissionAmount(commissionAmount);
        statement.setFundInAmount(fundInAmount);
        statement.setFundOutAmount(fundOutAmount);
        statement.setFundAdjustAmount(fundAdjustAmount);
        statement.setPendingSettlementAmount(pendingSettlementAmount);
        statement.setSettledAmount(settledAmount);
        statement.setSettlementStatus(SETTLEMENT_STATUS_PENDING);
        // 备注：自动生成不写内容；upsert 会按 remark = VALUES(remark) 刷新，重算同一天会把备注置空
        statement.setRemark(null);
        return statement;
    }

    /**
     * 安全取 Map 中的值（Map 为空时返回 null，避免 NPE）
     */
    private Object valueOf(Map<String, Object> map, String key) {
        return map == null ? null : map.get(key);
    }

    /**
     * 解析账期字符串（yyyy-MM-dd）：空值/非法值都视为"不限制"，只记 warn
     */
    private LocalDate parseDate(String text, String fieldName) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim(), DATE_FORMATTER);
        } catch (Exception e) {
            log.warn("对账单查询参数 {} 格式非法（{}），已按不限制处理", fieldName, text);
            return null;
        }
    }

    /**
     * 生成时间配置异常时告警一次，避免整点任务每小时刷日志
     */
    private void warnHourConfigOnce(String rawValue, Exception cause) {
        if (hourConfigWarned.compareAndSet(false, true)) {
            if (cause == null) {
                log.warn("对账单生成时间配置 {}={} 为空或非法，已使用默认值 {} 点",
                        DailyStatementService.CONFIG_KEY_STATEMENT_HOUR, rawValue,
                        DailyStatementService.DEFAULT_STATEMENT_HOUR);
            } else {
                log.warn("读取对账单生成时间配置 {}={} 异常，已使用默认值 {} 点",
                        DailyStatementService.CONFIG_KEY_STATEMENT_HOUR, rawValue,
                        DailyStatementService.DEFAULT_STATEMENT_HOUR, cause);
            }
        }
    }

    /**
     * 任意对象转 BigDecimal（null / 非数字 → 0）
     */
    private static BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Long || value instanceof Integer
                || value instanceof Short || value instanceof Byte) {
            return BigDecimal.valueOf(((Number) value).longValue());
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    /**
     * 任意对象转金额（元）：统一保留 2 位小数，四舍五入
     */
    private static BigDecimal toAmount(Object value) {
        return toBigDecimal(value).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 任意对象转 int（null / 非数字 → 0）
     */
    private static int toInt(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
