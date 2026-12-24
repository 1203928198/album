package com.example.ht.service;

import com.example.ht.dto.BankCardAddDTO;
import com.example.ht.dto.BankCardDTO;
import com.example.ht.entity.BankCard;

import java.util.List;

/**
 * 银行卡验证服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface BankCardValidationService {

    /**
     * 验证银行卡号是否有效
     * 
     * @param cardNumber 银行卡号
     * @return 是否有效
     */
    boolean validateCardNumber(String cardNumber);

    /**
     * 验证身份证号是否有效
     * 
     * @param idCardNumber 身份证号
     * @return 是否有效
     */
    boolean validateIdCardNumber(String idCardNumber);

    /**
     * 检查银行卡是否已存在
     * 
     * @param userId 用户ID
     * @param cardNumber 银行卡号
     * @return 是否已存在
     */
    boolean isCardExists(Long userId, String cardNumber);

    /**
     * 验证持卡人信息
     * 
     * @param cardNumber 银行卡号
     * @param holderName 持卡人姓名
     * @param idCardNumber 身份证号
     * @param phoneNumber 手机号
     * @return 验证结果
     */
    BankCardValidationResult validateCardHolderInfo(String cardNumber, String holderName, 
                                                   String idCardNumber, String phoneNumber);

    /**
     * 获取银行信息（根据卡号前缀）
     * 
     * @param cardNumber 银行卡号
     * @return 银行信息
     */
    BankInfo getBankInfo(String cardNumber);

    /**
     * 脱敏银行卡号
     * 
     * @param cardNumber 原始银行卡号
     * @return 脱敏后的银行卡号
     */
    String maskCardNumber(String cardNumber);

    /**
     * 脱敏持卡人姓名
     * 
     * @param holderName 原始持卡人姓名
     * @return 脱敏后的持卡人姓名
     */
    String maskHolderName(String holderName);

    /**
     * 银行卡验证结果
     */
    class BankCardValidationResult {
        private boolean success;
        private String errorMessage;
        private String bankName;
        private String cardType;

        public BankCardValidationResult(boolean success, String errorMessage) {
            this.success = success;
            this.errorMessage = errorMessage;
        }

        public BankCardValidationResult(boolean success, String bankName, String cardType) {
            this.success = success;
            this.bankName = bankName;
            this.cardType = cardType;
        }

        // getters and setters
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        public String getBankName() { return bankName; }
        public void setBankName(String bankName) { this.bankName = bankName; }
        public String getCardType() { return cardType; }
        public void setCardType(String cardType) { this.cardType = cardType; }
    }

    /**
     * 银行信息
     */
    class BankInfo {
        private String bankName;
        private String bankCode;
        private String cardType;
        private String iconUrl;

        public BankInfo(String bankName, String bankCode, String cardType, String iconUrl) {
            this.bankName = bankName;
            this.bankCode = bankCode;
            this.cardType = cardType;
            this.iconUrl = iconUrl;
        }

        // getters and setters
        public String getBankName() { return bankName; }
        public void setBankName(String bankName) { this.bankName = bankName; }
        public String getBankCode() { return bankCode; }
        public void setBankCode(String bankCode) { this.bankCode = bankCode; }
        public String getCardType() { return cardType; }
        public void setCardType(String cardType) { this.cardType = cardType; }
        public String getIconUrl() { return iconUrl; }
        public void setIconUrl(String iconUrl) { this.iconUrl = iconUrl; }
    }
}