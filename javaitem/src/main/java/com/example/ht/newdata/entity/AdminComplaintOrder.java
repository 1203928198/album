package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 电商平台投诉订单表
 */
@Data
@TableName("admin_complaint_order")
public class AdminComplaintOrder implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 原订单号（关联交易系统订单） */
    @TableField("order_no")
    private String orderNo;

    /** 用户名称 */
    @TableField("user_name")
    private String userName;

    /** 商家名称 */
    @TableField("merchant_name")
    private String merchantName;

    /** 商品名称 */
    @TableField("product_name")
    private String productName;

    /** 订单金额（单位：元） */
    @TableField("order_amount")
    private BigDecimal orderAmount;

    /** 投诉类型（如：质量问题、虚假宣传等） */
    @TableField("complaint_type")
    private String complaintType;

    /** 投诉详细内容 */
    @TableField("complaint_content")
    private String complaintContent;

    /** 协商倒计时（单位：分钟，NULL表示无需协商） */
    @TableField("negotiation_countdown")
    private Integer negotiationCountdown;

    /** 投诉订单号（唯一标识投诉单） */
    @TableField("complaint_order_no")
    private String complaintOrderNo;

    /** 支付方式（如：微信支付、支付宝等） */
    @TableField("payment_method")
    private String paymentMethod;

    /** 商品信息JSON（存储规格、属性等详细信息） */
    @TableField("product_info_json")
    private String productInfoJson;

    /** 处理状态 */
    @TableField("handle_status")
    private String handleStatus;

    /** 判决金额（单位：元，处理完成后填写） */
    @TableField("judgment_amount")
    private BigDecimal judgmentAmount;

    /** 判决理由（处理完成后填写） */
    @TableField("judgment_reason")
    private String judgmentReason;

    /** 平台通知内容（如：已通知双方处理结果） */
    @TableField("platform_notice")
    private String platformNotice;

    /** 订单状态（投诉后订单的状态变化） */
    @TableField("order_status")
    private String orderStatus;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}