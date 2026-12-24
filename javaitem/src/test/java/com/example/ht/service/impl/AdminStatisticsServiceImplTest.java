package com.example.ht.service.impl;

import com.example.ht.mapper.AdminStatisticsMapper;
import com.example.ht.mapper.DashboardStatisticsMapper;
import com.example.ht.service.AdminMerchantService;
import com.example.ht.service.AdminOrderService;
import com.example.ht.service.AdminProductService;
import com.example.ht.service.AdminUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 管理端 Dashboard 统计口径单元测试（不连库，全部用 Mock Mapper 驱动）。
 *
 * <p>覆盖需求内的口径修正：
 * <ol>
 *   <li>已发货口径与卖家端统一：改为“待收货 ∪ 已完成 ∪ ship_time 非空”的专用聚合
 *       （{@code selectShippedCount}），不再只取 PENDING_RECEIPT(2)；</li>
 *   <li>热销商品补规格 + 图片回退链（image_list 首图 → main_image → 订单快照），
 *       视频首项跳过；</li>
 *   <li>资金类指标换源后的组合公式（充值/佣金/商品销售收入 − 提现/退款）。</li>
 * </ol>
 *
 * @author ht
 * @since 2026-09-14
 */
public class AdminStatisticsServiceImplTest {

    private AdminStatisticsMapper adminStatisticsMapper;
    private AdminStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        adminStatisticsMapper = mock(AdminStatisticsMapper.class);
        service = new AdminStatisticsServiceImpl();
        // AdminStatisticsServiceImpl 使用 @Autowired 字段注入，这里按项目既有做法用 ReflectionTestUtils 注入
        ReflectionTestUtils.setField(service, "adminStatisticsMapper", adminStatisticsMapper);
        ReflectionTestUtils.setField(service, "dashboardStatisticsMapper", mock(DashboardStatisticsMapper.class));
        ReflectionTestUtils.setField(service, "adminUserService", mock(AdminUserService.class));
        ReflectionTestUtils.setField(service, "adminProductService", mock(AdminProductService.class));
        ReflectionTestUtils.setField(service, "adminOrderService", mock(AdminOrderService.class));
        ReflectionTestUtils.setField(service, "adminMerchantService", mock(AdminMerchantService.class));
    }

    /**
     * 硬伤3：已发货不再只取 PENDING_RECEIPT(2)，而是用与卖家端一致的专用聚合查询。
     */
    @Test
    void shippedCountUsesUnifiedCalibreInsteadOfPendingReceiptOnly() {
        List<Map<String, Object>> statusRows = new ArrayList<>();
        statusRows.add(statusRow(2, 5L));   // 待收货 5 单：旧口径会返回 5
        statusRows.add(statusRow(3, 4L));   // 已完成 4 单：旧口径漏算
        when(adminStatisticsMapper.selectOrderStatusCounts(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(statusRows);
        when(adminStatisticsMapper.selectShippedCount(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(9L);

        Map<String, Object> result = service.getDashboardData("today", null, null);

        assertEquals(9L, stat(result, "shippedCount"), "已发货 = 待收货 ∪ 已完成 ∪ ship_time 非空");
        assertEquals(9L, stat(result, "shipped"), "兼容字段 shipped 同值");
        // 订单状态分布仍按状态明细返回，便于核对
        @SuppressWarnings("unchecked")
        Map<Integer, Long> counts = (Map<Integer, Long>) statistics(result).get("orderStatusCounts");
        assertEquals(5L, counts.get(2));
        assertEquals(4L, counts.get(3));
    }

    /**
     * 硬伤5：热销商品返回规格，并按 image_list 首图 → main_image → 订单快照 回退取图（视频首项跳过）。
     */
    @Test
    void hotProductsExposeSpecAndResolvedImage() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(hotRow(11L, "商品A", "[\"/uploads/a1.png\",\"/uploads/a2.png\"]",
                "/uploads/main_a.png", "/uploads/order_a.png", "红色 / M"));
        rows.add(hotRow(12L, "商品B", "", "", "/uploads/order_b.png", null));
        // image_list 首项为视频，应跳过取下一张图片
        rows.add(hotRow(13L, "商品C", "[{\"fileUrl\":\"/uploads/v.mp4\"},{\"url\":\"/uploads/c.png\"}]",
                null, null, "默认"));
        when(adminStatisticsMapper.selectHotProducts(any(LocalDateTime.class), any(LocalDateTime.class), anyInt()))
                .thenReturn(rows);

        Map<String, Object> result = service.getDashboardData("today", null, null);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> hotProducts = (List<Map<String, Object>>) result.get("hotProducts");
        assertEquals(3, hotProducts.size());

        assertEquals("/uploads/a1.png", hotProducts.get(0).get("productImage"), "优先取 image_list 首图");
        assertEquals("红色 / M", hotProducts.get(0).get("productSpec"), "必须返回规格，让列表看得出是什么商品");

        assertEquals("/uploads/order_b.png", hotProducts.get(1).get("productImage"),
                "image_list/main_image 都为空时回退订单快照图");
        assertNull(hotProducts.get(1).get("productSpec"));

        assertEquals("/uploads/c.png", hotProducts.get(2).get("productImage"), "image_list 首项是视频时跳过");

        // statistics 内同名列表与顶层 hotProducts 一致（同一批加工结果）
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> inStatistics = (List<Map<String, Object>>) statistics(result).get("hotProducts");
        assertEquals(hotProducts, inStatistics);
    }

    /**
     * 资金指标换源后的组合公式：资金加 = 充值 + 佣金 + 商品销售收入；资金减 = 提现 + 退款；
     * 资金加减 = 资金加 − 资金减；已结算入账(窗口) = 商品结算部分 + 佣金。
     *
     * <p>各分量分别来自 recharge_record / commission_record / payment_order / withdraw_record /
     * refund_order（见 Mapper 注释），服务层只负责按公示组合，这里锁定组合关系不回归。</p>
     */
    @Test
    void fundMetricsComposeFromBusinessTables() {
        when(adminStatisticsMapper.selectRechargeAmount(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("100.00"));
        when(adminStatisticsMapper.selectCommissionAmount(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("30.00"));
        when(adminStatisticsMapper.selectGoodsIncomeAmount(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("1000.00"));
        when(adminStatisticsMapper.selectWithdrawAmount(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("50.00"));
        when(adminStatisticsMapper.selectFundOutAmount(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("20.00"));
        when(adminStatisticsMapper.selectSettledGoodsAmount(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("800.00"));
        when(adminStatisticsMapper.selectSettledPendingAmount()).thenReturn(new BigDecimal("60.00"));
        when(adminStatisticsMapper.selectCommissionPendingAmount()).thenReturn(new BigDecimal("40.00"));

        Map<String, Object> result = service.getDashboardData("today", null, null);
        Map<String, Object> statistics = statistics(result);

        assertEquals(0, new BigDecimal("100.00").compareTo((BigDecimal) statistics.get("fundInflow")),
                "资金流入 = 充值（recharge_record）");
        assertEquals(0, new BigDecimal("1130.00").compareTo((BigDecimal) statistics.get("fundIncreaseAmount")),
                "资金加 = 充值 100 + 佣金 30 + 商品销售收入 1000");
        assertEquals(0, new BigDecimal("70.00").compareTo((BigDecimal) statistics.get("fundDecreaseAmount")),
                "资金减 = 提现 50 + 退款 20");
        assertEquals(0, new BigDecimal("1060.00").compareTo((BigDecimal) statistics.get("fundAdjust")),
                "资金加减 = 资金加 − 资金减");
        assertEquals(0, new BigDecimal("830.00").compareTo((BigDecimal) statistics.get("settledAmount")),
                "已结算入账(窗口) = 商品结算 800 + 佣金 30");
        assertEquals(0, new BigDecimal("100.00").compareTo((BigDecimal) statistics.get("settledPendingTotalAmount")),
                "两账户待打款合计 = 自营 60 + 佣金账户 40");
    }

    // ==================== 辅助方法 ====================

    @SuppressWarnings("unchecked")
    private Map<String, Object> statistics(Map<String, Object> result) {
        return (Map<String, Object>) result.get("statistics");
    }

    private long stat(Map<String, Object> result, String key) {
        Object value = statistics(result).get(key);
        return value == null ? -1L : ((Number) value).longValue();
    }

    private Map<String, Object> statusRow(int orderStatus, long orderCount) {
        Map<String, Object> row = new HashMap<>();
        row.put("orderStatus", orderStatus);
        row.put("orderCount", orderCount);
        return row;
    }

    private Map<String, Object> hotRow(Long productId, String productName, String imageList,
                                       String mainImage, String orderImage, String spec) {
        Map<String, Object> row = new HashMap<>();
        row.put("productId", productId);
        row.put("productName", productName);
        row.put("productImageList", imageList);
        row.put("productMainImage", mainImage);
        row.put("orderProductImage", orderImage);
        row.put("productSpec", spec);
        row.put("orderCount", 2L);
        row.put("salesQuantity", 3L);
        row.put("salesAmount", new BigDecimal("100.00"));
        return row;
    }
}
