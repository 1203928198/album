package com.example.ht.statement.service;

import java.time.LocalDate;
import java.util.Map;

/**
 * 自营每日对账单 Service
 *
 * <p>数据来源与口径见 {@code DailyStatementMapper.xml}；本接口只负责编排：
 * 取自营账户用户 → 取当日源数据 + 钱包快照 → 计算派生指标 → 幂等落库。
 *
 * @author ht
 * @since 2026-09-11
 */
public interface DailyStatementService {

    /**
     * 对账单生成时间配置键（system_config.config_key）
     * 取值 0-23 的小时数，默认 2 点；改配置无需重启即可生效
     */
    String CONFIG_KEY_STATEMENT_HOUR = "daily_statement_hour";

    /**
     * 对账单生成时间默认值（小时）
     */
    int DEFAULT_STATEMENT_HOUR = 2;

    /**
     * 生成（或重算）某一天的自营对账单
     *
     * <p>对每个自营账户用户：窗口取该日 [00:00, 次日 00:00)，
     * 计算 profitAmount = 商品成交额 - 拿货价成本、fundAdjustAmount = 资金加 - 资金减，
     * 并按 (user_id, account_type, stat_date) 幂等 upsert（同一天重复执行结果一致）。
     *
     * <p>单个用户失败只记 warn 并继续，不会中断整天生成。
     *
     * @param date 对账日期（自然日）
     * @return 成功写入/更新的用户数
     */
    int generateForDate(LocalDate date);

    /**
     * 若该日对账单不存在则生成，已存在则跳过（返回 0）
     *
     * <p>并发多实例下由 daily_statement 的唯一键 + upsert 保证幂等：
     * 即使两个实例同时判断"不存在"，重复写入也只会得到同一条记录。
     *
     * @param date 对账日期（自然日）
     * @return 新生成的用户数（已存在时为 0）
     */
    int generateForDateIfAbsent(LocalDate date);

    /**
     * 管理端对账单分页查询
     *
     * @param userId    用户ID（可空，不限制）
     * @param startDate 起始账期 yyyy-MM-dd（可空/非法视为不限制）
     * @param endDate   结束账期 yyyy-MM-dd（可空/非法视为不限制）
     * @param page      页码，从 1 开始（非法按 1）
     * @param size      每页条数（非法按 10，上限 100）
     * @return total/page/size/list
     */
    Map<String, Object> listStatements(Long userId, String startDate, String endDate, int page, int size);

    /**
     * 读取对账单生成小时（0-23）
     *
     * <p>配置为空/非法/读取异常时返回默认值 2，并只告警一次（避免整点任务刷日志）。
     */
    int getStatementHour();
}
