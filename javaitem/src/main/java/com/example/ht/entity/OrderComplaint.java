package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 售后投诉实体
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
@TableName("order_complaint")
public class OrderComplaint implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 投诉单号
     */
    @TableField("complaint_no")
    private String complaintNo;

    /**
     * 订单ID
     */
    @TableField("order_id")
    private Long orderId;

    /**
     * 订单号
     */
    @TableField("order_no")
    private String orderNo;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 店铺ID
     */
    @TableField("shop_id")
    private Long shopId;

    /**
     * 投诉类型：1=商品质量，2=物流问题，3=服务态度，4=虚假宣传，5=其他
     */
    @TableField("complaint_type")
    private Integer complaintType;

    /**
     * 投诉原因
     */
    @TableField("complaint_reason")
    private String complaintReason;

    /**
     * 投诉图片（JSON数组）
     */
    @TableField("complaint_images")
    private String complaintImages;

    /**
     * 申请退款金额
     */
    @TableField("refund_amount")
    private BigDecimal refundAmount;

    /**
     * 状态：1=待处理，2=处理中，3=已判决，4=已关闭
     */
    @TableField("status")
    private Integer status;

    /**
     * 判决结果：1=买家胜诉，2=卖家胜诉，3=部分退款
     */
    @TableField("judge_result")
    private Integer judgeResult;

    /**
     * 判决理由
     */
    @TableField("judge_reason")
    private String judgeReason;

    /**
     * 判决人ID
     */
    @TableField("judge_user_id")
    private Long judgeUserId;

    /**
     * 判决时间
     */
    @TableField("judge_time")
    private LocalDateTime judgeTime;

    /**
     * 联系电话
     */
    @TableField("contact_phone")
    private String contactPhone;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
