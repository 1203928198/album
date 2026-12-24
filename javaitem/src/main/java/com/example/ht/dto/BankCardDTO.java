package com.example.ht.dto;

import lombok.Data;

/**
 * 银行卡列表展示DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class BankCardDTO {

    /**
     * 银行卡ID
     */
    private Long id;

    /**
     * 银行名称
     */
    private String bankName;

    /**
     * 银行卡号（脱敏）
     */
    private String cardNumberMasked;

    /**
     * 持卡人姓名（脱敏）
     */
    private String holderNameMasked;

    /**
     * 是否为默认卡
     */
    private Boolean isDefault;

    /**
     * 状态
     */
    private Integer status;

    /**
     * 状态文本
     */
    private String statusText;

    /**
     * 绑定时间
     */
    private String createTime;

    /**
     * 是否可以删除
     */
    private Boolean canDelete;

    /**
     * 银行卡类型（储蓄卡/信用卡）
     */
    private String cardType;

    /**
     * 银行图标URL
     */
    private String bankIcon;
}