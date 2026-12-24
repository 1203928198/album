package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 返佣记录DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class CommissionRecordDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 记录ID
     */
    private Long id;

    /**
     * 记录流水号
     */
    private String recordNo;

    /**
     * 推荐人ID
     */
    private Long referrerId;

    /**
     * 推荐人昵称
     */
    private String referrerName;

    /**
     * 购买用户ID
     */
    private Long userId;

    /**
     * 购买用户昵称
     */
    private String userName;

    /**
     * 购买用户头像
     */
    private String userAvatar;

    /**
     * 返佣类型：1=会员返佣，2=交易手续费返佣
     */
    private Integer commissionType;

    /**
     * 返佣类型文本
     */
    private String commissionTypeText;

    /**
     * 来源订单号
     */
    private String sourceOrderNo;

    /**
     * 套餐ID
     */
    private Long packageId;

    /**
     * 套餐名称
     */
    private String packageName;

    /**
     * 订单金额
     */
    private BigDecimal orderAmount;

    /**
     * 返佣比例（百分比）
     */
    private BigDecimal commissionRate;

    /**
     * 返佣金额
     */
    private BigDecimal commissionAmount;

    /**
     * 结算状态：0=待结算，1=已结算，2=已取消
     */
    private Integer settlementStatus;

    /**
     * 结算状态文本
     */
    private String settlementStatusText;

    /**
     * 结算时间
     */
    private LocalDateTime settlementTime;

    /**
     * 取消原因
     */
    private String cancelReason;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
