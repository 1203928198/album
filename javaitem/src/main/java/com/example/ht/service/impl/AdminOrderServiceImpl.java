package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.PageResult;
import com.example.ht.dto.AdminOrderDTO;
import com.example.ht.dto.AdminOrderQueryDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderItem;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.OrderItemMapper;
import com.example.ht.user.entity.User;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.service.AdminOrderService;
import com.example.ht.user.service.UserService;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 管理后台订单管理Service实现类
 *
 * @author ht
 * @since 2024-01-01
 */
@Service
@Slf4j
public class AdminOrderServiceImpl extends ServiceImpl<OrderInfoMapper, OrderInfo> implements AdminOrderService {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private UserService userService;

    @Autowired
    private OrderItemMapper  orderItemMapper;

    @Autowired
    private com.example.ht.service.IdempotentService idempotentService;

    @Autowired
    private PaymentOrderMapper paymentOrderMapper;

    @Autowired(required = false)
    private com.example.ht.newdata.service.AdminComplaintOrderService complaintOrderService;

    @Autowired
    private com.example.ht.service.AdminRefundService adminRefundService;

    @Autowired
    private com.example.ht.mapper.RefundOrderMapper refundOrderMapper;

    @Autowired
    private com.example.ht.mapper.OrderInterventionMapper interventionMapper;

    @Autowired(required = false)
    private com.example.ht.security.OrderIdentityCryptoService orderIdentityCryptoService;

    @Override
    public PageResult<AdminOrderDTO> getOrderList(AdminOrderQueryDTO queryDTO) {
        log.info("管理后台查询订单列表: {}", queryDTO);

        // 构建查询条件
        LambdaQueryWrapper<OrderInfo> wrapper = new LambdaQueryWrapper<>();

        // 关键词搜索（订单号、商品名称、微信交易单号）
        if (StringUtils.hasText(queryDTO.getKeyword())) {
            // 先查询 payment_order 表中微信交易单号匹配的业务订单号
            List<String> matchedOrderNos = null;
            try {
                matchedOrderNos = paymentOrderMapper.selectBizOrderNosByChannelTradeNo(queryDTO.getKeyword());
            } catch (Exception e) {
                log.warn("按微信交易单号查询失败: {}", e.getMessage());
            }

            List<String> finalMatchedOrderNos = matchedOrderNos;
            wrapper.and(w -> {
                w.like(OrderInfo::getOrderNo, queryDTO.getKeyword())
                        .or().like(OrderInfo::getProductName, queryDTO.getKeyword());
                if (finalMatchedOrderNos != null && !finalMatchedOrderNos.isEmpty()) {
                    w.or().in(OrderInfo::getOrderNo, finalMatchedOrderNos);
                }
            });
        }

        // 订单号搜索
        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(OrderInfo::getOrderNo, queryDTO.getOrderNo());
        }

        // 买家筛选
        if (queryDTO.getBuyerId() != null) {
            wrapper.eq(OrderInfo::getUserId, queryDTO.getBuyerId());
        }

        // 卖家筛选
        if (queryDTO.getSellerId() != null) {
            wrapper.eq(OrderInfo::getSellerId, queryDTO.getSellerId());
        }

        // 商品筛选
        if (queryDTO.getProductId() != null) {
            wrapper.eq(OrderInfo::getProductId, queryDTO.getProductId());
        }

        // 订单状态筛选
        if (queryDTO.getOrderStatus() != null) {
            wrapper.eq(OrderInfo::getOrderStatus, queryDTO.getOrderStatus());
        }

        // 金额范围
        if (StringUtils.hasText(queryDTO.getMinAmount())) {
            wrapper.ge(OrderInfo::getTotalAmount, new BigDecimal(queryDTO.getMinAmount()));
        }
        if (StringUtils.hasText(queryDTO.getMaxAmount())) {
            wrapper.le(OrderInfo::getTotalAmount, new BigDecimal(queryDTO.getMaxAmount()));
        }

        // 时间范围
        if (StringUtils.hasText(queryDTO.getStartTime())) {
            wrapper.ge(OrderInfo::getCreateTime, LocalDateTime.parse(queryDTO.getStartTime() + " 00:00:00", FORMATTER));
        }
        if (StringUtils.hasText(queryDTO.getEndTime())) {
            wrapper.le(OrderInfo::getCreateTime, LocalDateTime.parse(queryDTO.getEndTime() + " 23:59:59", FORMATTER));
        }

