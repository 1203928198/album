package com.example.ht.statement.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.statement.entity.DailyStatement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 自营每日对账单 Mapper
 *
 * <p>所有自定义方法均为"注解-free"，SQL 在 {@code classpath*:/mapper/DailyStatementMapper.xml} 中实现，
 * 接口方法名 / {@link Param} 名称必须与 XML 中的 id / #{...} 完全一致。
 *
 * <p>口径约定（详见 XML 注释）：
 * <ul>
 *   <li>成交：order_info.deleted = 0 AND seller_id = 用户 AND pay_status IN (1,2,3)
 *       AND pay_time 落在 [startTime, endTime) AND order_status NOT IN (0,4,15,16)</li>
 *   <li>退款：refund_order.refund_status = 3 AND refund_time 落在 [startTime, endTime)</li>
 *   <li>成本：order_item.quantity × sys_product.price1_num（拿货价；price1 是 varchar，不可直接参与乘法）</li>
 *   <li>资金类（2026-09 真库体检后换源；transaction_record 在本系统只有 21 行测试数据，不能作资金来源）：
 *       充值 = recharge_record(status=3，按 pay_time)；提现 = withdraw_record(status IN (4,5)，amount_cent 为分)；
 *       佣金 = commission_record(status IN (1,2))；退款 = refund_order(refund_status=3)；
 *       商品销售收入 = payment_order(pay_status=3)。
 *       资金加/资金减/资金加减由 Service 用上述分量按公示组合计算。</li>
 * </ul>
 *
 * @author ht
 * @since 2026-09-11
 */
@Mapper
public interface DailyStatementMapper extends BaseMapper<DailyStatement> {

    /**
     * 取某用户在 [startTime, endTime) 窗口内的全部对账源数据（单行聚合，无 GROUP BY）
     *
     * <p>返回列（别名）：userId / orderAmount / orderCount / refundAmount / goodsAmount /
     * costAmount / rechargeAmount / withdrawAmount / commissionAmount /
     * goodsIncomeAmount / settledGoodsAmount
     *
     * <p>该查询一定会返回 1 行（全部为聚合函数 + 常量，无 GROUP BY）。
     *
     * @param userId    自营账户所属用户ID（= order_info.seller_id / refund_order.seller_id）
     * @param startTime 窗口开始（含），一般为 statDate 00:00:00
     * @param endTime   窗口结束（不含），一般为 statDate+1 00:00:00
     */
    List<Map<String, Object>> selectStatementSourceRows(@Param("userId") Long userId,
                                                        @Param("startTime") LocalDateTime startTime,
                                                        @Param("endTime") LocalDateTime endTime);

    /**
     * 取用户钱包资金快照（单行，无记录时返回 0）
     *
     * <p>返回列：pendingSettlementAmount（待结算，元）、settledAmount（已结算待打款 = 余额+提现中冻结，元）
     */
    Map<String, Object> selectWalletSnapshot(@Param("userId") Long userId);

    /**
     * 取全部自营账户用户ID（wallet_account.account_type = 1 且 status = 1，去重）
     */
    List<Long> selectSelfAccountUserIds();

    /**
     * 幂等写入/更新对账单：INSERT ... ON DUPLICATE KEY UPDATE
     *
     * <p>唯一键 (user_id, account_type, stat_date)；更新时不改 create_time，只刷新 update_time。
     *
     * @param statement 对账单实体
     * @return 受影响行数（新增=1，更新=2，未变化=0）
     */
    int upsertStatement(@Param("s") DailyStatement statement);

    /**
     * 对账单分页列表（含用户昵称/手机号），用于管理端展示
     *
     * <p>userId / startDate / endDate 为空时表示该条件不限制。
     */
    List<Map<String, Object>> selectStatementPage(@Param("userId") Long userId,
                                                  @Param("startDate") LocalDate startDate,
                                                  @Param("endDate") LocalDate endDate,
                                                  @Param("offset") int offset,
                                                  @Param("limit") int limit);

    /**
     * 对账单分页总数（过滤条件与 {@link #selectStatementPage} 完全一致）
     */
    Long countStatements(@Param("userId") Long userId,
                         @Param("startDate") LocalDate startDate,
                         @Param("endDate") LocalDate endDate,
                         @Param("offset") int offset,
                         @Param("limit") int limit);
}
