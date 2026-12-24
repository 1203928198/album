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
 * 提现记录实体类
 * 金额以分为单位存储，避免浮点数精度问题
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
@TableName("withdraw_record")
public class WithdrawRecord {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 提现单号
     */
    private String withdrawNo;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 账户类型：1-自营账户，2-佣金账户
     */
    private Integer accountType;

    /**
     * 提现类型：固定为微信提现
     * @deprecated 系统只支持微信提现，此字段不再使用
     * @update BlackJack 2026-01-12 标记为非数据库字段，系统只支持微信提现
     */
    @Deprecated
    @TableField(exist = false)
    private Integer withdrawType = 2; // 默认微信提现

    /**
     * 提现金额（元，用于兼容旧版本）
     * @deprecated 建议使用 amountCent
     */
    @Deprecated
    @TableField(exist = false)
    private BigDecimal amount;

    /**
     * 提现金额（分）
     */
    private Long amountCent;

    /**
     * 手续费（元，用于兼容旧版本）
     * @deprecated 建议使用 feeCent
     */
    @Deprecated
    @TableField(exist = false)
    private BigDecimal fee;

    /**
     * 手续费（分）
     */
    private Long feeCent;

    /**
     * 实际到账金额（元，用于兼容旧版本）
     * @deprecated 建议使用 actualAmountCent
     */
    @Deprecated
    @TableField(exist = false)
    private BigDecimal actualAmount;

    /**
     * 实际到账金额（分）
     */
    private Long actualAmountCent;

    /**
     * 银行卡ID
     */
    private Long bankCardId;

    /**
     * 提现状态：1-申请中，2-审核通过，3-审核拒绝，4-打款中，5-已完成，6-已取消
     */
    private Integer status;

    /**
     * 审核人ID
     */
    private Long auditorId;

    /**
     * 审核时间
     */
    private LocalDateTime auditTime;

    /**
     * 审核备注
     */
    private String auditRemark;

    /**
     * 打款时间
     */
    private LocalDateTime transferTime;

    /**
     * 打款备注
     */
    private String transferRemark;

    /**
     * 第三方订单号（微信/支付宝等）
     */
    private String thirdPartyOrderNo;

    /**
     * 完成时间
     */
    private LocalDateTime completeTime;

    /**
     * 失败原因
     */
    private String failReason;

    /**
     * 备注
     */
    private String remark;

    /**
     * 申请时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    // 状态常量
    public static final int STATUS_PENDING = 1;      // 申请中
    public static final int STATUS_APPROVED = 2;     // 审核通过
    public static final int STATUS_REJECTED = 3;     // 审核拒绝
    public static final int STATUS_TRANSFERRING = 4; // 打款中
    public static final int STATUS_COMPLETED = 5;    // 已完成
    public static final int STATUS_CANCELLED = 6;    // 已取消

    // ================== 便利方法 ==================
    
    /**
     * 获取提现金额（元）
     */

    public BigDecimal getAmountYuan() {
        if (amountCent != null) {
            return MoneyUtils.centToYuan(amountCent);
        }
        return amount != null ? amount : BigDecimal.ZERO;
    }
    
    /**
     * 设置提现金额（元）
     */
    public void setAmountYuan(BigDecimal amountYuan) {
        this.amountCent = MoneyUtils.yuanToCent(amountYuan);
        // 保持向后兼容
        this.amount = amountYuan;
    }
    
    /**
     * 获取手续费（元）
     */

    public BigDecimal getFeeYuan() {
        if (feeCent != null) {
            return MoneyUtils.centToYuan(feeCent);
        }
        return fee != null ? fee : BigDecimal.ZERO;
    }
    
    /**
     * 设置手续费（元）
     */
    public void setFeeYuan(BigDecimal feeYuan) {
        this.feeCent = MoneyUtils.yuanToCent(feeYuan);
        // 保持向后兼容
        this.fee = feeYuan;
    }
    
    /**
     * 获取实际到账金额（元）
     */

    public BigDecimal getActualAmountYuan() {
        if (actualAmountCent != null) {
            return MoneyUtils.centToYuan(actualAmountCent);
        }
        return actualAmount != null ? actualAmount : BigDecimal.ZERO;
    }
    
    /**
     * 设置实际到账金额（元）
     */
    public void setActualAmountYuan(BigDecimal actualAmountYuan) {
        this.actualAmountCent = MoneyUtils.yuanToCent(actualAmountYuan);
        // 保持向后兼容
        this.actualAmount = actualAmountYuan;
    }

    /**
     * 获取状态描述
     */

    public String getStatusText() {
        switch (this.status) {
            case STATUS_PENDING: return "申请中";
            case STATUS_APPROVED: return "审核通过";
            case STATUS_REJECTED: return "审核拒绝";
            case STATUS_TRANSFERRING: return "打款中";
            case STATUS_COMPLETED: return "已完成";
            case STATUS_CANCELLED: return "已取消";
            default: return "未知状态";
        }
    }

    /**
     * 检查是否可以取消
     */

    public boolean canCancel() {
        return this.status == STATUS_PENDING;
    }

    /**
     * 检查是否可以审核
     */

    public boolean canAudit() {
        return this.status == STATUS_PENDING;
    }

    /**
     * 检查是否可以打款
     */

    public boolean canTransfer() {
        return this.status == STATUS_APPROVED;
    }
    
    /**
     * 获取格式化的提现金额显示
     */

    public String getFormattedAmount() {
        return MoneyUtils.formatAmountWithUnit(amountCent, "元");
    }
    
    /**
     * 获取格式化的手续费显示
     */

    public String getFormattedFee() {
        return MoneyUtils.formatAmountWithUnit(feeCent, "元");
    }
}