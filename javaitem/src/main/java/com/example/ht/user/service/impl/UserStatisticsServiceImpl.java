package com.example.ht.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.ht.entity.WalletAccount;
import com.example.ht.mapper.WalletAccountMapper;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.dto.UserStatisticsDTO;
import com.example.ht.user.dto.SellerStatisticsDTO;
import com.example.ht.user.entity.UserFollow;
import com.example.ht.user.mapper.SellerStatisticsMapper;
import com.example.ht.user.mapper.UserFollowMapper;
import com.example.ht.user.service.UserStatisticsService;
import com.example.ht.user.service.UserFollowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 用户统计服务实现
 *
 * <p>小程序端卖家统计（/user/seller/statistics）已从“写死占位值 + N+1 逐条查询”
 * 改为“少量聚合 SQL + 真实口径”：
 * <ul>
 *   <li>交易/订单类：{@code order_info}（已支付口径）+ {@code order_item}（商品销量与拿货价成本）；</li>
 *   <li>资金类：{@code transaction_record}（充值/提现/入账，金额兼容分/元两种历史写法）、
 *       {@code refund_order}（订单退款）、{@code commission_record}（给佣金）、{@code wallet_account}（待结算/已结算待打款）；</li>
 *   <li>行为类：{@code user_visit_log}（访问人数/次数/看货人数）、
 *       {@code share_log} + {@code product_share_record}（分享人数/次数/朋友圈/微信）、{@code order_complaint}（售后投诉）；</li>
 *   <li>“成交新用户”newUsers = 窗口内首次支付买家（与管理端同口径，见
 *       {@code SellerStatisticsMapper#selectFirstPayUserCountBySeller}）；newFollowers/joiners 仍为
 *       {@code user_follow} 真实新增粉丝，字段名与小程序页面语义保持不变；</li>
 *   <li>每个指标独立降级：单条聚合 SQL 失败只记 warn 并返回 0，不影响其它指标返回真实值。</li>
 * </ul>
 *
 * @author ht
 * @since 2025-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserStatisticsServiceImpl implements UserStatisticsService {

    /** 日期格式 yyyy-MM-dd */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 无数据的空结果集（降级用） */
    private static final Map<String, Object> EMPTY_ROW = Collections.emptyMap();

    /** 金额换算基数（分 -> 元） */
    private static final BigDecimal CENT = new BigDecimal(100);

    private final UserFollowService userFollowService;
    private final UserFollowMapper userFollowMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final ShopInfoMapper shopInfoMapper;
    private final ShopStatService shopStatService;
    private final SellerStatisticsMapper sellerStatisticsMapper;

    /**
     * 获取用户统计数据
     *
     * <p>粉丝数已迁移 ES：读 shop_stat_view 预聚合（关注/取关由增量链路秒级同步），
     * 不再 COUNT user_follow 大表，也不加本地缓存（缓存曾导致粉丝数变化很慢）。</p>
     *
     * @param userId 用户ID
     * @return 用户统计数据
     */
    @Override
    public UserStatisticsDTO getUserStatistics(Long userId) {
        log.info("获取用户统计数据, userId: {}", userId);

        try {
            // 获取关注数（索引 COUNT，量小；自己的关注变化时缓存即时失效）
            Integer followingCount = 0;
            try {
                followingCount = userFollowService.getFollowingCount(userId);
            } catch (Exception e) {
                log.warn("获取关注数失败, userId: {}", userId, e);
            }

            // 获取获赞数（暂时设为0，后续可以从动态点赞中统计）
            Integer likesCount = 0;

            // 商品统计读 shop_stat / ES shop_stat_view（增量维护），不再 COUNT sys_product 大表。
            // 首页「全部数量」统一走 shopStatService.getShopProductTotal：优先 ES 商品索引 products 的
            // 实测计数（createUserId + deleted=0，含下架），ES 不可用时才回落 shop_stat_view 预聚合
            // product_total。这样与店铺页「总数」（/shop/stats/summary）、店铺统计页「全部数量」完全同源，
            // 不再因预聚合值漂移导致首页与店铺页两个数字对不上。
            // 今日动态数 dynamicNum -> 今日动态。粉丝数同样走 ES shop_stat_view 的 fans_count（增量同步，秒级生效）。
            ShopStatDTO shopStat = shopStatService.getByUserId(userId);
            Long totalDynamicCount = shopStatService.getShopProductTotal(userId);
            Long todayDynamicCount = shopStat.getDynamicNum();
            Long fansCount = shopStat.getFansCount();

            // 访客数：我的店铺去重访客（user_visit_log 真实统计，不再写死 0）
            Integer visitorsCount = calculateTodayShopVisitors(userId);

            return UserStatisticsDTO.builder()
                    .followersCount(fansCount != null ? fansCount.intValue() : 0)
                    .followingCount(followingCount != null ? followingCount : 0)
                    .dynamicsCount(todayDynamicCount != null ? todayDynamicCount : 0)
                    .likesCount(likesCount)
                    .productsCount(totalDynamicCount != null ? totalDynamicCount : 0)
                    .visitorsCount(visitorsCount)
                    .build();

        } catch (Exception e) {
            log.error("获取用户统计数据失败, userId: {}", userId, e);
            // 返回默认值
            return UserStatisticsDTO.builder()
                    .followersCount(0)
                    .followingCount(0)
                    .dynamicsCount(0L)
                    .likesCount(0)
                    .productsCount(0L)
                    .visitorsCount(0)
                    .build();
        }
    }

    @Override
    public SellerStatisticsDTO getSellerStatistics(Long userId) {
        return getSellerStatistics(userId, "today", null, null);
    }

    @Override
    public SellerStatisticsDTO getSellerStatistics(Long userId, String dateRange) {
        return getSellerStatistics(userId, dateRange, null, null);
    }

    @Override
    public SellerStatisticsDTO getSellerStatistics(Long userId, String dateRange, String startDate, String endDate) {
        log.info("获取卖家统计数据, userId: {}, dateRange: {}, startDate: {}, endDate: {}",
                userId, dateRange, startDate, endDate);

        try {
            LocalDateTime[] range = parseDateRange(dateRange, startDate, endDate);
            LocalDateTime startTime = range[0];
            LocalDateTime endTime = range[1];

            // 店铺ID：访问/分享/投诉按店铺归属统计；无店铺时自动退化为纯商品维度
            Long shopId = resolveShopId(userId);

            // ============ 交易/订单（order_info 已支付口径 + order_item 明细） ============
            Map<String, Object> trade = safeMap(() -> sellerStatisticsMapper.selectTradeSummary(userId, startTime, endTime));
            BigDecimal salesAmount = toDecimal(trade.get("salesAmount"));
            long completedOrders = toLong(trade.get("completedOrders"));
            long dealPeople = toLong(trade.get("dealPeople"));
            long orderCount = toLong(trade.get("orderCount"));
            long pendingPayment = toLong(trade.get("pendingPayment"));
            long pendingShipment = toLong(trade.get("pendingShipment"));
            long shipped = toLong(trade.get("shipped"));
            long productSalesVolume = toLong(trade.get("productSalesVolume"));
            BigDecimal goodsAmount = toDecimal(trade.get("goodsAmount"));
            BigDecimal costAmount = toDecimal(trade.get("costAmount"));

            // 客单价 = 销售额 / 成交订单数
            BigDecimal avgPrice = completedOrders > 0
                    ? salesAmount.divide(new BigDecimal(completedOrders), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            // 利润 = 商品成交额（订单明细口径，不含运费） - 拿货价成本（明细数量 × 拿货价 price1_num）
            BigDecimal profit = goodsAmount.subtract(costAmount);

            // ============ 资金（recharge_record / withdraw_record / commission_record / refund_order / payment_order） ============
            // 真库体检后换源：transaction_record 在本系统只有 21 行测试数据，无法作为资金统计来源。
            Map<String, Object> fund = safeMap(() -> sellerStatisticsMapper.selectFundSummary(userId, startTime, endTime));
            BigDecimal fundInflow = toDecimal(fund.get("rechargeAmount"));           // 资金流入 = 充值（recharge_record 成功 + 兼容补计）
            BigDecimal fundOutflow = toDecimal(fund.get("refundAmount"));            // 资金流出 = 订单退款（不含提现）
            BigDecimal withdrawAmount = toDecimal(fund.get("withdrawAmount"));       // 提现（withdraw_record 打款中/已完成，单列展示）
            BigDecimal commissionIncome = toDecimal(fund.get("commissionIncome"));   // 佣金（commission_record 已结算/已提现）
            BigDecimal goodsIncomeAmount = toDecimal(fund.get("goodsIncomeAmount")); // 商品销售收入（payment_order 支付成功）
            BigDecimal settledGoodsAmount = toDecimal(fund.get("settledGoodsAmount")); // 已结算入账（商品结算部分）
            // 资金加 = 充值 + 佣金 + 商品销售收入；资金减 = 提现 + 退款；资金加减 = 资金加 - 资金减
            // （平台/账户级流入合计：余额支付的订单其资金已在充值口径计入，详见 Mapper 注释中的口径说明）
            BigDecimal fundIncrease = fundInflow.add(commissionIncome).add(goodsIncomeAmount);
            BigDecimal fundDecrease = withdrawAmount.add(fundOutflow);
            BigDecimal fundAdjust = fundIncrease.subtract(fundDecrease);
            // 已结算入账 = 商品结算部分 + 佣金已结算/已提现（不含提现打款）
            BigDecimal settledIncomeAmount = settledGoodsAmount.add(commissionIncome);

            // ============ 钱包（待结算 / 已结算待打款，快照口径） ============
            WalletSnapshot wallet = loadWalletSnapshot(userId);

            // ============ 行为（访问 / 分享 / 投诉） ============
            Map<String, Object> visit = safeMap(() -> sellerStatisticsMapper.selectVisitSummary(userId, shopId, startTime, endTime));
            Map<String, Object> share = safeMap(() -> sellerStatisticsMapper.selectShareSummary(userId, shopId, startTime, endTime));
            long visitors = toLong(visit.get("visitors"));
            long visits = toLong(visit.get("visits"));
            long productViewers = toLong(visit.get("productViewers"));
            long sharers = toLong(share.get("sharers"));
            long shareCount = toLong(share.get("shareCount"));
            long momentsShares = toLong(share.get("momentsShares"));
            long wechatShares = toLong(share.get("wechatShares"));
            long complaints = safeLong(() -> sellerStatisticsMapper.selectComplaintCount(userId, shopId, startTime, endTime));

            // 新增粉丝 / 加入人数：user_follow 真实新增粉丝（字段名与小程序页面语义保持不变）
            int newFollowers = calculateNewFollowers(userId, startTime, endTime);
            // 成交新用户：窗口内首次支付买家（口径与管理端 AdminStatisticsMapper.selectFirstPayUserCount 一致，
            // 仅增加 seller_id 过滤）。旧实现误用“新增粉丝”充当成交新用户，指标名与数据源不符，已修正。
            long newDealUsers = safeLong(() ->
                    sellerStatisticsMapper.selectFirstPayUserCountBySeller(userId, startTime, endTime));

            return SellerStatisticsDTO.builder()
                    // ===== 原有字段（保持前端契约） =====
                    .salesAmount(money(salesAmount))
                    .newFollowers(String.valueOf(newFollowers))
                    .completedOrders(String.valueOf(completedOrders))
                    .pendingSettlement(money(wallet.pendingAmount))
                    .complaints(String.valueOf(complaints))
                    .dealPeople(String.valueOf(dealPeople))
                    .newUsers(String.valueOf(newDealUsers))
                    .avgPrice(money(avgPrice))
                    .withdrawAmount(money(withdrawAmount))
                    .settledAmount(money(wallet.settledPendingAmount))
                    .productViewers(String.valueOf(productViewers))
                    .sharers(String.valueOf(sharers))
                    .joiners(String.valueOf(newFollowers))
                    .visitors(String.valueOf(visitors))
                    .visits(String.valueOf(visits))
                    .momentsShares(String.valueOf(momentsShares))
                    // ===== 本次补齐字段 =====
                    .fundInflow(money(fundInflow))
                    .fundOutflow(money(fundOutflow))
                    .profit(money(profit))
                    .afterSalesComplaint(String.valueOf(complaints))
                    .fundAdjust(money(fundAdjust))
                    .commissionIncome(money(commissionIncome))
                    .settledIncomeAmount(money(settledIncomeAmount))
                    .goodsIncomeAmount(money(goodsIncomeAmount))
                    .settledGoodsAmount(money(settledGoodsAmount))
                    .orderCount(String.valueOf(orderCount))
                    .pendingPayment(String.valueOf(pendingPayment))
                    .pendingShipment(String.valueOf(pendingShipment))
                    .shipped(String.valueOf(shipped))
                    .productSalesVolume(String.valueOf(productSalesVolume))
                    .shareCount(String.valueOf(shareCount))
                    .wechatShares(String.valueOf(wechatShares))
                    .costAmount(money(costAmount))
                    .startTime(startTime.toString())
                    .endTime(endTime.toString())
                    .dateRange(normalizeDateRange(dateRange))
                    .build();

        } catch (Exception e) {
            log.error("获取卖家统计数据失败, userId: {}", userId, e);
            return buildDefaultStats(dateRange);
        }
    }

    private SellerStatisticsDTO buildDefaultStats(String dateRange) {
        return SellerStatisticsDTO.builder()
                .salesAmount("0").newFollowers("0").completedOrders("0")
                .pendingSettlement("0").complaints("0").dealPeople("0")
                .newUsers("0").avgPrice("0").withdrawAmount("0").settledAmount("0")
                .productViewers("0").sharers("0").joiners("0")
                .visitors("0").visits("0").momentsShares("0")
                .fundInflow("0").fundOutflow("0").profit("0").afterSalesComplaint("0")
                .fundAdjust("0").commissionIncome("0").settledIncomeAmount("0")
                .goodsIncomeAmount("0").settledGoodsAmount("0")
                .orderCount("0").pendingPayment("0").pendingShipment("0").shipped("0")
                .productSalesVolume("0").shareCount("0").wechatShares("0").costAmount("0")
                .dateRange(normalizeDateRange(dateRange))
                .build();
    }

    private String normalizeDateRange(String dateRange) {
        return dateRange == null || dateRange.trim().isEmpty() ? "today" : dateRange.trim().toLowerCase();
    }

    /**
     * 解析日期范围（统一时间窗口口径：今日/昨日/近7日/近30日/自定义）
     *
     * <p>返回左闭右开区间 [start, end)。week 与 last7days 等价（含今日往前 7 天），
     * month 与 last30days 等价（含今日往前 30 天）；custom 使用 startDate/endDate（含当天），
     * 参数非法时回退今日，避免无界全表统计。</p>
     */
    private LocalDateTime[] parseDateRange(String dateRange, String startDate, String endDate) {
        LocalDate today = LocalDate.now();
        String type = dateRange == null ? "" : dateRange.trim().toLowerCase();
        LocalDateTime startTime;
        LocalDateTime endTime;

        if ("yesterday".equals(type)) {
            LocalDate yesterday = today.minusDays(1);
            startTime = yesterday.atStartOfDay();
            endTime = yesterday.plusDays(1).atStartOfDay();
        } else if ("week".equals(type) || "last7days".equals(type)) {
            startTime = today.minusDays(6).atStartOfDay();
            endTime = today.plusDays(1).atStartOfDay();
        } else if ("month".equals(type) || "last30days".equals(type)) {
            startTime = today.minusDays(29).atStartOfDay();
            endTime = today.plusDays(1).atStartOfDay();
        } else if ("custom".equals(type)) {
            LocalDate s = parseDateOrNull(startDate);
            LocalDate e = parseDateOrNull(endDate);
            if (s != null && e != null && !s.isAfter(e)) {
                startTime = s.atStartOfDay();
                endTime = e.plusDays(1).atStartOfDay();
            } else {
                log.warn("自定义时间范围非法(dateRange=custom, startDate={}, endDate={})，回退为今日窗口", startDate, endDate);
                startTime = today.atStartOfDay();
                endTime = today.plusDays(1).atStartOfDay();
            }
        } else {
            // today（默认）
            startTime = today.atStartOfDay();
            endTime = today.plusDays(1).atStartOfDay();
        }

        return new LocalDateTime[]{startTime, endTime};
    }

    private LocalDate parseDateOrNull(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim(), DATE_FORMATTER);
        } catch (Exception e) {
            log.warn("解析日期失败: {}", text);
            return null;
        }
    }

    /**
     * 解析卖家店铺ID（shop_info.user_id = 卖家用户ID），无店铺返回 null
     */
    private Long resolveShopId(Long userId) {
        try {
            LambdaQueryWrapper<ShopInfo> sq = new LambdaQueryWrapper<>();
            sq.eq(ShopInfo::getUserId, userId);
            sq.select(ShopInfo::getId);
            sq.last("LIMIT 1");
            ShopInfo shop = shopInfoMapper.selectOne(sq);
            return shop != null ? shop.getId() : null;
        } catch (Exception e) {
            log.warn("查询卖家店铺ID失败, userId: {}", userId, e);
            return null;
        }
    }

    /**
     * 计算新增粉丝（带日期过滤）
     * 使用 userFollowMapper.selectCount，勿用 userFollowService.count
     */
    private int calculateNewFollowers(Long userId, LocalDateTime start, LocalDateTime end) {
        try {
            QueryWrapper<UserFollow> wrapper = new QueryWrapper<>();
            wrapper.eq("following_id", userId);
            wrapper.eq("status", 1);
            wrapper.ge("follow_time", start);
            wrapper.lt("follow_time", end);
            long count = userFollowMapper.selectCount(wrapper);
            return (int) Math.min(Integer.MAX_VALUE, count);
        } catch (Exception e) {
            log.warn("计算新增粉丝失败, userId: {}", userId, e);
            return 0;
        }
    }

    /**
     * 今日店铺去重访客数（个人中心访客数，user_visit_log 真实统计）
     */
    private int calculateTodayShopVisitors(Long userId) {
        try {
            Long shopId = resolveShopId(userId);
            if (shopId == null) {
                return 0;
            }
            LocalDate today = LocalDate.now();
            Map<String, Object> visit = safeMap(() -> sellerStatisticsMapper.selectVisitSummary(
                    userId, shopId, today.atStartOfDay(), today.plusDays(1).atStartOfDay()));
            return (int) Math.min(Integer.MAX_VALUE, toLong(visit.get("visitors")));
        } catch (Exception e) {
            log.warn("计算今日访客数失败, userId: {}", userId, e);
            return 0;
        }
    }

    /**
     * 读取钱包快照：待结算金额（尚未满足结算条件）与已结算待打款金额（余额 + 提现中冻结）
     *
     * <p>口径说明：甲方“已结算金额”指“已满足结算条件、还没打款”的金额，因此取
     * wallet_account.balance_cent（已结算入账余额）+ frozen_amount_cent（提现处理中待打款），
     * 自营账户与佣金账户合并统计，且不包含任何已实际打款（提现成功）的流水。</p>
     */
    private WalletSnapshot loadWalletSnapshot(Long userId) {
        WalletSnapshot snapshot = new WalletSnapshot();
        try {
            LambdaQueryWrapper<WalletAccount> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(WalletAccount::getUserId, userId);
            List<WalletAccount> accounts = walletAccountMapper.selectList(queryWrapper);
            if (accounts == null || accounts.isEmpty()) {
                return snapshot;
            }
            long pendingCent = 0L;
            long settledPendingCent = 0L;
            for (WalletAccount account : accounts) {
                if (account == null) {
                    continue;
                }
                pendingCent += account.getPendingAmountCent() != null ? account.getPendingAmountCent() : 0L;
                settledPendingCent += account.getBalanceCent() != null ? account.getBalanceCent() : 0L;
                settledPendingCent += account.getFrozenAmountCent() != null ? account.getFrozenAmountCent() : 0L;
            }
            snapshot.pendingAmount = BigDecimal.valueOf(pendingCent).divide(CENT, 2, RoundingMode.HALF_UP);
            snapshot.settledPendingAmount = BigDecimal.valueOf(settledPendingCent).divide(CENT, 2, RoundingMode.HALF_UP);
            return snapshot;
        } catch (Exception e) {
            log.warn("读取钱包快照失败, userId: {}", userId, e);
            return snapshot;
        }
    }

    // ==================== 取值 / 降级辅助方法 ====================

    /**
     * 安全查询：聚合行查询失败时记 warn 并返回空行（单个指标异常不影响整页）
     */
    private Map<String, Object> safeMap(java.util.function.Supplier<Map<String, Object>> supplier) {
        try {
            Map<String, Object> row = supplier.get();
            return row != null ? row : EMPTY_ROW;
        } catch (Exception e) {
            log.warn("卖家统计聚合查询异常，降级为空结果: {}", e.getMessage());
            return EMPTY_ROW;
        }
    }

    /**
     * 安全查询：单个计数统计失败时记 warn 并返回 0
     */
    private long safeLong(java.util.function.Supplier<Long> supplier) {
        try {
            Long value = supplier.get();
            return value != null ? value : 0L;
        } catch (Exception e) {
            log.warn("卖家统计计数查询异常，返回0: {}", e.getMessage());
            return 0L;
        }
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return new BigDecimal(String.valueOf(value)).longValue();
        } catch (Exception e) {
            return 0L;
        }
    }

    private BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    /**
     * 金额统一格式化为两位小数字符串（元），保持前端既有字符串契约
     */
    private String money(BigDecimal value) {
        BigDecimal safe = value != null ? value : BigDecimal.ZERO;
        return safe.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** 钱包快照（元） */
    private static final class WalletSnapshot {
        /** 待结算金额（尚未满足结算条件） */
        private BigDecimal pendingAmount = BigDecimal.ZERO;
        /** 已结算待打款金额（余额 + 提现中冻结） */
        private BigDecimal settledPendingAmount = BigDecimal.ZERO;
    }
}
