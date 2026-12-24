package com.example.ht.onboard.service;

import com.example.ht.onboard.dto.OnboardApplyDTO;
import java.util.List;
import java.util.Map;

/**
 * 进件资料字段校验服务接口
 * 支持分主体类型和必填项的细化校验规则
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface OnboardFieldValidationService {

    /**
     * 字段校验规则类型
     */
    interface ValidationRuleTypes {
        /** 必填校验 */
        String REQUIRED = "REQUIRED";
        /** 长度校验 */
        String LENGTH = "LENGTH";
        /** 格式校验 */
        String FORMAT = "FORMAT";
        /** 枚举值校验 */
        String ENUM = "ENUM";
        /** 自定义校验 */
        String CUSTOM = "CUSTOM";
        /** 条件校验 */
        String CONDITIONAL = "CONDITIONAL";
    }

    /**
     * 字段校验规则
     */
    class FieldValidationRule {
        private String fieldName;
        private String fieldLabel;
        private String ruleType;
        private boolean required;
        private Integer minLength;
        private Integer maxLength;
        private String pattern;
        private List<String> allowedValues;
        private String errorMessage;
        private String condition; // 条件表达式
        private Map<String, Object> parameters;
        
        // Getters and Setters
        public String getFieldName() { return fieldName; }
        public void setFieldName(String fieldName) { this.fieldName = fieldName; }
        
        public String getFieldLabel() { return fieldLabel; }
        public void setFieldLabel(String fieldLabel) { this.fieldLabel = fieldLabel; }
        
        public String getRuleType() { return ruleType; }
        public void setRuleType(String ruleType) { this.ruleType = ruleType; }
        
        public boolean isRequired() { return required; }
        public void setRequired(boolean required) { this.required = required; }
        
        public Integer getMinLength() { return minLength; }
        public void setMinLength(Integer minLength) { this.minLength = minLength; }
        
        public Integer getMaxLength() { return maxLength; }
        public void setMaxLength(Integer maxLength) { this.maxLength = maxLength; }
        
        public String getPattern() { return pattern; }
        public void setPattern(String pattern) { this.pattern = pattern; }
        
        public List<String> getAllowedValues() { return allowedValues; }
        public void setAllowedValues(List<String> allowedValues) { this.allowedValues = allowedValues; }
        
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        
        public String getCondition() { return condition; }
        public void setCondition(String condition) { this.condition = condition; }
        
        public Map<String, Object> getParameters() { return parameters; }
        public void setParameters(Map<String, Object> parameters) { this.parameters = parameters; }
    }

    /**
     * 字段校验错误
     */
    class FieldValidationError {
        private String fieldName;
        private String fieldLabel;
        private String ruleType;
        private String errorCode;
        private String errorMessage;
        private Object rejectedValue;
        
        public FieldValidationError() {}
        
        public FieldValidationError(String fieldName, String fieldLabel, String ruleType, 
                                  String errorCode, String errorMessage, Object rejectedValue) {
            this.fieldName = fieldName;
            this.fieldLabel = fieldLabel;
            this.ruleType = ruleType;
            this.errorCode = errorCode;
            this.errorMessage = errorMessage;
            this.rejectedValue = rejectedValue;
        }
        
        // Getters and Setters
        public String getFieldName() { return fieldName; }
        public void setFieldName(String fieldName) { this.fieldName = fieldName; }
        
        public String getFieldLabel() { return fieldLabel; }
        public void setFieldLabel(String fieldLabel) { this.fieldLabel = fieldLabel; }
        
        public String getRuleType() { return ruleType; }
        public void setRuleType(String ruleType) { this.ruleType = ruleType; }
        
        public String getErrorCode() { return errorCode; }
        public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
        
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        
        public Object getRejectedValue() { return rejectedValue; }
        public void setRejectedValue(Object rejectedValue) { this.rejectedValue = rejectedValue; }
    }

    /**
     * 字段校验结果
     */
    class FieldValidationResult {
        private boolean valid;
        private List<FieldValidationError> errors;
        private List<String> warnings;
        private Map<String, Object> metadata;
        
        public static FieldValidationResult success() {
            FieldValidationResult result = new FieldValidationResult();
            result.valid = true;
            return result;
        }
        
        public static FieldValidationResult failure(List<FieldValidationError> errors) {
            FieldValidationResult result = new FieldValidationResult();
            result.valid = false;
            result.errors = errors;
            return result;
        }
        
        // Getters and Setters
        public boolean isValid() { return valid; }
        public void setValid(boolean valid) { this.valid = valid; }
        
        public List<FieldValidationError> getErrors() { return errors; }
        public void setErrors(List<FieldValidationError> errors) { this.errors = errors; }
        
        public List<String> getWarnings() { return warnings; }
        public void setWarnings(List<String> warnings) { this.warnings = warnings; }
        
        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    }

    /**
     * 商户类型字段配置
     */
    class MerchantTypeFieldConfig {
        private String merchantType;
        private String merchantTypeName;
        private List<FieldValidationRule> fieldRules;
        private Map<String, List<String>> conditionalRequiredFields; // 条件必填字段
        
        // Getters and Setters
        public String getMerchantType() { return merchantType; }
        public void setMerchantType(String merchantType) { this.merchantType = merchantType; }
        
        public String getMerchantTypeName() { return merchantTypeName; }
        public void setMerchantTypeName(String merchantTypeName) { this.merchantTypeName = merchantTypeName; }
        
        public List<FieldValidationRule> getFieldRules() { return fieldRules; }
        public void setFieldRules(List<FieldValidationRule> fieldRules) { this.fieldRules = fieldRules; }
        
        public Map<String, List<String>> getConditionalRequiredFields() { return conditionalRequiredFields; }
        public void setConditionalRequiredFields(Map<String, List<String>> conditionalRequiredFields) { 
            this.conditionalRequiredFields = conditionalRequiredFields; 
        }
    }

    /**
     * 验证进件申请数据
     * 
     * @param applyDTO 申请数据
     * @return 校验结果
     */
    FieldValidationResult validateOnboardApply(OnboardApplyDTO applyDTO);

    /**
     * 验证指定商户类型的字段
     * 
     * @param merchantType 商户类型
     * @param fieldData 字段数据
     * @return 校验结果
     */
    FieldValidationResult validateFields(String merchantType, Map<String, Object> fieldData);

    /**
     * 获取指定商户类型的字段配置
     * 
     * @param merchantType 商户类型
     * @return 字段配置
     */
    MerchantTypeFieldConfig getFieldConfig(String merchantType);

    /**
     * 获取所有支持的商户类型配置
     * 
     * @return 商户类型配置列表
     */
    List<MerchantTypeFieldConfig> getAllMerchantTypeConfigs();

    /**
     * 检查字段是否为必填项
     * 
     * @param merchantType 商户类型
     * @param fieldName 字段名
     * @param fieldData 字段数据（用于条件校验）
     * @return 是否必填
     */
    boolean isFieldRequired(String merchantType, String fieldName, Map<String, Object> fieldData);

    /**
     * 获取字段的校验规则
     * 
     * @param merchantType 商户类型
     * @param fieldName 字段名
     * @return 校验规则列表
     */
    List<FieldValidationRule> getFieldRules(String merchantType, String fieldName);

    /**
     * 执行单个字段校验
     * 
     * @param rule 校验规则
     * @param fieldValue 字段值
     * @param allFieldData 所有字段数据（用于条件校验）
     * @return 校验结果
     */
    FieldValidationError validateSingleField(FieldValidationRule rule, Object fieldValue, Map<String, Object> allFieldData);

    /**
     * 验证条件表达式
     * 
     * @param condition 条件表达式
     * @param fieldData 字段数据
     * @return 条件是否成立
     */
    boolean evaluateCondition(String condition, Map<String, Object> fieldData);
}