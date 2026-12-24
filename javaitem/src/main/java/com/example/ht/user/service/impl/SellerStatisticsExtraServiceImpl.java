package com.example.ht.user.service.impl;

import com.example.ht.user.dto.SellerDealUserDTO;
import com.example.ht.user.dto.SellerHotProductDTO;
import com.example.ht.user.mapper.SellerStatisticsMapper;
import com.example.ht.user.service.SellerStatisticsExtraService;
import com.example.ht.util.ProductImageResolver;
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
import java.util.function.Supplier;

/**
 * 卖家自己的热销商品 / 成交用户统计实现
 *
 * <p>设计要点：
 * <ul>
 *   <li>全部按 {@code order_info.seller_id = 当前登录卖家} 过滤，时间窗口与
 *       {@code /user/seller/statistics}、{@code /admin/statistics} 完全一致（左闭右开）；</li>
 *   <li>热销商品与成交用户各只打一条聚合 SQL（成交用户为三张派生表一次 JOIN），无 N+1；</li>
 *   <li>商品名称/图片/规格三项都返回（甲方反馈“看不出来是什么商品”）：
 *       图片按 {@code sys_product.image_list 首图 → main_image(cover) → order_item.product_image} 取；
 *       规格取订单明细快照 {@code order_item.product_spec}（买家实际购买规格）；</li>
 *   <li>金额一律格式化为“元”的两位小数字符串，保持与 SellerStatisticsDTO 相同的前端契约；</li>
 *   <li>聚合异常时返回空列表/空分页（不影响小程序的其它统计展示）。</li>
 * </ul>
 *
 * @author ht
 * @since 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SellerStatisticsExtraServiceImpl implements SellerStatisticsExtraService {

    /** 日期格式 yyyy-MM-dd */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 热销商品默认/最大返回条数 */
    private static final int DEFAULT_TOP_N = 10;
    private static final int MAX_TOP_N = 50;

    /** 分页默认/最大每页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 50;

    /** 图片对象型 image_list 元素中可能承载地址的键、视频扩展名等取值规则见 {@link ProductImageResolver} */

    private final SellerStatisticsMapper sellerStatisticsMapper;

    @Override
    public List<SellerHotProductDTO> getHotProducts(Long sellerId, String dateType, String startDate,
                                                    String endDate, Integer topN) {
        int limit = (topN == null || topN <= 0) ? DEFAULT_TOP_N : Math.min(topN, MAX_TOP_N);
        LocalDateTime[] range = resolveDateWindow(dateType, startDate, endDate);
        log.info("获取卖家热销商品, sellerId: {}, dateType: {}, startDate: {}, endDate: {}, topN: {}",
                sellerId, dateType, startDate, endDate, limit);

        try {
            List<Map<String, Object>> rows = sellerStatisticsMapper.selectHotProductsBySeller(
                    sellerId, range[0], range[1], limit);
            if (rows == null || rows.isEmpty()) {
                return Collections.emptyList();
            }
            List<SellerHotProductDTO> list = new ArrayList<>(rows.size());
            for (Map<String, Object> row : rows) {
                if (row == null) {
                    continue;
                }
                list.add(toHotProductDTO(row));
            }
            return list;
        } catch (Exception e) {
            log.error("获取卖家热销商品失败, sellerId: {}", sellerId, e);
            return Collections.emptyList();
        }
    }

    @Override
    public Map<String, Object> getDealUsers(Long sellerId, String dateType, String startDate,
                                            String endDate, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = (size <= 0) ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        LocalDateTime[] range = resolveDateWindow(dateType, startDate, endDate);
        log.info("获取卖家成交用户, sellerId: {}, dateType: {}, startDate: {}, endDate: {}, page: {}, size: {}",
                sellerId, dateType, startDate, endDate, safePage, safeSize);

        Map<String, Object> result = new HashMap<>(4);
        long total = safeLong(() -> sellerStatisticsMapper.countDealUsersBySeller(sellerId, range[0], range[1]));
        int offset = (safePage - 1) * safeSize;

        List<Map<String, Object>> rows = safeList(() -> sellerStatisticsMapper.selectDealUserPageBySeller(
                sellerId, range[0], range[1], offset, safeSize));

        List<SellerDealUserDTO> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            list.add(SellerDealUserDTO.builder()
                    .userId(toLongOrNull(row.get("userId")))
                    .nickname(trimToNull(row.get("nickname")))
                    .avatarUrl(trimToNull(row.get("avatarUrl")))
                    .orderCount(toLong(row.get("orderCount")))
                    .salesAmount(money(toDecimal(row.get("salesAmount"))))
                    .pendingShipment(toLong(row.get("pendingShipment")))
                    .shipped(toLong(row.get("shipped")))
                    .afterSalesCount(toLong(row.get("afterSalesCount")))
                    .refundAmount(money(toDecimal(row.get("refundAmount"))))
                    .profit(money(toDecimal(row.get("profitAmount"))))
                    .build());
        }

        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("list", list);
        return result;
    }

    // ==================== 需求13：热销商品分页 + 商品维度交易用户 ====================

    @Override
    public Map<String, Object> getHotProductsPage(Long sellerId, String dateType, String startDate,
                                                 String endDate, String sortBy, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = (size <= 0) ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        String safeSort = normalizeHotSortBy(sortBy);
        LocalDateTime[] range = resolveDateWindow(dateType, startDate, endDate);
        log.info("获取卖家热销商品分页, sellerId: {}, dateType: {}, sortBy: {}, page: {}, size: {}",
                sellerId, dateType, safeSort, safePage, safeSize);

        Map<String, Object> result = new HashMap<>(8);
        long total = safeLong(() -> sellerStatisticsMapper.countHotProductsBySeller(sellerId, range[0], range[1]));
        int offset = (safePage - 1) * safeSize;
        List<Map<String, Object>> rows = safeList(() -> sellerStatisticsMapper.selectHotProductsPageBySeller(
                sellerId, range[0], range[1], safeSort, offset, safeSize));

        List<SellerHotProductDTO> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            list.add(toHotProductDTO(row));
        }

        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("sortBy", safeSort);
        result.put("list", list);
        return result;
    }

    @Override
    public Map<String, Object> getProductDealUsers(Long sellerId, Long productId, String dateType, String startDate,
                                                  String endDate, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = (size <= 0) ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        LocalDateTime[] range = resolveDateWindow(dateType, startDate, endDate);
        log.info("获取卖家商品交易用户, sellerId: {}, productId: {}, dateType: {}, page: {}, size: {}",
                sellerId, productId, dateType, safePage, safeSize);

        Map<String, Object> result = new HashMap<>(8);
        // productId 缺失/非法时返回空分页，避免退化成“我的全部交易用户”
        if (productId == null || productId <= 0) {
            result.put("productId", null);
            result.put("total", 0L);
            result.put("page", safePage);
            result.put("size", safeSize);
            result.put("list", Collections.emptyList());
            return result;
        }

        long total = safeLong(() -> sellerStatisticsMapper.countProductDealUsersBySeller(
                sellerId, productId, range[0], range[1]));
        int offset = (safePage - 1) * safeSize;
        List<Map<String, Object>> rows = safeList(() -> sellerStatisticsMapper.selectProductDealUserPageBySeller(
                sellerId, productId, range[0], range[1], offset, safeSize));

        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            Map<String, Object> item = new HashMap<>(10);
            item.put("userId", toLongOrNull(row.get("userId")));
            item.put("nickname", trimToNull(row.get("nickname")));
            item.put("avatarUrl", trimToNull(row.get("avatarUrl")));
            item.put("orderCount", toLong(row.get("orderCount")));
            item.put("salesQuantity", toLong(row.get("salesQuantity")));
            item.put("salesAmount", money(toDecimal(row.get("salesAmount"))));
            item.put("firstPayTime", trimToNull(row.get("firstPayTime")));
            item.put("lastPayTime", trimToNull(row.get("lastPayTime")));
            list.add(item);
        }

        result.put("productId", productId);
        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("list", list);
        return result;
    }

    /**
     * 热销商品行 → DTO（TopN 榜单与分页列表共用，避免两处映射漂移）
     */
    private SellerHotProductDTO toHotProductDTO(Map<String, Object> row) {
        return SellerHotProductDTO.builder()
                .productId(toLongOrNull(row.get("productId")))
                .productName(trimToNull(row.get("productName")))
                .productImage(resolveProductImage(
                        asString(row.get("productImageList")),
                        asString(row.get("productMainImage")),
                        asString(row.get("orderProductImage"))))
                .productSpec(trimToNull(row.get("productSpec")))
                .salesQuantity(toLong(row.get("salesQuantity")))
                .salesAmount(money(toDecimal(row.get("salesAmount"))))
                .orderCount(toLong(row.get("orderCount")))
                .build();
    }

    /**
     * 排序字段白名单归一化：只放行 salesAmount / salesQuantity / orderCount，其它值回退 salesAmount
     */
    private String normalizeHotSortBy(String sortBy) {
        String value = sortBy == null ? "" : sortBy.trim();
        if ("salesQuantity".equalsIgnoreCase(value)) {
            return "salesQuantity";
        }
        if ("orderCount".equalsIgnoreCase(value)) {
            return "orderCount";
        }
        return "salesAmount";
    }

    // ==================== 时间窗口 ====================

    /**
     * 解析统计时间窗口（左闭右开 [start, end)），语义与 /user/seller/statistics 完全一致：
     * today 今日、yesterday 昨日、week|last7days 含今日往前 7 天、month|last30days 含今日往前 30 天、
     * custom 用 startDate/endDate（含当天）；参数非法时回退今日，避免无界全表统计。
     */
    private LocalDateTime[] resolveDateWindow(String dateType, String startDate, String endDate) {
        LocalDate today = LocalDate.now();
        String type = dateType == null ? "" : dateType.trim().toLowerCase();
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
            LocalDate start = parseDateOrNull(startDate);
            LocalDate end = parseDateOrNull(endDate);
            if (start != null && end != null && !start.isAfter(end)) {
                startTime = start.atStartOfDay();
                endTime = end.plusDays(1).atStartOfDay();
            } else {
                log.warn("自定义时间范围非法(dateType=custom, startDate={}, endDate={})，回退为今日窗口", startDate, endDate);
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

    // ==================== 商品图片 ====================

    /**
     * 商品图片取值：{@code sys_product.image_list} 首张图片 → {@code main_image}(cover)
     * → 订单明细快照图（{@code order_item.product_image}）。与管理端热销商品共用
     * {@link ProductImageResolver}，避免两端回退链不一致。返回原始路径，由小程序端统一补全域名。
     */
    private String resolveProductImage(String imageList, String mainImage, String orderImage) {
        return ProductImageResolver.resolve(imageList, mainImage, orderImage);
    }

    // ==================== 取值 / 降级辅助方法 ====================

    private List<Map<String, Object>> safeList(Supplier<List<Map<String, Object>>> supplier) {
        try {
            List<Map<String, Object>> rows = supplier.get();
            return rows != null ? rows : Collections.emptyList();
        } catch (Exception e) {
            log.warn("卖家统计列表查询异常，返回空列表: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private long safeLong(Supplier<Long> supplier) {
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

    /**
     * 取ID：无值/0 时返回 null（避免前端拿到 0 去跳转不存在的详情页）
     */
    private Long toLongOrNull(Object value) {
        long parsed = toLong(value);
        return parsed == 0L ? null : parsed;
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

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String trimToNull(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }
}
