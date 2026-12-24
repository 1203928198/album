package com.example.ht.membership.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 提现记录VO
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class WithdrawalRecordVO {

    /**
     * 提现记录ID
     */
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
     * 用户名
     */
    private String username;

    /**
     * 用户昵称
     */
    private String nickname;

    /**
     * 用户头像
     */
    private String avatar;

    /**
     * 账户类型：1-自营账户，2-佣金账户
     */
    private Integer accountType;

    /**
     * 账户类型名称
     */
    private String accountTypeName;

    /**
     * 提现类型：1-银行卡，2-微信
     */
    private Integer withdrawType;

    /**
     * 提现类型名称
     */
    private String withdrawTypeName;

    /**
     * 提现金额（元）
     */
    private BigDecimal amount;

    /**
     * 手续费（元）
     */
    private BigDecimal fee;

    /**
     * 实际到账金额（元）
     */
    private BigDecimal actualAmount;

    /**
     * 银行卡ID
     */
    private Long bankCardId;

    /**
     * 银行名称
     */
    private String bankName;

    /**
     * 银行卡号（脱敏）
     */
    private String bankCardNo;

    /**
     * 持卡人姓名
     */
    private String holderName;

    /**
     * 提现状态：1-申请中，2-审核通过，3-审核拒绝，4-打款中，5-已完成，6-已取消
     */
    private Integer status;

    /**
     * 状态名称
     */
    private String statusName;

    /**
     * 审核人ID
     */
    private Long auditorId;

    /**
     * 审核人名称
     */
    private String auditorName;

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
     * 第三方订单号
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

    /**
     * 获取账户类型名称
     */
    public String getAccountTypeName() {
        if (accountType == null) return "未知";
        switch (accountType) {
            case 1: return "自营收入";
            case 2: return "佣金收入";
            default: return "未知";
        }
    }

    /**
     * 获取提现类型名称
     */
    public String getWithdrawTypeName() {
        if (withdrawType == null) return "未知";
        switch (withdrawType) {
            case 1: return "银行卡";
            case 2: return "微信";
            default: return "未知";
        }
    }

    /**
     * 获取状态名称
     */
    public String getStatusName() {
        if (status == null) return "未知";
        switch (status) {
            case 1: return "申请中";
            case 2: return "审核通过";
            case 3: return "审核拒绝";
            case 4: return "打款中";
            case 5: return "已完成";
            case 6: return "已取消";
            default: return "未知";
        }
    }
}
