package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端-代理商赠送/划转卡密记录 VO（agent_card_transfer 表）
 *
 * @author BlackJack
 * @date 2026-10-23
 */
@Data
public class AgentCardTransferVO {

    private Long id;

    /** 关联订单号 */
    private String orderNo;

    /** 代理商用户ID */
    private Long agentUserId;

    /** 接收方用户ID */
    private Long targetUserId;

    /** 接收方昵称 */
    private String targetUserNickname;

    /** 接收方手机号 */
    private String targetUserPhone;

    /** 卡密类型：1-会员卡密 2-代理商卡密 */
    private Integer cardType;

    /** 关联套餐ID */
    private Long packageId;

    /** 套餐名称 */
    private String packageName;

    /** 支付方式 */
    private Integer paymentMethod;

    /** 支付金额（0/NULL=赠送） */
    private BigDecimal paymentAmount;

    /** 状态 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
