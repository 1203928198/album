package com.example.ht.statement.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 自营每日对账单实体（表 daily_statement）
 *
 * <p>按 (user_id, account_type, stat_date) 唯一：每个自营账户每天一条记录。
 * 生成方式见 {@code com.example.ht.statement.task.DailyStatementTask}（定时）
 * 与 {@code com.example.ht.statement.service.DailyStatementService#generateForDate}（手工/重算）。
 *
 * <p>金额单位统一为"元"，与 order_info / refund_order / commission_record / transaction_record.amount 一致；
 * 钱包快照字段由 wallet_account 的"分"字段除以 100 换算而来。
 *
 * @author ht
 * @since 2026-09-11
 */
@Data
@TableName("daily_statement")
public class DailyStatement implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 对账日期（自然日）
     */
    @TableField("stat_date")
    private LocalDate statDate;

    /**
     * 自营账户所属用户ID
     */
    private Long userId;

    /**
     * 账户类型：1-自营账户
     */
    private Integer accountType;

    /**
     * 当日成交额（元）
     */
    private BigDecimal orderAmount;

    /**
     * 当日成交订单数
     */
    private Integer orderCount;

    /**
     * 当日订单退款金额（元）
     */
    private BigDecimal refundAmount;

    /**
     * 当日拿货价成本（元）
     */
    private BigDecimal costAmount;

    /**
     * 当日利润（元）= 商品成交额 - 拿货价成本
     */
    private BigDecimal profitAmount;

    /**
     * 当日充值（元）
     */
    private BigDecimal rechargeAmount;

    /**
     * 当日提现（元）
     */
    private BigDecimal withdrawAmount;

    /**
     * 当日佣金入账（元）
     */
    private BigDecimal commissionAmount;

    /**
     * 当日资金加（元）
     */
    private BigDecimal fundInAmount;

    /**
     * 当日资金减（元）
     */
    private BigDecimal fundOutAmount;

    /**
     * 当日资金加减（元）= 资金加 - 资金减
     */
    private BigDecimal fundAdjustAmount;

    /**
     * 生成时点钱包待结算快照（元）
     */
    private BigDecimal pendingSettlementAmount;

    /**
     * 生成时点"已结算待打款"快照（元）= 余额 + 提现中冻结
     */
    private BigDecimal settledAmount;

    /**
     * 结算状态：0-待结算 1-已结算
     */
    private Integer settlementStatus;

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
