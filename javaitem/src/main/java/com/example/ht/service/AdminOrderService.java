package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.*;

import java.util.Map;

/**
 * 管理后台订单管理Service接口
 *
 * @author ht
 * @since 2024-01-01
 */
public interface AdminOrderService {

    PageResult<AdminOrderDTO> getOrderList(AdminOrderQueryDTO queryDTO);

    AdminOrderDTO getOrderDetail(Long orderId);

    AdminOrderDTO getOrderDetailByNo(String orderNo);

    boolean forceCancelOrder(Long orderId, String reason);

    boolean forceCompleteOrder(Long orderId, String reason);

    Map<String, Object> getOrderStatistics();

    Map<String, Object> getOrderStatusStatistics();

    Map<String, Object> getOrderTrend(int days);

    // 批量操作（占位最小实现）
    BatchOperationResultDTO batchShipOrders(BatchOrderOperationDTO operationDTO);
    BatchOperationResultDTO batchCancelOrders(BatchOrderOperationDTO operationDTO);
    BatchOperationResultDTO batchCompleteOrders(BatchOrderOperationDTO operationDTO);
    BatchOperationResultDTO batchRefundOrders(BatchOrderOperationDTO operationDTO);
    BatchOperationResultDTO batchUpdateOrderStatus(BatchOrderOperationDTO operationDTO);
    BatchOperationResultDTO getBatchOperationResult(String idempotentKey);
}