package com.example.ht.user.service.impl;

import com.example.ht.entity.WalletAccount;
import com.example.ht.mapper.WalletAccountMapper;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.dto.SellerStatisticsDTO;
import com.example.ht.user.mapper.SellerStatisticsMapper;
import com.example.ht.user.mapper.UserFollowMapper;
import com.example.ht.user.service.UserFollowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 小程序端卖家统计口径单元测试（不连库，全部用 Mock Mapper 驱动）。
 *
 * <p>覆盖需求内的两处口径修正：
 * <ol>
 *   <li>“成交新用户”口径：必须来自“窗口内首次支付买家”，不再误用 user_follow 新增粉丝；</li>
 *   <li>资金类指标换源后的组合公式：资金加 = 充值 + 佣金 + 商品销售收入，
 *       资金减 = 提现 + 退款，资金加减 = 资金加 − 资金减，已结算入账 = 商品结算部分 + 佣金。</li>
 * </ol>
 * 已发货口径由 {@code AdminStatisticsServiceImplTest} 覆盖（管理端改用 selectShippedCount）。</p>
 *
 * @author ht
 * @since 2026-09-14
 */
public class UserStatisticsServiceImplTest {

    private static final Long SELLER_ID = 1001L;

    private UserFollowService userFollowService;
    private UserFollowMapper userFollowMapper;
    private WalletAccountMapper walletAccountMapper;
    private ShopInfoMapper shopInfoMapper;
    private ShopStatService shopStatService;
    private SellerStatisticsMapper sellerStatisticsMapper;

    private UserStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        userFollowService = mock(UserFollowService.class);
        userFollowMapper = mock(UserFollowMapper.class);
        walletAccountMapper = mock(WalletAccountMapper.class);
        shopInfoMapper = mock(ShopInfoMapper.class);
        shopStatService = mock(ShopStatService.class);
        sellerStatisticsMapper = mock(SellerStatisticsMapper.class);

        when(walletAccountMapper.selectList(any())).thenReturn(Collections.<WalletAccount>emptyList());

        service = new UserStatisticsServiceImpl(userFollowService, userFollowMapper, walletAccountMapper,
                shopInfoMapper, shopStatService, sellerStatisticsMapper);
    }

    /**
     * 硬伤8：成交新用户 = 窗口内首次支付买家（与管理端同口径），新增粉丝/加入人数仍取 user_follow。
     */
    @Test
    void dealNewUsersUsesFirstPayBuyersInsteadOfNewFollowers() {
        when(sellerStatisticsMapper.selectFirstPayUserCountBySeller(
                anyLong(), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(12L);
        when(userFollowMapper.selectCount(any())).thenReturn(3L);

        SellerStatisticsDTO dto = service.getSellerStatistics(SELLER_ID);

        assertEquals("12", dto.getNewUsers(), "成交新用户必须取“窗口内首次支付买家”");
        assertEquals("3", dto.getNewFollowers(), "新增粉丝保持 user_follow 口径（字段名与页面语义不变）");
        assertEquals("3", dto.getJoiners(), "加入人数保持 user_follow 口径");
    }

    /**
     * 资金类指标换源（真库体检后）：分量分别来自 recharge_record / withdraw_record /
     * commission_record / refund_order / payment_order，服务层按公示组合：
     * 资金加 = 充值 + 佣金 + 商品销售收入；资金减 = 提现 + 退款；资金加减 = 资金加 − 资金减；
     * 已结算入账 = 商品结算部分 + 佣金。
     */
    @Test
    void fundMetricsComposeFromBusinessTables() {
        Map<String, Object> fund = new HashMap<>();
        fund.put("rechargeAmount", new BigDecimal("10.00"));
        fund.put("withdrawAmount", new BigDecimal("4.00"));
        fund.put("commissionIncome", new BigDecimal("2.00"));
        fund.put("refundAmount", new BigDecimal("1.00"));
        fund.put("goodsIncomeAmount", new BigDecimal("100.00"));
        fund.put("settledGoodsAmount", new BigDecimal("90.00"));
        when(sellerStatisticsMapper.selectFundSummary(
                anyLong(), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(fund);

        SellerStatisticsDTO dto = service.getSellerStatistics(SELLER_ID);

        assertEquals("10.00", dto.getFundInflow(), "资金流入 = 充值（recharge_record）");
        assertEquals("1.00", dto.getFundOutflow(), "资金流出 = 退款（refund_order）");
        assertEquals("4.00", dto.getWithdrawAmount(), "提现取 withdraw_record（amount_cent/100）");
        assertEquals("2.00", dto.getCommissionIncome(), "佣金取 commission_record");
        assertEquals("100.00", dto.getGoodsIncomeAmount(), "商品销售收入取 payment_order");
        assertEquals("107.00", dto.getFundAdjust(), "资金加减 = (充值10 + 佣金2 + 商品销售100) − (提现4 + 退款1) = 107");
        assertEquals("92.00", dto.getSettledIncomeAmount(), "已结算入账 = 商品结算 90 + 佣金 2");
    }

    /**
     * 日期范围标识随入参透传（today/week），供前端确认统计窗口。
     */
    @Test
    void dateRangeIsNormalizedIntoResponse() {
        assertEquals("today", service.getSellerStatistics(SELLER_ID, "today").getDateRange());
        assertEquals("week", service.getSellerStatistics(SELLER_ID, "week").getDateRange());
    }
}
