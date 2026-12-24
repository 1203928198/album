package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 充值记录实体类
 */
@Data
@TableName("recharge_record")
public class RechargeRecord {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 充值单号
     */
    private String rechargeNo;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 充值金额
     */
    private BigDecimal amount;
    
    /**
     * 支付方式：1-微信支付，2-支付宝，3-银行卡
     */
    private Integer payMethod;
    
    /**
     * 第三方支付单号
     */
    private String thirdPartyOrderNo;
    
    /**
     * 充值状态：1-待支付，2-支付中，3-支付成功，4-支付失败，5-已取消
     */
    private Integer status;
    
    /**
     * 支付时间
     */
    private LocalDateTime payTime;
    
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
}
