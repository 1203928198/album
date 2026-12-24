package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.ht.util.MoneyUtils;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 钱包账户实体类
 * 金额以分为单位存储，避免浮点数精度问题
 */
@Data
@TableName("wallet_account")
public class WalletAccount {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 账户类型：1-自营账户，2-佣金账户
     */
    private Integer accountType;
    
    /**
     * 账户余额（分）
     */
    private Long balanceCent;
    
    /**
     * 待结算金额（分）
     */
    private Long pendingAmountCent;
    
    /**
     * 冻结金额（分）
     */
    private Long frozenAmountCent;
    
    /**
     * 累计收入（分）
     */
    private Long totalIncomeCent;
    
    /**
     * 累计提现（分）
     */
    private Long totalWithdrawCent;
    
    /**
     * 状态：1-正常，0-冻结
     */
    private Integer status;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    
    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
    
    // ================== 便利方法 ==================
    
    /**
     * 获取账户余额（元）
     */
    public BigDecimal getBalanceYuan() {
        return balanceCent != null ? MoneyUtils.centToYuan(balanceCent) : BigDecimal.ZERO;
    }

    /**
     * 获取账户余额（元）- 别名方法，为兼容旧代码
     */
    public BigDecimal getBalance() {
        return getBalanceYuan();
    }

    /**
     * 设置账户余额（元）
     */
    public void setBalanceYuan(BigDecimal balanceYuan) {
        this.balanceCent = MoneyUtils.yuanToCent(balanceYuan);
    }

    /**
     * 获取待结算金额（元）
     */
    public BigDecimal getPendingAmountYuan() {
        return pendingAmountCent != null ? MoneyUtils.centToYuan(pendingAmountCent) : BigDecimal.ZERO;
    }

    /**
     * 获取待结算金额（元）- 别名方法，为兼容旧代码
     */
    public BigDecimal getPendingAmount() {
        return getPendingAmountYuan();
    }
    
    /**
     * 设置待结算金额（元）
     */
    public void setPendingAmountYuan(BigDecimal pendingAmountYuan) {
        this.pendingAmountCent = MoneyUtils.yuanToCent(pendingAmountYuan);
    }
    
    /**
     * 获取冻结金额（元）
     */
    public BigDecimal getFrozenAmountYuan() {
        return frozenAmountCent != null ? MoneyUtils.centToYuan(frozenAmountCent) : BigDecimal.ZERO;
    }

    /**
     * 获取冻结金额（元）- 别名方法，为兼容旧代码
     */
    public BigDecimal getFrozenAmount() {
        return getFrozenAmountYuan();
    }
    
    /**
     * 设置冻结金额（元）
     */
    public void setFrozenAmountYuan(BigDecimal frozenAmountYuan) {
        this.frozenAmountCent = MoneyUtils.yuanToCent(frozenAmountYuan);
    }
    
    /**
     * 获取累计收入（元）
     */
    public BigDecimal getTotalIncomeYuan() {
        return totalIncomeCent != null ? MoneyUtils.centToYuan(totalIncomeCent) : BigDecimal.ZERO;
    }
    
    /**
     * 设置累计收入（元）
     */
    public void setTotalIncomeYuan(BigDecimal totalIncomeYuan) {
        this.totalIncomeCent = MoneyUtils.yuanToCent(totalIncomeYuan);
    }
    
    /**
     * 获取累计提现（元）
     */
    public BigDecimal getTotalWithdrawYuan() {
        return totalWithdrawCent != null ? MoneyUtils.centToYuan(totalWithdrawCent) : BigDecimal.ZERO;
    }
    
    /**
     * 设置累计提现（元）
     */
    public void setTotalWithdrawYuan(BigDecimal totalWithdrawYuan) {
        this.totalWithdrawCent = MoneyUtils.yuanToCent(totalWithdrawYuan);
    }
}
