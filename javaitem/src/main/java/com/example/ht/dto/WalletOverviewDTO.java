package com.example.ht.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 钱包概览数据传输对象
 */
@Data
public class WalletOverviewDTO {
    
    /**
     * 自营账户余额
     */
    private BigDecimal selfBalance;
    
    /**
     * 自营账户待结算金额
     */
    private BigDecimal selfPending;

    /**
     * 冻结金额
     */
    private BigDecimal frozenAmount;
    
    /**
     * 佣金账户余额
     */
    private BigDecimal commissionBalance;
    
    /**
     * 佣金账户待结算金额
     */
    private BigDecimal pendingCommission;
    
    /**
     * 默认银行卡信息
     */
    private String defaultBankCard;
    
    /**
     * 最近交易记录
     */
    private List<TransactionRecordDTO> recentRecords;
    
    /**
     * 数据加载时间
     */
    private String loadTime;
}
