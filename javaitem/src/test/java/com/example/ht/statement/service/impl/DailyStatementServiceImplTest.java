package com.example.ht.statement.service.impl;

import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.statement.entity.DailyStatement;
import com.example.ht.statement.mapper.DailyStatementMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自营每日对账单生成口径单元测试（不连库，Mock Mapper 驱动）。
 *
 * <p>2026-09 真库体检后对账单资金类数据源已换源（transaction_record 全系统只有 21 行测试数据）：
 * 充值读 {@code recharge_record}、提现读 {@code withdraw_record}、佣金读 {@code commission_record}、
 * 退款读 {@code refund_order}、商品销售收入读 {@code payment_order}。
 * 本测试锁定：①各资金列取自源表返回值；②资金加/资金减/资金加减与利润的派生公式正确。</p>
 *
 * @author ht
 * @since 2026-09-14
 */
public class DailyStatementServiceImplTest {

    private static final Long USER_ID = 9001L;
    private static final LocalDate STAT_DATE = LocalDate.of(2026, 9, 10);

    private DailyStatementMapper dailyStatementMapper;
    private DailyStatementServiceImpl service;

    @BeforeEach
    void setUp() {
        dailyStatementMapper = mock(DailyStatementMapper.class);
        service = new DailyStatementServiceImpl(dailyStatementMapper, mock(SystemConfigService.class));
    }

    /**
     * 换源后资金列与派生公式：资金加 = 充值 + 佣金 + 商品销售收入；资金减 = 提现 + 退款；
     * 资金加减 = 资金加 − 资金减；利润 = 商品成交额 − 拿货价成本。
     */
    @Test
    void fundColumnsComeFromBusinessTablesAndComposeCorrectly() {
        Map<String, Object> source = new HashMap<>();
        source.put("orderAmount", new BigDecimal("60.00"));
        source.put("orderCount", 2L);
        source.put("goodsAmount", new BigDecimal("50.00"));
        source.put("costAmount", new BigDecimal("20.00"));
        source.put("refundAmount", new BigDecimal("3.00"));
        source.put("rechargeAmount", new BigDecimal("10.00"));       // recharge_record
        source.put("withdrawAmount", new BigDecimal("20.00"));       // withdraw_record
        source.put("commissionAmount", new BigDecimal("5.00"));      // commission_record
        source.put("goodsIncomeAmount", new BigDecimal("100.00"));   // payment_order
        source.put("settledGoodsAmount", new BigDecimal("90.00"));   // payment_order.settlement_amt
        when(dailyStatementMapper.selectStatementSourceRows(eq(USER_ID), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Collections.singletonList(source));

        Map<String, Object> wallet = new HashMap<>();
        wallet.put("pendingSettlementAmount", new BigDecimal("1.00"));
        wallet.put("settledAmount", new BigDecimal("2.00"));
        when(dailyStatementMapper.selectWalletSnapshot(USER_ID)).thenReturn(wallet);
        when(dailyStatementMapper.selectSelfAccountUserIds()).thenReturn(Collections.singletonList(USER_ID));
        when(dailyStatementMapper.upsertStatement(any(DailyStatement.class))).thenReturn(1);

        int generated = service.generateForDate(STAT_DATE);
        assertEquals(1, generated, "自营用户应生成 1 条对账单");

        ArgumentCaptor<DailyStatement> captor = ArgumentCaptor.forClass(DailyStatement.class);
        verify(dailyStatementMapper).upsertStatement(captor.capture());
        DailyStatement statement = captor.getValue();

        assertEquals(STAT_DATE, statement.getStatDate());
        assertEquals(USER_ID, statement.getUserId());
        assertEquals(1, statement.getAccountType(), "自营账户类型=1");
        assertEquals(2, statement.getOrderCount());

        assertAmount("10.00", statement.getRechargeAmount(), "充值取 recharge_record");
        assertAmount("20.00", statement.getWithdrawAmount(), "提现取 withdraw_record");
        assertAmount("5.00", statement.getCommissionAmount(), "佣金取 commission_record");
        assertAmount("3.00", statement.getRefundAmount(), "退款取 refund_order");
        assertAmount("115.00", statement.getFundInAmount(), "资金加 = 充值 10 + 佣金 5 + 商品销售收入 100");
        assertAmount("23.00", statement.getFundOutAmount(), "资金减 = 提现 20 + 退款 3");
        assertAmount("92.00", statement.getFundAdjustAmount(), "资金加减 = 资金加 − 资金减");
        assertAmount("30.00", statement.getProfitAmount(), "利润 = 商品成交额 50 − 拿货价成本 20");
        assertAmount("1.00", statement.getPendingSettlementAmount());
        assertAmount("2.00", statement.getSettledAmount());
    }

    /**
     * 无自营账户时不生成任何对账单（不查源数据、不写库）。
     */
    @Test
    void noSelfAccountYieldsNoStatement() {
        when(dailyStatementMapper.selectSelfAccountUserIds()).thenReturn(Collections.emptyList());

        assertEquals(0, service.generateForDate(STAT_DATE));
    }

    private void assertAmount(String expected, BigDecimal actual, String message) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), message + "（实际 " + actual + "）");
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertAmount(expected, actual, "金额不符");
    }
}
