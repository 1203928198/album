package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 银行卡实体类
 */
@Data
@TableName("user_bank_card")
public class BankCard {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 银行名称
     */
    private String bankName;
    
    /**
     * 银行卡号
     */
    private String cardNumber;
    
    /**
     * 持卡人姓名
     */
    private String cardHolder;
    
    /**
     * 持卡人身份证号
     */
    @TableField(exist = false)
    private String idCardNumber;
    
    /**
     * 银行预留手机号
     */
    @TableField(exist = false)
    private String phoneNumber;
    
    /**
     * 是否为默认卡：1-默认，0-非默认
     */
    private Integer isDefault;
    
    /**
     * 状态：1-正常，0-冻结
     */
    private Integer status;

    /**
     * 汇付银行卡token
     */
    private String tokenNo;

    /**
     * 汇付商户号
     */
    private String huifuId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    
    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
