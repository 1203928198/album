package com.example.ht.shop.service;

/**
 * 店铺链接校验服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ShopLinkValidationService {
    
    /**
     * 校验店铺链接格式
     * 
     * @param shopLink 店铺链接
     * @return 校验结果
     */
    ValidationResult validateLinkFormat(String shopLink);
    
    /**
     * 校验店铺链接唯一性
     * 
     * @param shopLink 店铺链接
     * @param excludeUserId 排除的用户ID（用于更新时检查）
     * @return 校验结果
     */
    ValidationResult validateLinkUniqueness(String shopLink, Long excludeUserId);
    
    /**
     * 校验自定义域名格式
     * 
     * @param customDomain 自定义域名
     * @return 校验结果
     */
    ValidationResult validateDomainFormat(String customDomain);
    
    /**
     * 校验自定义域名唯一性
     * 
     * @param customDomain 自定义域名
     * @param excludeUserId 排除的用户ID（用于更新时检查）
     * @return 校验结果
     */
    ValidationResult validateDomainUniqueness(String customDomain, Long excludeUserId);
    
    /**
     * 综合校验店铺链接
     * 
     * @param shopLink 店铺链接
     * @param excludeUserId 排除的用户ID
     * @return 校验结果
     */
    ValidationResult validateShopLink(String shopLink, Long excludeUserId);
    
    /**
     * 综合校验自定义域名
     * 
     * @param customDomain 自定义域名
     * @param excludeUserId 排除的用户ID
     * @return 校验结果
     */
    ValidationResult validateCustomDomain(String customDomain, Long excludeUserId);
    
    /**
     * 校验结果类
     */
    class ValidationResult {
        private boolean valid;
        private String errorCode;
        private String errorMessage;
        
        public static ValidationResult success() {
            ValidationResult result = new ValidationResult();
            result.valid = true;
            return result;
        }
        
        public static ValidationResult failure(String errorCode, String errorMessage) {
            ValidationResult result = new ValidationResult();
            result.valid = false;
            result.errorCode = errorCode;
            result.errorMessage = errorMessage;
            return result;
        }
        
        // Getters and Setters
        public boolean isValid() { return valid; }
        public void setValid(boolean valid) { this.valid = valid; }
        
        public String getErrorCode() { return errorCode; }
        public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
        
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    }
}