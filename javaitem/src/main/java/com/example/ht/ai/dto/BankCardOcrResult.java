package com.example.ht.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 银行卡识别
 * @author Truman
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class BankCardOcrResult {

    /**
     * 银行卡号
     */
    private String bankCardNumber;

    /**
     * 银行名称
     */
    private String bankName;

    /**
     * 1-借记卡，2-信用卡等
     */
    private int bankCardType;

    /**
     * 有效日期
     */
    private String validDate;
}