        // 排序
        if ("create_time".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(OrderInfo::getCreateTime);
            } else {
                wrapper.orderByDesc(OrderInfo::getCreateTime);
            }
        } else if ("total_amount".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(OrderInfo::getTotalAmount);
            } else {
                wrapper.orderByDesc(OrderInfo::getTotalAmount);
            }
        } else {
            wrapper.orderByDesc(OrderInfo::getCreateTime);
        }

        // 分页查询
        Page<OrderInfo> page = new Page<>(queryDTO.getPage(), queryDTO.getSize());
        IPage<OrderInfo> result = this.page(page, wrapper);

        // 批量查询订单项，用于补充商品名称（order_info.product_name 可能为空）
        List<String> orderNos = new ArrayList<>();
        for (OrderInfo oi : result.getRecords()) {
            orderNos.add(oi.getOrderNo());
        }
        Map<String, OrderItem> firstItemMap = new HashMap<>();
        if (!orderNos.isEmpty()) {
            try {
                List<OrderItem> allItems = orderItemMapper.selectByOrderNos(orderNos);
                for (OrderItem item : allItems) {
                    // 每个订单只取第一个订单项
                    firstItemMap.putIfAbsent(item.getOrderNo(), item);
                }
            } catch (Exception e) {
                log.warn("批量查询订单项失败: {}", e.getMessage());
            }
        }

        // 转换为DTO
        List<AdminOrderDTO> dtoList = new ArrayList<>();
        for (OrderInfo orderInfo : result.getRecords()) {
            AdminOrderDTO dto = convertToDTO(orderInfo);

            // 从 order_item 补充商品名称（与小程序端保持一致）
            if (!StringUtils.hasText(dto.getProductName())) {
                OrderItem firstItem = firstItemMap.get(orderInfo.getOrderNo());
                if (firstItem != null) {
                    dto.setProductName(firstItem.getProductName());
                    if (!StringUtils.hasText(dto.getProductImage())) {
                        dto.setProductImage(firstItem.getProductImage());
                    }
                }
            }

            // 查询支付订单信息，补充 payType 和 payMethod
            try {
                PaymentOrder paymentOrder = paymentOrderMapper.selectByBizOrderNo(orderInfo.getOrderNo());
                if (paymentOrder != null) {
                    if (dto.getPayType() == null || dto.getPayType().isEmpty()) {
                        dto.setPayType(paymentOrder.getPayType());
                    }
                    if (dto.getPayMethod() == null || dto.getPayMethod().isEmpty()) {
                        dto.setPayMethod(paymentOrder.getPayMethod());
                    }
                }
            } catch (Exception e) {
                log.warn("查询支付订单信息失败: orderNo={}, error={}", orderInfo.getOrderNo(), e.getMessage());
            }

            // 查询退款单信息（退货物流等），用于前端区分退货状态
            try {
                com.example.ht.entity.RefundOrder refundOrder = refundOrderMapper.selectByBizOrderNo(orderInfo.getOrderNo());
                if (refundOrder != null) {
                    dto.setRefundNo(refundOrder.getRefundNo());
                    dto.setRefundType(refundOrder.getRefundType());
                    dto.setRefundStatus(refundOrder.getRefundStatus());
                    dto.setRefundAmount(refundOrder.getRefundAmount());
                    dto.setReturnExpressCompany(refundOrder.getReturnExpressCompany());
                    dto.setReturnExpressNo(refundOrder.getReturnExpressNo());
                    if (refundOrder.getReturnShipTime() != null) {
                        dto.setReturnShipTime(refundOrder.getReturnShipTime().format(FORMATTER));
                    }
                }
            } catch (Exception e) {
                log.warn("查询退款单信息失败: orderNo={}, error={}", orderInfo.getOrderNo(), e.getMessage());
            }

            dtoList.add(dto);
        }

        return new PageResult<>(dtoList, result.getTotal(), queryDTO.getPage(), queryDTO.getSize());
    }

    @Override
    public AdminOrderDTO getOrderDetail(Long orderId) {
        log.info("管理后台查询订单详情: orderId={}", orderId);

        OrderInfo orderInfo = this.getById(orderId);
        if (orderInfo == null) {
            throw new BusinessException(404, "订单不存在");
        }
        AdminOrderDTO adminOrderDTO = convertToDTO(orderInfo);
        List<OrderItem> orderItems = orderItemMapper.selectByOrderNo(orderInfo.getOrderNo());
        if(orderItems != null &&  orderItems.size() > 0){
            adminOrderDTO.setOrderItems(orderItems);
        }

        // 查询支付订单信息
        try {
            PaymentOrder paymentOrder = paymentOrderMapper.selectByBizOrderNo(orderInfo.getOrderNo());
            if (paymentOrder != null) {
                adminOrderDTO.setPayOrderNo(paymentOrder.getPayOrderNo());
                adminOrderDTO.setThirdPayNo(paymentOrder.getThirdPayNo());
                adminOrderDTO.setChannelTradeNo(paymentOrder.getChannelTradeNo());
                adminOrderDTO.setPartyOrderId(paymentOrder.getPartyOrderId());
                adminOrderDTO.setPayAmt(paymentOrder.getPayAmt());
                adminOrderDTO.setSettlementAmt(paymentOrder.getSettlementAmt());
                adminOrderDTO.setFeeAmount(paymentOrder.getFeeAmount());
                adminOrderDTO.setActualAmount(paymentOrder.getActualAmount());
                // 设置实际支付方式
                adminOrderDTO.setPayType(paymentOrder.getPayType());
                // 如果transactionId为空，使用支付订单的流水号
                if (adminOrderDTO.getTransactionId() == null) {
                    adminOrderDTO.setTransactionId(paymentOrder.getThirdPayNo());
                }
                // 如果payMethod为空，使用支付订单的支付方式
                if (adminOrderDTO.getPayMethod() == null || adminOrderDTO.getPayMethod().isEmpty()) {
                    adminOrderDTO.setPayMethod(paymentOrder.getPayMethod());
                }
                log.info("查询到支付订单信息: payOrderNo={}, channelTradeNo={}",
                    paymentOrder.getPayOrderNo(), paymentOrder.getChannelTradeNo());
            }
        } catch (Exception e) {
            log.warn("查询支付订单信息失败: orderNo={}, error={}", orderInfo.getOrderNo(), e.getMessage());
        }

        // 查询退款单信息（退货物流等）
        try {
            com.example.ht.entity.RefundOrder refundOrder = refundOrderMapper.selectByBizOrderNo(orderInfo.getOrderNo());
            if (refundOrder != null) {
                adminOrderDTO.setRefundNo(refundOrder.getRefundNo());
                adminOrderDTO.setRefundType(refundOrder.getRefundType());
                adminOrderDTO.setRefundStatus(refundOrder.getRefundStatus());
                adminOrderDTO.setRefundReason(refundOrder.getRefundReason());
                adminOrderDTO.setRefundAmount(refundOrder.getRefundAmount());
                adminOrderDTO.setRefundDescription(refundOrder.getDescription());
                // 退货物流信息
                adminOrderDTO.setReturnExpressCompany(refundOrder.getReturnExpressCompany());
                adminOrderDTO.setReturnExpressNo(refundOrder.getReturnExpressNo());
                if (refundOrder.getReturnShipTime() != null) {
                    adminOrderDTO.setReturnShipTime(refundOrder.getReturnShipTime().format(FORMATTER));
                }
            }
        } catch (Exception e) {
            log.warn("查询退款单信息失败: orderNo={}, error={}", orderInfo.getOrderNo(), e.getMessage());
        }

        // 查询平台介入/判决信息
        try {
            com.example.ht.entity.OrderIntervention intervention = interventionMapper.selectLatestByOrderNo(orderInfo.getOrderNo());
            if (intervention != null) {
                adminOrderDTO.setInterventionNo(intervention.getInterventionNo());
                adminOrderDTO.setInterventionStatus(intervention.getStatus());
                adminOrderDTO.setJudgmentResult(intervention.getJudgmentResult());
                adminOrderDTO.setCompensationAmount(intervention.getCompensationAmount());
                adminOrderDTO.setJudgmentDesc(intervention.getResult());
                if (intervention.getJudgmentTime() != null) {
                    adminOrderDTO.setJudgmentTime(intervention.getJudgmentTime().format(FORMATTER));
                }
                // 判决结果文本
                if (intervention.getJudgmentResult() != null) {
                    switch (intervention.getJudgmentResult()) {
                        case 1: adminOrderDTO.setJudgmentResultText("支持买家(仅退款)"); break;
                        case 2: adminOrderDTO.setJudgmentResultText("支持卖家"); break;
                        case 3: adminOrderDTO.setJudgmentResultText("部分退款"); break;
                        case 4: adminOrderDTO.setJudgmentResultText("支持买家(退货退款)"); break;
                        default: adminOrderDTO.setJudgmentResultText("已判决"); break;
                    }
                }
            }
        } catch (Exception e) {
            log.warn("查询介入信息失败: orderNo={}, error={}", orderInfo.getOrderNo(), e.getMessage());
        }

        return adminOrderDTO;
    }

    @Override
    public AdminOrderDTO getOrderDetailByNo(String orderNo) {
        log.info("管理后台根据订单号查询订单详情: orderNo={}", orderNo);

        OrderInfo orderInfo = this.getOne(
            new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderNo, orderNo)
        );
        if (orderInfo == null) {
            throw new BusinessException(404, "订单不存在");
        }

        // 复用已有的按ID查询方法
        return getOrderDetail(orderInfo.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean forceCancelOrder(Long orderId, String reason) {
        log.info("管理后台强制取消订单: orderId={}, reason={}", orderId, reason);

        OrderInfo orderInfo = this.getById(orderId);
        if (orderInfo == null) {
            throw new BusinessException(404, "订单不存在");
        }

        // 检查订单状态
        if (orderInfo.getOrderStatus() == OrderStatus.CANCELED.getCode()) {
            throw new BusinessException(400, "订单已取消");
        }
        if (orderInfo.getOrderStatus() == OrderStatus.COMPLETED.getCode()) {
            throw new BusinessException(400, "订单已完成，无法取消");
        }

        orderInfo.setOrderStatus(OrderStatus.CANCELED.getCode());
        orderInfo.setCancelTime(LocalDateTime.now());
        orderInfo.setCancelReason(reason);
        orderInfo.setUpdateTime(LocalDateTime.now());

        boolean success = this.updateById(orderInfo);
        if (success) {
            log.info("订单强制取消成功: orderId={}, reason={}", orderId, reason);
        }

        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean forceCompleteOrder(Long orderId, String reason) {
        log.info("管理后台强制完成订单: orderId={}, reason={}", orderId, reason);

        OrderInfo orderInfo = this.getById(orderId);
        if (orderInfo == null) {
            throw new BusinessException(404, "订单不存在");
        }

        // 检查订单状态
        if (orderInfo.getOrderStatus() == OrderStatus.COMPLETED.getCode()) {
            throw new BusinessException(400, "订单已完成");
        }
        if (orderInfo.getOrderStatus() == OrderStatus.CANCELED.getCode()) {
            throw new BusinessException(400, "订单已取消，无法完成");
        }

        orderInfo.setOrderStatus(OrderStatus.COMPLETED.getCode());
        orderInfo.setReceiveTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());

        boolean success = this.updateById(orderInfo);
        if (success) {
            log.info("订单强制完成成功: orderId={}, reason={}", orderId, reason);
        }

        return success;
    }

    @Override
    public Map<String, Object> getOrderStatistics() {
        log.info("管理后台查询订单统计信息");

        Map<String, Object> result = new HashMap<>();

        // 总订单数
        long totalOrders = this.count();

        // 已完成订单数
        long completedOrders = this.count(new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderStatus, 3));

        // 待处理订单数（待付款+待发货+待收货）
        long pendingOrders = this.count(new LambdaQueryWrapper<OrderInfo>()
                .in(OrderInfo::getOrderStatus, Arrays.asList(OrderStatus.WAIT_PAY.getCode(), OrderStatus.WAIT_SHIP.getCode(), OrderStatus.WAIT_RECEIVE.getCode())));

        // 已取消订单数
        long cancelledOrders = this.count(new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderStatus, 4));

        // 今日订单数
        LocalDateTime today = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
        long todayOrders = this.count(new LambdaQueryWrapper<OrderInfo>().ge(OrderInfo::getCreateTime, today));

        // 本月订单数
        LocalDateTime monthStart = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        long monthOrders = this.count(new LambdaQueryWrapper<OrderInfo>().ge(OrderInfo::getCreateTime, monthStart));

        // 计算总销售额（已支付订单的总金额）
        List<OrderInfo> paidOrders = this.list(new LambdaQueryWrapper<OrderInfo>()
                .in(OrderInfo::getOrderStatus, Arrays.asList(1, 2, 3, 5, 6))); // 已支付、待发货、待收货、已完成、退款中、已退款
        long totalSales = paidOrders.stream()
                .map(order -> order.getTotalAmount() != null ? order.getTotalAmount().longValue() : 0L)
                .reduce(0L, Long::sum);

        // 今日销售额
        List<OrderInfo> todayPaidOrders = this.list(new LambdaQueryWrapper<OrderInfo>()
                .ge(OrderInfo::getCreateTime, today)
                .in(OrderInfo::getOrderStatus, Arrays.asList(1, 2, 3, 5, 6)));
        long todaySales = todayPaidOrders.stream()
                .map(order -> order.getTotalAmount() != null ? order.getTotalAmount().longValue() : 0L)
                .reduce(0L, Long::sum);

        // 提现金额（需要从wallet相关表查询，这里暂时返回0）
        long totalWithdrawAmount = 0L;
        
        // 已结算金额（需要从wallet相关表查询，这里暂时返回0）
        long totalSettledAmount = 0L;
        
        // 访问人数和访问次数（需要从访问统计表查询，暂时返回默认值）
        long totalVisitors = totalOrders; // 简化计算：假设每个订单对应一个访客
        long totalPageViews = totalOrders * 3; // 简化计算：平均每个订单3次页面访问
        
        // 朋友圈分享数（需要从分享统计表查询，暂时返回默认值）
        long totalShares = (long)(totalOrders * 0.2); // 简化计算：20%的订单会分享
        
        // 订单投诉数量（从投诉表查询）
        long totalComplaints = 0L;
        if (complaintOrderService != null) {
            totalComplaints = complaintOrderService.count();
        }

        result.put("totalOrders", totalOrders);
        result.put("completedOrders", completedOrders);
        result.put("pendingOrders", pendingOrders);
        result.put("cancelledOrders", cancelledOrders);
        result.put("todayOrders", todayOrders);
        result.put("monthOrders", monthOrders);
        result.put("completionRate", totalOrders > 0 ? String.format("%.1f%%", (double) completedOrders / totalOrders * 100) : "0%");
        
        // Dashboard需要的额外数据
        result.put("totalSales", totalSales);
        result.put("todaySales", todaySales);
        result.put("totalWithdrawAmount", totalWithdrawAmount);
        result.put("totalSettledAmount", totalSettledAmount);
        result.put("totalVisitors", totalVisitors);
        result.put("totalPageViews", totalPageViews);
        result.put("totalShares", totalShares);
        result.put("totalComplaints", totalComplaints);

        return result;
    }

    @Override
    public Map<String, Object> getOrderStatusStatistics() {
        log.info("管理后台查询订单状态统计");

        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> statusList = new ArrayList<>();

        // 各状态订单数量
        String[] statusNames = {"待付款", "待发货", "待收货", "已完成", "已取消", "退款中", "已退款"};
        for (int i = 0; i < statusNames.length; i++) {
            long count = this.count(new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderStatus, i));

            Map<String, Object> statusMap = new HashMap<>();
            statusMap.put("status", i);
            statusMap.put("statusName", statusNames[i]);
            statusMap.put("count", count);
            statusList.add(statusMap);
        }

        result.put("statusList", statusList);

        return result;
    }

    @Override
    public Map<String, Object> getOrderTrend(int days) {
        log.info("管理后台查询订单趋势: days={}", days);

        Map<String, Object> result = new HashMap<>();
        List<String> dates = new ArrayList<>();
        List<Long> counts = new ArrayList<>();

        LocalDateTime endDate = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59);

        for (int i = days - 1; i >= 0; i--) {
            LocalDateTime dayStart = endDate.minusDays(i).withHour(0).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime dayEnd = endDate.minusDays(i).withHour(23).withMinute(59).withSecond(59);

            long count = this.count(new LambdaQueryWrapper<OrderInfo>()
                    .ge(OrderInfo::getCreateTime, dayStart)
                    .le(OrderInfo::getCreateTime, dayEnd));

            dates.add(dayStart.format(DateTimeFormatter.ofPattern("MM-dd")));
            counts.add(count);
        }

        result.put("dates", dates);
        result.put("counts", counts);

        return result;
    }

    // ========== 批量操作（最小占位实现） ==========
    @Override
    public com.example.ht.dto.BatchOperationResultDTO batchShipOrders(com.example.ht.dto.BatchOrderOperationDTO operationDTO) {
        return buildAndSaveBatchResult(operationDTO, "batch_ship");
    }

    @Override
    public com.example.ht.dto.BatchOperationResultDTO batchCancelOrders(com.example.ht.dto.BatchOrderOperationDTO operationDTO) {
        return buildAndSaveBatchResult(operationDTO, "batch_cancel");
    }

    @Override
    public com.example.ht.dto.BatchOperationResultDTO batchCompleteOrders(com.example.ht.dto.BatchOrderOperationDTO operationDTO) {
        return buildAndSaveBatchResult(operationDTO, "batch_complete");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public com.example.ht.dto.BatchOperationResultDTO batchRefundOrders(com.example.ht.dto.BatchOrderOperationDTO operationDTO) {
        log.info("【管理后台】批量退款开始: orderIds={}, operatorId={}", operationDTO.getOrderIds(), operationDTO.getOperatorId());

        String key = operationDTO.getIdempotentKey();
        if (key == null || key.isEmpty()) {
            key = idempotentService.generateKey("batch_refund", operationDTO.getOrderIds(), operationDTO.getOperatorId());
            operationDTO.setIdempotentKey(key);
        }

        com.example.ht.dto.BatchOperationResultDTO result = new com.example.ht.dto.BatchOperationResultDTO();
        List<Long> orderIds = operationDTO.getOrderIds();
        int total = orderIds == null ? 0 : orderIds.size();
        int successCount = 0;
        int failureCount = 0;
        List<com.example.ht.dto.BatchOperationResultDTO.FailureDetail> failures = new ArrayList<>();

        long startTime = System.currentTimeMillis();

        if (orderIds != null) {
            // 收集所有退款单号
            List<String> refundNos = new ArrayList<>();

            for (Long orderId : orderIds) {
                try {
                    // 查询订单
                    OrderInfo order = this.getById(orderId);
                    if (order == null) {
                        failureCount++;
                        com.example.ht.dto.BatchOperationResultDTO.FailureDetail detail = new com.example.ht.dto.BatchOperationResultDTO.FailureDetail();
                        detail.setOrderId(orderId);
                        detail.setReason("订单不存在");
                        failures.add(detail);
                        continue;
                    }

                    // 查询是否有退款单
                    com.example.ht.entity.RefundOrder refundOrder = refundOrderMapper.selectByBizOrderNo(order.getOrderNo());
                    if (refundOrder != null) {
                        refundNos.add(refundOrder.getRefundNo());
                    } else {
                        failureCount++;
                        com.example.ht.dto.BatchOperationResultDTO.FailureDetail detail = new com.example.ht.dto.BatchOperationResultDTO.FailureDetail();
                        detail.setOrderId(orderId);
                        detail.setOrderNo(order.getOrderNo());
                        detail.setReason("无退款申请记录");
                        failures.add(detail);
                    }
                } catch (Exception e) {
                    log.error("【管理后台】批量退款查询失败: orderId={}", orderId, e);
                    failureCount++;
                    com.example.ht.dto.BatchOperationResultDTO.FailureDetail detail = new com.example.ht.dto.BatchOperationResultDTO.FailureDetail();
                    detail.setOrderId(orderId);
                    detail.setReason("查询失败: " + e.getMessage());
                    failures.add(detail);
                }
            }

            // 执行批量退款
            if (!refundNos.isEmpty()) {
                int batchSuccess = adminRefundService.batchExecuteRefund(refundNos, operationDTO.getOperatorId());
                successCount = batchSuccess;
                failureCount += (refundNos.size() - batchSuccess);
            }
        }

        long endTime = System.currentTimeMillis();

        result.setTotalCount(total);
        result.setSuccessCount(successCount);
        result.setFailureCount(failureCount);
        result.setSkippedCount(0);
        result.setAllSuccess(failureCount == 0 && successCount == total);
        result.setBatchNumber(key);
        result.setProcessingTime(endTime - startTime);
        result.setFailures(failures);

        idempotentService.save(key, result, 3600);

        log.info("【管理后台】批量退款完成: total={}, success={}, failure={}, time={}ms",
            total, successCount, failureCount, endTime - startTime);

        return result;
    }

    @Override
    public com.example.ht.dto.BatchOperationResultDTO batchUpdateOrderStatus(com.example.ht.dto.BatchOrderOperationDTO operationDTO) {
        return buildAndSaveBatchResult(operationDTO, "batch_status");
    }

    @Override
    public com.example.ht.dto.BatchOperationResultDTO getBatchOperationResult(String idempotentKey) {
        return idempotentService.get(idempotentKey, com.example.ht.dto.BatchOperationResultDTO.class);
    }

    private com.example.ht.dto.BatchOperationResultDTO buildAndSaveBatchResult(com.example.ht.dto.BatchOrderOperationDTO dto, String prefix) {
        String key = dto.getIdempotentKey();
        if (key == null || key.isEmpty()) {
            key = idempotentService.generateKey(prefix, dto.getOrderIds(), dto.getOperatorId());
            dto.setIdempotentKey(key);
        }
        com.example.ht.dto.BatchOperationResultDTO result = new com.example.ht.dto.BatchOperationResultDTO();
        int total = dto.getOrderIds() == null ? 0 : dto.getOrderIds().size();
        result.setTotalCount(total);
        result.setSuccessCount(0);
        result.setFailureCount(0);
        result.setSkippedCount(total);
        result.setAllSuccess(false);
        result.setBatchNumber(key);
        result.setProcessingTime(0L);
        idempotentService.save(key, result, 3600);
        return result;
    }

    /**
     * 转换OrderInfo实体为AdminOrderDTO
     */
    private AdminOrderDTO convertToDTO(OrderInfo orderInfo) {
        AdminOrderDTO dto = new AdminOrderDTO();
        BeanUtils.copyProperties(orderInfo, dto);

        // 设置买家和卖家信息
        dto.setBuyerId(orderInfo.getUserId());

        // 清关实名信息（管理端列表/详情展示）
        boolean identityRequired = Integer.valueOf(1).equals(orderInfo.getIdentityRequired());
        dto.setIdentityRequired(identityRequired);
        if (identityRequired) {
            dto.setBuyerRealName(orderInfo.getBuyerRealName());
            if (orderIdentityCryptoService != null && orderInfo.getBuyerIdCardCiphertext() != null) {
                try {
                    String idCard = orderIdentityCryptoService.decrypt(orderInfo.getBuyerIdCardCiphertext());
                    dto.setBuyerIdCardMasked(maskIdCard(idCard));
                } catch (Exception e) {
                    log.warn("解密订单实名身份证失败 orderNo={}", orderInfo.getOrderNo());
                    dto.setBuyerIdCardMasked("");
                }
            }
        }

        // 查询买家昵称
        if (orderInfo.getUserId() != null) {
            User buyer = userService.getById(orderInfo.getUserId());
            if (buyer != null) {
                dto.setBuyerNickname(buyer.getNickname());
            }
        }

        // 查询卖家昵称
        if (orderInfo.getSellerId() != null) {
            User seller = userService.getById(orderInfo.getSellerId());
            if (seller != null) {
                dto.setSellerNickname(seller.getNickname());
            }
        }

        // 订单状态文本
        switch (orderInfo.getOrderStatus()) {
            case 0:
                dto.setOrderStatusText("待付款");
                break;
            case 1:
                dto.setOrderStatusText("待发货");
                break;
            case 2:
                dto.setOrderStatusText("待收货");
                break;
            case 3:
                dto.setOrderStatusText("已完成");
                break;
            case 4:
                dto.setOrderStatusText("已取消");
                break;
            case 5:
                dto.setOrderStatusText("退款申请中");
                break;
            case 6:
                dto.setOrderStatusText("退款中");
                break;
            case 7:
                dto.setOrderStatusText("已退款");
                break;
            case 8:
                dto.setOrderStatusText("退货申请中");
                break;
            case 9:
                dto.setOrderStatusText("退货中");
                break;
            case 10:
                dto.setOrderStatusText("退货退款中");
                break;
            case 11:
                dto.setOrderStatusText("退货完成");
                break;
            default:
                dto.setOrderStatusText("未知");
                break;
        }
        
        // 支付状态文本
        if (orderInfo.getPayStatus() != null) {
            switch (orderInfo.getPayStatus()) {
                case 0:
                    dto.setPayStatusText("未支付");
                    break;
                case 1:
                    dto.setPayStatusText("已支付");
                    break;
                case 2:
                    dto.setPayStatusText("部分退款");
                    break;
                case 3:
                    dto.setPayStatusText("全额退款");
                    break;
                default:
                    dto.setPayStatusText("未知");
                    break;
            }
        }

        // 格式化时间
        if (orderInfo.getCreateTime() != null) {
            dto.setCreateTime(orderInfo.getCreateTime().format(FORMATTER));
        }
        if (orderInfo.getUpdateTime() != null) {
            dto.setUpdateTime(orderInfo.getUpdateTime().format(FORMATTER));
        }
        if (orderInfo.getPayTime() != null) {
            dto.setPayTime(orderInfo.getPayTime().format(FORMATTER));
        }
        if (orderInfo.getShipTime() != null) {
            dto.setShipTime(orderInfo.getShipTime().format(FORMATTER));
        }
        if (orderInfo.getReceiveTime() != null) {
            dto.setConfirmTime(orderInfo.getReceiveTime().format(FORMATTER));
        }
        if (orderInfo.getCancelTime() != null) {
            dto.setCancelTime(orderInfo.getCancelTime().format(FORMATTER));
        }
        
        // 字段名映射：trackingNo -> trackingNumber
        if (orderInfo.getTrackingNo() != null) {
            dto.setTrackingNumber(orderInfo.getTrackingNo());
        }
        
        // 复制其他字段
        dto.setReceiverInfo(orderInfo.getReceiverInfo());
        dto.setRemark(orderInfo.getRemark());
        dto.setLogisticsCompany(orderInfo.getLogisticsCompany());
        
        // 解析receiverInfo获取phone和address（如果存在）
        if (orderInfo.getReceiverInfo() != null && !orderInfo.getReceiverInfo().isEmpty()) {
            try {
                // 尝试解析JSON
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                @SuppressWarnings("unchecked")
                Map<String, Object> receiverMap = mapper.readValue(orderInfo.getReceiverInfo(), Map.class);
                
                // 提取电话
                if (receiverMap.containsKey("phone")) {
                    dto.setPhone(String.valueOf(receiverMap.get("phone")));
                } else if (receiverMap.containsKey("mobile")) {
                    dto.setPhone(String.valueOf(receiverMap.get("mobile")));
                }
                
                // 拼接地址
                StringBuilder addressBuilder = new StringBuilder();
                if (receiverMap.containsKey("province")) {
                    addressBuilder.append(receiverMap.get("province"));
                }
                if (receiverMap.containsKey("city")) {
                    addressBuilder.append(receiverMap.get("city"));
                }
                if (receiverMap.containsKey("district")) {
                    addressBuilder.append(receiverMap.get("district"));
                } else if (receiverMap.containsKey("area")) {
                    addressBuilder.append(receiverMap.get("area"));
                }
                if (receiverMap.containsKey("detail")) {
                    addressBuilder.append(receiverMap.get("detail"));
                } else if (receiverMap.containsKey("detailAddress")) {
                    addressBuilder.append(receiverMap.get("detailAddress"));
                }
                
                if (addressBuilder.length() > 0) {
                    dto.setAddress(addressBuilder.toString());
                }
            } catch (Exception e) {
                log.warn("解析收货人信息失败: orderId={}, receiverInfo={}", orderInfo.getId(), orderInfo.getReceiverInfo(), e);
            }
        }

        return dto;
    }

    private String maskIdCard(String idCard) {
        if (idCard == null || idCard.trim().isEmpty()) {
            return "";
        }
        String s = idCard.trim();
        if (s.length() <= 8) {
            return "********";
        }
        return s.substring(0, 6) + "********" + s.substring(s.length() - 4);
    }
}