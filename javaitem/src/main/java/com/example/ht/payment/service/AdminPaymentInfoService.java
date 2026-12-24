package com.example.ht.payment.service;

import com.example.ht.common.PageResult;
import com.example.ht.payment.dto.AdminPaymentInfoDetailDTO;
import com.example.ht.payment.dto.AdminPaymentInfoQueryDTO;
import com.example.ht.payment.dto.AdminPaymentInfoRowDTO;
import com.example.ht.payment.dto.AdminPaymentInfoStatsDTO;

/**
 * 管理端支付信息查询服务（需求6：支付信息查看-只读）
 *
 * <p>本服务仅做只读查询，不落库、不触发任何写操作。
 * 金额单位统一为“元”：payment_order / refund_order 金额列为 decimal(15,2) 存元，直接展示与求和，
 * 不存在 amount_cent 分字段，无需 /100.0 换算（依据 doc/sql/ht_db.sql 表结构及 PayServiceImpl 写入路径）。
 */
public interface AdminPaymentInfoService {

    /**
     * 分页查询支付信息列表（含用户昵称、最新退款状态）
     */
    PageResult<AdminPaymentInfoRowDTO> page(AdminPaymentInfoQueryDTO query);

    /**
     * 同筛选条件的汇总（页头卡：总数/成功金额/失败数/退款金额）
     */
    AdminPaymentInfoStatsDTO stats(AdminPaymentInfoQueryDTO query);

    /**
     * 按支付单ID查询详情：payment_order 全字段 + order_info 摘要 + 关联退款记录
     *
     * @param paymentId payment_order.id
     * @throws com.example.ht.exception.BusinessException 不存在时 404
     */
    AdminPaymentInfoDetailDTO detail(Long paymentId);
}
