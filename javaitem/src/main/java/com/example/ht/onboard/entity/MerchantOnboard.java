package com.example.ht.onboard.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

@Data
@TableName("merchant_onboard")
public class MerchantOnboard {
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 申请单号
     */
    private String applyNo;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 商家类型：ENTERPRISE-企业，INDIVIDUAL-个体工商户 个人-PERSONAL
     */
    private String merchantType;
    
    /**
     * 商家名称
     */
    private String merchantName;
    
    /**
     * 商家简称
     */
    private String shortName;
    
    /**
     * 行业类别码（MCC）
     */
    private String mcc;
    
    /**
     * 省份
     */
    private String province;
    
    /**
     * 城市
     */
    private String city;
    
    /**
     * 区县
     */
    private String district;
    
    /**
     * 详细地址
     */
    private String address;
    
    /**
     * 进件状态：SUBMITTED/PENDING/APPROVED/REJECTED/SUPPLEMENTING/FROZEN
     */
    private String status;
    
    /**
     * 支付渠道掩码
     */
    private Integer channelMask;
    
    /**
     * 拒绝原因
     */
    private String rejectReason;
    
    /**
     * 拒绝原因代码
     */
    private String rejectReasonCode;
    
    /**
     * 商户号（审核通过后分配）
     */
    private String merchantNo;

    /**
     * 商户号（斗拱）
     */
    private String huifuId;

    /**
     * 汇付进件申请单号（进件返回）
     */
    private String huifuApplyNo;

    /**
     * 汇付业务申请单号（业务开通返回）
     */
    private String busiApplyNo;

    /**
     * 业务开通整体状态：PENDING-待开通，PROCESSING-处理中，SUCCESS-成功，FAILED-失败
     */
    private String busiOpenStatus;

    /**
     * 业务开通失败原因
     */
    private String busiOpenError;

    /**
     * 微信开通状态：Y-完全开通，R-渠道通过待实名认证，N-失败，P-处理中
     */
    private String wxStatus;

    /**
     * 支付宝开通状态：Y-完全开通，R-渠道通过待实名认证，N-失败，P-处理中
     */
    private String aliStatus;

    /**
     * 银联二维码开通状态：Y-成功，N-失败，P-处理中
     */
    private String unionStatus;

    /**
     * 银行卡开通状态：Y-成功，N-失败，P-处理中
     */
    private String bankStatus;

    /**
     * 协议签署状态：Y-已签署，N-未签署，P-待签署
     */
    private String agreementStatus;

    /**
     * 汇付商户状态：NORMAL-正常,FREEZEWITHDRAWAL-冻结出金,CANCEL-注销,FREEZEDEPOSIT-冻结入金
     */
    private String merStat;

    /**
     * 微信子商户号
     */
    private String wxSubMerId;

    /**
     * 支付宝子商户号
     */
    private String aliSubMerId;

    /**
     * 银联商户号
     */
    private String unionBankMerCode;

    /**
     * 银行卡商户号
     */
    private String bankCardMerCode;

    /**
     * 最后查询汇付API时间
     */
    private Date lastQueryTime;

    /**
     * 直属渠道号（非数据库字段）
     */
    @TableField(exist = false)
    private String upperHuifuId;

    /**
     * 审核人ID
     */
    @TableField(exist = false)
    private Long reviewerId;
    
    /**
     * 审核人姓名
     */
    @TableField(exist = false)
    private String reviewerName;
    
    /**
     * 审核时间
     */
    @TableField(exist = false)
    private Date reviewTime;
    
    /**
     * 审核备注
     */
    private String reviewComment;
    
    /**
     * 上次状态变更时间
     */
    private Date statusChangeTime;
    
    /**
     * 审核优先级：1-高，2-中，3-低
     */
//    private Integer reviewPriority;
    
    /**
     * 是否为风险用户：1-是，0-否
     */
//    private Integer riskFlag;
    
    /**
     * 补件次数
     */
    private Integer supplementCount;

    @TableField(exist = false)
    private MerchantOnboardDetail detail;
    
    /**
     * 创建时间
     */
    private Date createTime;
    
    /**
     * 更新时间
     */
    private Date updateTime;

    private String tokenNo;

    /**
     * 微信支付宝MCC
     */
    private String wxAipayMcc;

    /**
     * 银联银行卡MCC
     */
    private String ylMcc;

    /**
     * 微信实名认证状态码（如 APPLYMENT_STATE_PASSED、APPLYMENT_STATE_WAITTING_FOR_CONFIRM_LEGALPERSON 等）
     */
    private String wxApplymentStat;

    /**
     * 微信实名认证二维码URL
     */
    private String wxRealnameQrcodeUrl;

    /**
     * 微信实名认证二维码内容摘要
     */
    private String wxRealnameQrcodeHash;

    /**
     * 微信实名认证状态（0-未成功，1-成功）
     */
    private String wxAuthorizeStat;

    /**
     * 微信实名认证最近同步时间
     */
    private Date wxRealnameLastSyncTime;

    /**
     * 微信实名认证拒绝/冻结原因
     */
    private String wxRejectReason;

    /**
     * 微信商户配置状态
     */
    private String wxConfigStatus;

    /**
     * 微信商户配置请求流水
     */
    private String wxConfigReqSeqId;

    /**
     * 微信商户配置触发时间
     */
    private Date wxConfigTriggerTime;

    /**
     * 微信商户配置失败原因
     */
    private String wxConfigError;

    /**
     * 微信商户配置自动重试次数
     */
    private Integer wxConfigRetryCount;

    /**
     * 支付宝实名认证状态码（AUDITING/CONTACT_CONFIRM/LEGAL_CONFIRM/AUDIT_PASS/AUDIT_REJECT等）
     */
    private String aliApplymentStat;

    /**
     * 支付宝实名认证二维码URL
     */
    private String aliRealnameQrcodeUrl;

    /**
     * 支付宝经办人授权状态（AUTHORIZED/UNAUTHORIZED/CLOSED/SMID_NOT_EXIST）
     */
    private String aliAuthorizeStat;

    /**
     * 支付宝商户号(SMID)
     */
    private String aliSmid;

    /**
     * 支付宝实名认证拒绝原因
     */
    private String aliRejectReason;

    /**
     * 检查是否可以审核
     */
    public boolean canReview() {
        return "SUBMITTED".equals(status) || "PENDING".equals(status);
    }
    
    /**
     * 检查是否可以补件
     */
    public boolean canSupplement() {
        return "REJECTED".equals(status) || "SUPPLEMENTING".equals(status) || "SUBMITTED".equals(status);
    }
    
    /**
     * 检查是否已审核通过
     */
    public boolean isApproved() {
        return "APPROVED".equals(status);
    }
    
    /**
     * 检查是否已被拒绝
     */
    public boolean isRejected() {
        return "REJECTED".equals(status);
    }
    
    /**
     * 检查是否为终态
     */
    public boolean isFinalStatus() {
        return "APPROVED".equals(status) || "FROZEN".equals(status);
    }
}
