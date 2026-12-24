package com.example.ht.dto;

import lombok.Data;

/**
 * 交易记录数据传输对象
 */
@Data
public class TransactionRecordDTO {
    
    /**
     * 交易ID
     */
    private Long id;

    /** 记录详情来源：transaction、fee 或 withdraw。 */
    private String recordType;

    /** 自营展示头像：订单买家；非订单业务为账户本人。缺失时由前端显示默认头像。 */
    private String userAvatar;

    private String transactionNo;
    private Integer transactionType;
    private Integer businessType;
    private String remark;
    
    /**
     * 交易标题
     */
    private String title;
    
    /**
     * 交易时间（完成时间）
     */
    private String time;

    /**
     * 申请时间
     */
    private String createTime;
    
    /**
     * 交易金额（带符号）
     */
    private String amount;
    
    /**
     * 金额颜色
     */
    private String amountColor;
    
    /**
     * 交易类型图标
     */
    private String typeIcon;
    
    /**
     * 图标颜色
     */
    private String typeColor;
    
    /**
     * 交易描述
     */
    private String description;
    
    /**
     * 关联订单号
     */
    private String orderNo;
    
    /**
     * 交易状态
     */
    private Integer status;

    /**
     * 状态文本（与管理后台保持一致）
     */
    private String statusText;

    /**
     * 状态颜色
     */
    private String statusColor;
}
