package com.example.ht.payment.service.impl;

import com.example.ht.common.PageResult;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.RefundOrder;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.RefundOrderMapper;
import com.example.ht.payment.dto.AdminPaymentInfoDetailDTO;
import com.example.ht.payment.dto.AdminPaymentInfoOrderDTO;
import com.example.ht.payment.dto.AdminPaymentInfoQueryDTO;
import com.example.ht.payment.dto.AdminPaymentInfoRefundDTO;
import com.example.ht.payment.dto.AdminPaymentInfoRowDTO;
import com.example.ht.payment.dto.AdminPaymentInfoStatsDTO;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.AdminPaymentInfoMapper;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.AdminPaymentInfoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 管理端支付信息查询服务实现（需求6：支付信息查看-只读）
 *
 * <p>金额口径：本模块（payment_order/refund_order）金额列为 decimal(15,2)【单位：元】，直接返回/求和，
 * 无 amount_cent 分字段，不做 /100 换算；其余模块（如钱包流水 amount_cent 分）与本接口无关。
 *
 * <p>时间口径：dateType=today/yesterday/last7days/last30days 快捷区间，custom（或直接传 startDate/endDate）
 * 为自定义区间；统一按 payment_order.create_time（支付单创建时间）闭区间筛选；
 * dateType 无法识别且未传 startDate/endDate 时不加时间条件。
 *
 * <p>排序口径：sort ∈ {create_time(默认), pay_time, payment_amount}，order ∈ {asc, desc(默认)}，
 * 仅白名单字段进入 SQL（mapper XML 内二次白名单映射，防注入）；同值追加 id DESC 保证分页稳定。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminPaymentInfoServiceImpl implements AdminPaymentInfoService {

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final String SORT_CREATE_TIME = "create_time";
    private static final String SORT_PAY_TIME = "pay_time";
    private static final String SORT_AMOUNT = "payment_amount";

    private final AdminPaymentInfoMapper payInfoMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final RefundOrderMapper refundOrderMapper;

    @Override
    public PageResult<AdminPaymentInfoRowDTO> page(AdminPaymentInfoQueryDTO query) {
        AdminPaymentInfoQueryDTO q = normalize(query);
        String[] range = resolveTimeRange(q);

        long total = payInfoMapper.countPayInfo(
                trimToNull(q.getKeyword()), q.getUserId(), q.getPayStatus(),
                trimToNull(q.getPayMethod()), range[0], range[1]);

        long offset = (long) (q.getPage() - 1) * q.getSize();
        List<AdminPaymentInfoRowDTO> rows = payInfoMapper.selectPayInfoPage(
                offset, q.getSize(),
                trimToNull(q.getKeyword()), q.getUserId(), q.getPayStatus(),
                trimToNull(q.getPayMethod()), range[0], range[1],
                q.getSort(), q.getOrder());

        List<AdminPaymentInfoRowDTO> safeRows = rows == null ? new ArrayList<>() : rows;
        for (AdminPaymentInfoRowDTO row : safeRows) {
            row.setPayStatusLabel(payStatusText(row.getPayStatus()));
            row.setRefundStatusLabel(refundStatusText(row.getRefundStatus()));
        }
        log.info("管理端支付信息分页查询: page={}, size={}, total={}", q.getPage(), q.getSize(), total);
        return new PageResult<>(safeRows, total, q.getPage(), q.getSize());
    }

    @Override
    public AdminPaymentInfoStatsDTO stats(AdminPaymentInfoQueryDTO query) {
        AdminPaymentInfoQueryDTO q = normalize(query);
        String[] range = resolveTimeRange(q);

        AdminPaymentInfoStatsDTO dto = payInfoMapper.selectPayInfoStats(
                trimToNull(q.getKeyword()), q.getUserId(), q.getPayStatus(),
                trimToNull(q.getPayMethod()), range[0], range[1]);
        if (dto == null) {
            // 防御：聚合SQL异常时返回零值卡，避免前端渲染报错
            dto = new AdminPaymentInfoStatsDTO();
            dto.setTotalCount(0L);
            dto.setSuccessAmount(BigDecimal.ZERO);
            dto.setFailCount(0L);
            dto.setRefundAmount(BigDecimal.ZERO);
        }
        log.info("管理端支付信息汇总查询: total={}, fail={}",
                dto.getTotalCount(), dto.getFailCount());
        return dto;
    }

    @Override
    public AdminPaymentInfoDetailDTO detail(Long paymentId) {
        if (paymentId == null || paymentId <= 0) {
            throw new BusinessException(400, "paymentId 不合法");
        }
        PaymentOrder paymentOrder = paymentOrderMapper.selectById(paymentId);
        if (paymentOrder == null) {
            throw new BusinessException(404, "支付信息不存在: paymentId=" + paymentId);
        }

        AdminPaymentInfoDetailDTO detail = new AdminPaymentInfoDetailDTO();
        detail.setPaymentOrder(paymentOrder);

        // 业务订单摘要：bizOrderNo -> order_info.order_no
        try {
            if (StringUtils.hasText(paymentOrder.getBizOrderNo())) {
                OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(paymentOrder.getBizOrderNo());
                if (orderInfo != null) {
                    detail.setOrderInfo(toOrderDTO(orderInfo));
                }
            }
        } catch (Exception e) {
            log.warn("查询支付单关联业务订单摘要失败: paymentId={}, bizOrderNo={}, error={}",
                    paymentId, paymentOrder.getBizOrderNo(), e.getMessage());
        }

        // 关联退款记录：refund_order.pay_order_no = payment_order.pay_order_no（含部分退款多次记录）
        try {
            List<RefundOrder> refunds = refundOrderMapper.selectByPayOrderNo(paymentOrder.getPayOrderNo());
            if (refunds == null || refunds.isEmpty()) {
                detail.setRefunds(Collections.emptyList());
            } else {
                List<AdminPaymentInfoRefundDTO> list = new ArrayList<>(refunds.size());
                for (RefundOrder ro : refunds) {
                    list.add(toRefundDTO(ro));
                }
                detail.setRefunds(list);
            }
        } catch (Exception e) {
            log.warn("查询支付单关联退款记录失败: paymentId={}, payOrderNo={}, error={}",
                    paymentId, paymentOrder.getPayOrderNo(), e.getMessage());
            detail.setRefunds(Collections.emptyList());
        }
        log.info("管理端支付信息详情查询: paymentId={}, payOrderNo={}", paymentId, paymentOrder.getPayOrderNo());
        return detail;
    }

    // ==================== 私有方法 ====================

    /** 统一规范化查询条件（页码/每页大小/排序白名单）。 */
    private AdminPaymentInfoQueryDTO normalize(AdminPaymentInfoQueryDTO query) {
        AdminPaymentInfoQueryDTO q = query == null ? new AdminPaymentInfoQueryDTO() : query;
        if (q.getPage() == null || q.getPage() < 1) {
            q.setPage(1);
        }
        if (q.getSize() == null || q.getSize() < 1) {
            q.setSize(20);
        } else if (q.getSize() > 100) {
            q.setSize(100); // size 上限 100
        }
        String sort = trimToNull(q.getSort());
        if (sort == null) {
            sort = SORT_CREATE_TIME;
        } else if (!SORT_CREATE_TIME.equals(sort) && !SORT_PAY_TIME.equals(sort) && !SORT_AMOUNT.equals(sort)) {
            log.warn("排序字段不在白名单({}/{}/{}), 回退默认 create_time: {}", SORT_CREATE_TIME, SORT_PAY_TIME, SORT_AMOUNT, sort);
            sort = SORT_CREATE_TIME;
        }
        q.setSort(sort);

        String order = trimToNull(q.getOrder());
        if (order == null || (!"asc".equalsIgnoreCase(order) && !"desc".equalsIgnoreCase(order))) {
            order = "desc";
        } else {
            order = order.toLowerCase();
        }
        q.setOrder(order);
        return q;
    }

    /**
     * 解析时间区间，返回 [startTime, endTime]（yyyy-MM-dd HH:mm:ss），未命中/未传为 null。
     * 统一按 create_time 筛选；快捷区间含首尾整天；custom 取 startDate/endDate（date 则整天含尾）。
     */
    private String[] resolveTimeRange(AdminPaymentInfoQueryDTO q) {
        LocalDate today = LocalDate.now();
        String dateType = trimToNull(q.getDateType());
        String startDate = trimToNull(q.getStartDate());
        String endDate = trimToNull(q.getEndDate());

        LocalDateTime start = null;
        LocalDateTime end = null;
        if (dateType != null) {
            switch (dateType.toLowerCase()) {
                case "today":
                    start = today.atStartOfDay();
                    end = today.atTime(23, 59, 59);
                    break;
                case "yesterday": {
                    LocalDate yesterday = today.minusDays(1);
                    start = yesterday.atStartOfDay();
                    end = yesterday.atTime(23, 59, 59);
                    break;
                }
                case "last7days":
                    start = today.minusDays(6).atStartOfDay();
                    end = today.atTime(23, 59, 59);
                    break;
                case "last30days":
                    start = today.minusDays(29).atStartOfDay();
                    end = today.atTime(23, 59, 59);
                    break;
                default:
                    // custom 或未知值：走自定义（传了 startDate/endDate 才生效）
                    if (startDate != null || endDate != null) {
                        start = parseDateBound(startDate, true);
                        end = parseDateBound(endDate, false);
                    }
                    break;
            }
        } else if (startDate != null || endDate != null) {
            // 未传 dateType 但传了 startDate/endDate，视为自定义区间
            start = parseDateBound(startDate, true);
            end = parseDateBound(endDate, false);
        }

        String[] range = new String[2];
        range[0] = start == null ? null : start.format(DATE_TIME_FMT);
        range[1] = end == null ? null : end.format(DATE_TIME_FMT);
        return range;
    }

    /** 解析单个边界：date 型取整天（开始 00:00:00 / 结束 23:59:59），datetime 型原样（秒精度）。 */
    private LocalDateTime parseDateBound(String value, boolean isStart) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        try {
            return LocalDateTime.parse(v, DATE_TIME_FMT);
        } catch (DateTimeParseException ignored) {
            // fallthrough：尝试纯日期
        }
        try {
            LocalDate d = LocalDate.parse(v, DATE_FMT);
            return isStart ? d.atStartOfDay() : d.atTime(23, 59, 59);
        } catch (DateTimeParseException e) {
            throw new BusinessException(400,
                    "时间参数格式错误，应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss：" + v);
        }
    }

    private AdminPaymentInfoOrderDTO toOrderDTO(OrderInfo oi) {
        AdminPaymentInfoOrderDTO dto = new AdminPaymentInfoOrderDTO();
        dto.setOrderId(oi.getId());
        dto.setOrderNo(oi.getOrderNo());
        dto.setOrderType(oi.getOrderType());
        dto.setOrderStatus(oi.getOrderStatus());
        dto.setOrderPayStatus(oi.getPayStatus());
        dto.setUserId(oi.getUserId());
        dto.setSellerId(oi.getSellerId());
        dto.setProductId(oi.getProductId());
        dto.setProductName(oi.getProductName());
        dto.setQuantity(oi.getQuantity());
        dto.setTotalAmount(oi.getTotalAmount());
        dto.setRemark(oi.getRemark());
        dto.setCreateTime(oi.getCreateTime());
        return dto;
    }

    private AdminPaymentInfoRefundDTO toRefundDTO(RefundOrder ro) {
        AdminPaymentInfoRefundDTO dto = new AdminPaymentInfoRefundDTO();
        dto.setRefundId(ro.getId());
        dto.setRefundNo(ro.getRefundNo());
        dto.setRefundType(ro.getRefundType());
        dto.setRefundStatus(ro.getRefundStatus());
        dto.setRefundStatusLabel(refundStatusText(ro.getRefundStatus()));
        dto.setRefundAmount(ro.getRefundAmount());
        dto.setRefundReason(ro.getRefundReason());
        dto.setDescription(ro.getDescription());
        dto.setThirdRefundNo(ro.getThirdRefundNo());
        dto.setRefundTime(ro.getRefundTime());
        dto.setOperatorId(ro.getOperatorId());
        dto.setAuditRemark(ro.getAuditRemark());
        dto.setCreateTime(ro.getCreateTime());
        return dto;
    }

    /**
     * 支付状态文本：依据 {@link PaymentStatus}（1-待支付 2-支付中 3-支付成功 4-支付失败 5-已关闭 6-已退款，
     * 7-退款失败预留）；未知编码回退 "未知(编码)"，避免枚举 fromCode 抛异常。
     */
    private String payStatusText(Integer code) {
        if (code == null) {
            return null;
        }
        for (PaymentStatus status : PaymentStatus.values()) {
            if (status.getCode() == code) {
                return status.getDescription();
            }
        }
        return "未知(" + code + ")";
    }

    /**
     * 退款状态文本：refund_order.refund_status（1-申请中 2-退款中 3-退款成功 4-退款失败 5-已关闭）。
     */
    private String refundStatusText(Integer code) {
        if (code == null) {
            return null;
        }
        switch (code) {
            case 1: return "申请中";
            case 2: return "退款中";
            case 3: return "退款成功";
            case 4: return "退款失败";
            case 5: return "已关闭";
            default: return "未知(" + code + ")";
        }
    }

    private String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
