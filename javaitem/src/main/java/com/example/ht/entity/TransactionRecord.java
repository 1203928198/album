package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.ht.util.MoneyUtils;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 交易记录实体类
 * 金额以分为单位存储，避免浮点数精度问题
 */
@Data
@TableName("transaction_record")
public class TransactionRecord {
    
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 交易流水号
     */
    private String transactionNo;

    /** 明细查询来源：transaction 或 fee；不写入交易流水表。 */
    @TableField(exist = false)
    private String recordType;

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
     * 业务类型：1-商品销售，2-佣金收入，3-充值，4-提现，5-退款，6-其他
     */
    private Integer businessType;
    
    /**
     * 交易金额（元，用于兼容旧版本）
     * @deprecated 建议使用 amountCent
     */
    @Deprecated
    private BigDecimal amount;
    
    /**
     * 交易金额（分）
     */
    private Long amountCent;
    
    /**
     * 交易前余额（元，用于兼容旧版本）
     * @deprecated 建议使用 beforeBalanceCent
     */
    @Deprecated
    @TableField(exist = false)
    private BigDecimal beforeBalance;
    
    /**
     * 交易前余额（分）
     */
    private Long beforeBalanceCent;
    
    /**
     * 交易后余额（元，用于兼容旧版本）
     * @deprecated 建议使用 afterBalanceCent
     */
    @Deprecated
    @TableField(exist = false)
    private BigDecimal afterBalance;
    
    /**
     * 交易后余额（分）
     */
    private Long afterBalanceCent;

    /**
     * 余额（元，数据库必填字段）
     */
    private BigDecimal balance;

    /**
     * 关联订单号
     */
    @TableField(exist = false)
    private String orderNo;

    /** 已落库的销售收入关联订单号；其他流水的临时 orderNo 不写入此字段。 */
    @TableField("order_no")
    private String linkedOrderNo;

    /** 关联业务ID；提现支出流水关联 withdraw_record.id。 */
    @TableField("related_id")
    private Long relatedId;
    
    /**
     * 交易描述
     */
    @TableField(exist = false)
    private String description;
    
    /**
     * 状态：1-成功，0-失败，2-处理中
     */
    private Integer status;
    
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
    
    // ================== 便利方法 ==================
    
    /**
     * 获取交易金额（元）
     */

    public BigDecimal getAmountYuan() {
        if (amountCent != null) {
            return MoneyUtils.centToYuan(amountCent);
        }
        return amount != null ? amount : BigDecimal.ZERO;
    }
    
    /**
     * 设置交易金额（元）
     */
    public void setAmountYuan(BigDecimal amountYuan) {
        this.amountCent = MoneyUtils.yuanToCent(amountYuan);
        // 保持向后兼容
        this.amount = amountYuan;
    }
    
    /**
     * 获取交易前余额（元）
     */

    public BigDecimal getBeforeBalanceYuan() {
        if (beforeBalanceCent != null) {
            return MoneyUtils.centToYuan(beforeBalanceCent);
        }
        return beforeBalance != null ? beforeBalance : BigDecimal.ZERO;
    }
    
    /**
     * 设置交易前余额（元）
     */
    public void setBeforeBalanceYuan(BigDecimal beforeBalanceYuan) {
        this.beforeBalanceCent = MoneyUtils.yuanToCent(beforeBalanceYuan);
        // 保持向后兼容
        this.beforeBalance = beforeBalanceYuan;
    }
    
    /**
     * 获取交易后余额（元）
     */

    public BigDecimal getAfterBalanceYuan() {
        if (afterBalanceCent != null) {
            return MoneyUtils.centToYuan(afterBalanceCent);
        }
        return afterBalance != null ? afterBalance : BigDecimal.ZERO;
    }
    
    /**
     * 设置交易后余额（元）
     */
    public void setAfterBalanceYuan(BigDecimal afterBalanceYuan) {
        this.afterBalanceCent = MoneyUtils.yuanToCent(afterBalanceYuan);
        // 保持向后兼容
        this.afterBalance = afterBalanceYuan;
    }
    
    /**
     * 获取格式化的交易金额显示
     */

    public String getFormattedAmount() {
        return MoneyUtils.formatAmount(amountCent, true);
    }
}
