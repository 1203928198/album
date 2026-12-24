package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.*;
import com.example.ht.entity.RefundOrder;

import java.util.List;

/**
 * 管理后台退款服务接口
 *
 * @author system
 * @date 2026-02-09
 */
public interface AdminRefundService {

    /**
     * 分页查询退款列表
     *
     * @param queryDTO 查询条件
     * @return 分页结果
     */
    PageResult<RefundOrderDTO> getRefundList(RefundQueryDTO queryDTO);

    /**
     * 获取退款详情
     *
     * @param refundNo 退款单号
     * @return 退款详情
     */
    RefundOrderDTO getRefundDetail(String refundNo);

    /**
     * 审核退款申请
     *
     * @param auditDTO 审核参数
     * @return 是否成功
     */
    boolean auditRefund(RefundAuditDTO auditDTO);

    /**
     * 强制执行退款（管理员强制退款）
     *
     * @param executeDTO 执行参数
     * @return 是否成功
     */
    boolean executeRefund(RefundExecuteDTO executeDTO);

    /**
     * 批量执行退款
     *
     * @param refundNos 退款单号列表
     * @param operatorId 操作人ID
     * @return 成功数量
     */
    int batchExecuteRefund(List<String> refundNos, Long operatorId);

    /**
     * 获取退款统计数据
     *
     * @return 统计数据
     */
    RefundStatisticsDTO getRefundStatistics();

    /**
     * 根据退款单号获取退款单
     *
     * @param refundNo 退款单号
     * @return 退款单
     */
    RefundOrder getByRefundNo(String refundNo);
}
