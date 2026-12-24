package com.example.ht.dto;

import lombok.Data;

/**
 * 交易记录查询DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class TransactionRecordQueryDTO {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 账户类型：1-自营账户，2-佣金账户
     */
    private Integer accountType;

    /**
     * 交易类型：1-收入，2-支出，3-冻结，4-解冻
     */
    private Integer transactionType;

    /**
     * 业务类型：1-商品销售，2-佣金收入，3-充值，4-提现，5-退款，6-其他，7-余额支付，8-分佣，9-渠道手续费展示
     */
    private Integer businessType;

    /**
     * 业务类型数组（支持多选）
     */
    private Integer[] businessTypes;

    /**
     * 交易状态：0-失败，1-成功，2-处理中
     */
    private Integer status;

    /**
     * 交易金额范围类型：1-小额(<100)，2-中额(100-1000)，3-大额(>1000)
     */
    private Integer amountRangeType;

    /**
     * 开始时间
     */
    private String startTime;

    /**
     * 结束时间
     */
    private String endTime;

    /**
     * 关键词搜索（订单号、描述）
     */
    private String keyword;

    /**
     * 最小金额
     */
    private String minAmount;

    /**
     * 最大金额
     */
    private String maxAmount;

    /**
     * 页码
     */
    private Integer page = 1;

    /**
     * 每页大小
     */
    private Integer size = 20;

    /**
     * 排序字段
     */
    private String sortField = "create_time";

    /**
     * 排序方向：asc, desc
     */
    private String sortDirection = "desc";
}
