package com.example.ht.onboard.service.impl;

import com.example.ht.onboard.dto.OnboardApplyDTO;
import com.example.ht.onboard.service.OnboardFieldValidationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 进件资料字段校验服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@org.springframework.context.annotation.Primary
@Service
public class OnboardFieldValidationServiceImpl implements OnboardFieldValidationService {

    /**
     * 常用正则表达式
     */
    private static final String MOBILE_PATTERN = "^1[3-9]\\d{9}$";
    private static final String EMAIL_PATTERN = "^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$";
    private static final String ID_CARD_PATTERN = "^[1-9]\\d{5}(18|19|20)\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])\\d{3}[\\dXx]$";
    private static final String UNIFIED_SOCIAL_CREDIT_CODE_PATTERN = "^[0-9A-HJ-NPQRTUWXY]{2}\\d{6}[0-9A-HJ-NPQRTUWXY]{10}$";
    private static final String BUSINESS_LICENSE_PATTERN = "^\\d{15}$|^\\d{18}$|^[0-9A-HJ-NPQRTUWXY]{18}$";
    
    /**
     * 商户类型字段配置映射
     */
    private static final Map<String, MerchantTypeFieldConfig> MERCHANT_TYPE_CONFIGS = new HashMap<>();
    
    static {
        initMerchantTypeConfigs();
    }

    @Override
    public FieldValidationResult validateOnboardApply(OnboardApplyDTO applyDTO) {
        log.info("验证进件申请数据，商户类型：{}", applyDTO.getMerchantType());
        
        if (applyDTO == null) {
            return FieldValidationResult.failure(Arrays.asList(
                new FieldValidationError("applyDTO", "申请数据", ValidationRuleTypes.REQUIRED, 
                    "APPLY_DTO_NULL", "申请数据不能为空", null)
            ));
        }
        
        // 转换为字段数据映射
        Map<String, Object> fieldData = convertToFieldMap(applyDTO);
        
        // 执行字段校验
        return validateFields(applyDTO.getMerchantType(), fieldData);
    }

    @Override
    public FieldValidationResult validateFields(String merchantType, Map<String, Object> fieldData) {
        log.debug("执行字段校验，商户类型：{}，字段数量：{}", merchantType, fieldData.size());
        
        List<FieldValidationError> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        
        // 获取字段配置
        MerchantTypeFieldConfig config = getFieldConfig(merchantType);
        if (config == null) {
            errors.add(new FieldValidationError("merchantType", "商户类型", ValidationRuleTypes.ENUM, 
                "UNSUPPORTED_MERCHANT_TYPE", "不支持的商户类型：" + merchantType, merchantType));
            return FieldValidationResult.failure(errors);
        }
        
        // 逐个校验字段
        for (FieldValidationRule rule : config.getFieldRules()) {
            Object fieldValue = fieldData.get(rule.getFieldName());
            
            // 检查条件校验
            if (StringUtils.hasText(rule.getCondition()) && 
                !evaluateCondition(rule.getCondition(), fieldData)) {
                continue; // 条件不满足，跳过此规则
            }
            
            FieldValidationError error = validateSingleField(rule, fieldValue, fieldData);
            if (error != null) {
                errors.add(error);
            }
        }
        
        // 检查条件必填字段
        checkConditionalRequiredFields(config, fieldData, errors);
        
        log.debug("字段校验完成，错误数量：{}", errors.size());
        
        if (errors.isEmpty()) {
            FieldValidationResult result = FieldValidationResult.success();
            result.setWarnings(warnings);
            return result;
        } else {
            return FieldValidationResult.failure(errors);
        }
    }

    @Override
    public MerchantTypeFieldConfig getFieldConfig(String merchantType) {
        return MERCHANT_TYPE_CONFIGS.get(merchantType);
    }

    @Override
    public List<MerchantTypeFieldConfig> getAllMerchantTypeConfigs() {
        return new ArrayList<>(MERCHANT_TYPE_CONFIGS.values());
    }

    @Override
    public boolean isFieldRequired(String merchantType, String fieldName, Map<String, Object> fieldData) {
        MerchantTypeFieldConfig config = getFieldConfig(merchantType);
        if (config == null) {
            return false;
        }
        
        // 检查基础必填规则
        for (FieldValidationRule rule : config.getFieldRules()) {
            if (rule.getFieldName().equals(fieldName) && rule.isRequired()) {
                // 检查条件
                if (StringUtils.hasText(rule.getCondition())) {
                    return evaluateCondition(rule.getCondition(), fieldData);
                } else {
                    return true;
                }
            }
        }
        
        // 检查条件必填字段
        if (config.getConditionalRequiredFields() != null) {
            for (Map.Entry<String, List<String>> entry : config.getConditionalRequiredFields().entrySet()) {
                if (entry.getValue().contains(fieldName)) {
                    return evaluateCondition(entry.getKey(), fieldData);
                }
            }
        }
        
        return false;
    }

    @Override
    public List<FieldValidationRule> getFieldRules(String merchantType, String fieldName) {
        MerchantTypeFieldConfig config = getFieldConfig(merchantType);
        if (config == null) {
            return Collections.emptyList();
        }
        
        return config.getFieldRules().stream()
            .filter(rule -> rule.getFieldName().equals(fieldName))
            .collect(ArrayList::new, (list, rule) -> list.add(rule), ArrayList::addAll);
    }

    @Override
    public FieldValidationError validateSingleField(FieldValidationRule rule, Object fieldValue, Map<String, Object> allFieldData) {
        String fieldName = rule.getFieldName();
        String fieldLabel = rule.getFieldLabel();
        String ruleType = rule.getRuleType();
        
        // 必填校验
        if (rule.isRequired() && isEmpty(fieldValue)) {
            return new FieldValidationError(fieldName, fieldLabel, ValidationRuleTypes.REQUIRED,
                "FIELD_REQUIRED", rule.getErrorMessage() != null ? rule.getErrorMessage() : fieldLabel + "为必填项", fieldValue);
        }
        
        // 如果字段为空且非必填，跳过后续校验
        if (isEmpty(fieldValue)) {
            return null;
        }
        
        String stringValue = String.valueOf(fieldValue);
        
        switch (ruleType) {
            case ValidationRuleTypes.LENGTH:
                return validateLength(rule, stringValue);
            case ValidationRuleTypes.FORMAT:
                return validateFormat(rule, stringValue);
            case ValidationRuleTypes.ENUM:
                return validateEnum(rule, stringValue);
            case ValidationRuleTypes.CUSTOM:
                return validateCustom(rule, fieldValue, allFieldData);
            default:
                return null;
        }
    }

    @Override
    public boolean evaluateCondition(String condition, Map<String, Object> fieldData) {
        if (!StringUtils.hasText(condition)) {
            return true;
        }
        
        // 简单的条件表达式评估（实际项目中可以使用SpEL或其他表达式引擎）
        try {
            // 支持格式：fieldName=value, fieldName!=value, fieldName in [value1,value2]
            if (condition.contains("=")) {
                String[] parts = condition.split("=");
                if (parts.length == 2) {
                    String fieldName = parts[0].trim();
                    String expectedValue = parts[1].trim();
                    
                    if (condition.contains("!=")) {
                        fieldName = parts[0].replace("!", "").trim();
                        Object actualValue = fieldData.get(fieldName);
                        return !expectedValue.equals(String.valueOf(actualValue));
                    } else {
                        Object actualValue = fieldData.get(fieldName);
                        return expectedValue.equals(String.valueOf(actualValue));
                    }
                }
            } else if (condition.contains(" in ")) {
                String[] parts = condition.split(" in ");
                if (parts.length == 2) {
                    String fieldName = parts[0].trim();
                    String valueList = parts[1].trim().replaceAll("[\\[\\]]", "");
                    List<String> allowedValues = Arrays.asList(valueList.split(","));
                    Object actualValue = fieldData.get(fieldName);
                    return allowedValues.contains(String.valueOf(actualValue));
                }
            }
            
            return true;
        } catch (Exception e) {
            log.warn("条件表达式评估失败：{}", condition, e);
            return false;
        }
    }

    /**
     * 初始化商户类型配置
     */
    private static void initMerchantTypeConfigs() {
        // 企业商户配置
        MERCHANT_TYPE_CONFIGS.put("ENTERPRISE", createEnterpriseConfig());
        
        // 个体工商户配置
        MERCHANT_TYPE_CONFIGS.put("INDIVIDUAL", createIndividualConfig());
        
        // 个人商户配置
        MERCHANT_TYPE_CONFIGS.put("PERSONAL", createPersonalConfig());
    }

    /**
     * 创建企业商户配置
     */
    private static MerchantTypeFieldConfig createEnterpriseConfig() {
        MerchantTypeFieldConfig config = new MerchantTypeFieldConfig();
        config.setMerchantType("ENTERPRISE");
        config.setMerchantTypeName("企业商户");
        
        List<FieldValidationRule> rules = new ArrayList<>();
        
        // 商户名称
        FieldValidationRule merchantNameRule = new FieldValidationRule();
        merchantNameRule.setFieldName("merchantName");
        merchantNameRule.setFieldLabel("商户名称");
        merchantNameRule.setRuleType(ValidationRuleTypes.REQUIRED);
        merchantNameRule.setRequired(true);
        merchantNameRule.setMinLength(2);
        merchantNameRule.setMaxLength(100);
        merchantNameRule.setErrorMessage("商户名称必填，长度2-100个字符");
        rules.add(merchantNameRule);
        
        // 统一社会信用代码
        FieldValidationRule creditCodeRule = new FieldValidationRule();
        creditCodeRule.setFieldName("unifiedSocialCreditCode");
        creditCodeRule.setFieldLabel("统一社会信用代码");
        creditCodeRule.setRuleType(ValidationRuleTypes.FORMAT);
        creditCodeRule.setRequired(true);
        creditCodeRule.setPattern(UNIFIED_SOCIAL_CREDIT_CODE_PATTERN);
        creditCodeRule.setErrorMessage("统一社会信用代码格式不正确");
        rules.add(creditCodeRule);
        
        // 营业执照注册号
        FieldValidationRule licenseRule = new FieldValidationRule();
        licenseRule.setFieldName("businessLicenseNumber");
        licenseRule.setFieldLabel("营业执照注册号");
        licenseRule.setRuleType(ValidationRuleTypes.FORMAT);
        licenseRule.setRequired(true);
        licenseRule.setPattern(BUSINESS_LICENSE_PATTERN);
        licenseRule.setErrorMessage("营业执照注册号格式不正确");
        rules.add(licenseRule);
        
        // 法人姓名
        FieldValidationRule legalPersonRule = new FieldValidationRule();
        legalPersonRule.setFieldName("legalPersonName");
        legalPersonRule.setFieldLabel("法人姓名");
        legalPersonRule.setRuleType(ValidationRuleTypes.REQUIRED);
        legalPersonRule.setRequired(true);
        legalPersonRule.setMinLength(2);
        legalPersonRule.setMaxLength(50);
        legalPersonRule.setErrorMessage("法人姓名必填，长度2-50个字符");
        rules.add(legalPersonRule);
        
        // 法人身份证号
        FieldValidationRule legalPersonIdRule = new FieldValidationRule();
        legalPersonIdRule.setFieldName("legalPersonIdCard");
        legalPersonIdRule.setFieldLabel("法人身份证号");
        legalPersonIdRule.setRuleType(ValidationRuleTypes.FORMAT);
        legalPersonIdRule.setRequired(true);
        legalPersonIdRule.setPattern(ID_CARD_PATTERN);
        legalPersonIdRule.setErrorMessage("法人身份证号格式不正确");
        rules.add(legalPersonIdRule);
        
        // 联系手机号
        FieldValidationRule mobileRule = new FieldValidationRule();
        mobileRule.setFieldName("contactMobile");
        mobileRule.setFieldLabel("联系手机号");
        mobileRule.setRuleType(ValidationRuleTypes.FORMAT);
        mobileRule.setRequired(true);
        mobileRule.setPattern(MOBILE_PATTERN);
        mobileRule.setErrorMessage("联系手机号格式不正确");
        rules.add(mobileRule);
        
        // 联系邮箱
        FieldValidationRule emailRule = new FieldValidationRule();
        emailRule.setFieldName("contactEmail");
        emailRule.setFieldLabel("联系邮箱");
        emailRule.setRuleType(ValidationRuleTypes.FORMAT);
        emailRule.setRequired(false);
        emailRule.setPattern(EMAIL_PATTERN);
        emailRule.setErrorMessage("联系邮箱格式不正确");
        rules.add(emailRule);
        
        // MCC码
        FieldValidationRule mccRule = new FieldValidationRule();
        mccRule.setFieldName("mcc");
        mccRule.setFieldLabel("MCC码");
        mccRule.setRuleType(ValidationRuleTypes.FORMAT);
        mccRule.setRequired(true);
        mccRule.setPattern("^\\d{4}$");
        mccRule.setErrorMessage("MCC码必须为4位数字");
        rules.add(mccRule);
        
        // 经营地址相关字段
        addAddressRules(rules, true);
        
        config.setFieldRules(rules);
        
        // 条件必填字段
        Map<String, List<String>> conditionalFields = new HashMap<>();
        // 如果选择了特定MCC码，则需要填写特殊资质
        conditionalFields.put("mcc in [5912,5921,5922]", Arrays.asList("specialQualification"));
        config.setConditionalRequiredFields(conditionalFields);
        
        return config;
    }

    /**
     * 创建个体工商户配置
     */
    private static MerchantTypeFieldConfig createIndividualConfig() {
        MerchantTypeFieldConfig config = new MerchantTypeFieldConfig();
        config.setMerchantType("INDIVIDUAL");
        config.setMerchantTypeName("个体工商户");
        
        List<FieldValidationRule> rules = new ArrayList<>();
        
        // 商户名称
        FieldValidationRule merchantNameRule = new FieldValidationRule();
        merchantNameRule.setFieldName("merchantName");
        merchantNameRule.setFieldLabel("商户名称");
        merchantNameRule.setRuleType(ValidationRuleTypes.REQUIRED);
        merchantNameRule.setRequired(true);
        merchantNameRule.setMinLength(2);
        merchantNameRule.setMaxLength(50);
        merchantNameRule.setErrorMessage("商户名称必填，长度2-50个字符");
        rules.add(merchantNameRule);
        
        // 营业执照注册号
        FieldValidationRule licenseRule = new FieldValidationRule();
        licenseRule.setFieldName("businessLicenseNumber");
        licenseRule.setFieldLabel("营业执照注册号");
        licenseRule.setRuleType(ValidationRuleTypes.FORMAT);
        licenseRule.setRequired(true);
        licenseRule.setPattern(BUSINESS_LICENSE_PATTERN);
        licenseRule.setErrorMessage("营业执照注册号格式不正确");
        rules.add(licenseRule);
        
        // 经营者姓名
        FieldValidationRule operatorNameRule = new FieldValidationRule();
        operatorNameRule.setFieldName("operatorName");
        operatorNameRule.setFieldLabel("经营者姓名");
        operatorNameRule.setRuleType(ValidationRuleTypes.REQUIRED);
        operatorNameRule.setRequired(true);
        operatorNameRule.setMinLength(2);
        operatorNameRule.setMaxLength(50);
        operatorNameRule.setErrorMessage("经营者姓名必填，长度2-50个字符");
        rules.add(operatorNameRule);
        
        // 经营者身份证号
        FieldValidationRule operatorIdRule = new FieldValidationRule();
        operatorIdRule.setFieldName("operatorIdCard");
        operatorIdRule.setFieldLabel("经营者身份证号");
        operatorIdRule.setRuleType(ValidationRuleTypes.FORMAT);
        operatorIdRule.setRequired(true);
        operatorIdRule.setPattern(ID_CARD_PATTERN);
        operatorIdRule.setErrorMessage("经营者身份证号格式不正确");
        rules.add(operatorIdRule);
        
        // 联系手机号
        FieldValidationRule mobileRule = new FieldValidationRule();
        mobileRule.setFieldName("contactMobile");
        mobileRule.setFieldLabel("联系手机号");
        mobileRule.setRuleType(ValidationRuleTypes.FORMAT);
        mobileRule.setRequired(true);
        mobileRule.setPattern(MOBILE_PATTERN);
        mobileRule.setErrorMessage("联系手机号格式不正确");
        rules.add(mobileRule);
        
        // MCC码
        FieldValidationRule mccRule = new FieldValidationRule();
        mccRule.setFieldName("mcc");
        mccRule.setFieldLabel("MCC码");
        mccRule.setRuleType(ValidationRuleTypes.FORMAT);
        mccRule.setRequired(true);
        mccRule.setPattern("^\\d{4}$");
        mccRule.setErrorMessage("MCC码必须为4位数字");
        rules.add(mccRule);
        
        // 经营地址相关字段
        addAddressRules(rules, true);
        
        config.setFieldRules(rules);
        return config;
    }

    /**
     * 创建个人商户配置
     */
    private static MerchantTypeFieldConfig createPersonalConfig() {
        MerchantTypeFieldConfig config = new MerchantTypeFieldConfig();
        config.setMerchantType("PERSONAL");
        config.setMerchantTypeName("个人商户");
        
        List<FieldValidationRule> rules = new ArrayList<>();
        
        // 商户名称（可以是个人姓名）
        FieldValidationRule merchantNameRule = new FieldValidationRule();
        merchantNameRule.setFieldName("merchantName");
        merchantNameRule.setFieldLabel("商户名称");
        merchantNameRule.setRuleType(ValidationRuleTypes.REQUIRED);
        merchantNameRule.setRequired(true);
        merchantNameRule.setMinLength(2);
        merchantNameRule.setMaxLength(50);
        merchantNameRule.setErrorMessage("商户名称必填，长度2-50个字符");
        rules.add(merchantNameRule);
        
        // 个人姓名
        FieldValidationRule personalNameRule = new FieldValidationRule();
        personalNameRule.setFieldName("personalName");
        personalNameRule.setFieldLabel("个人姓名");
        personalNameRule.setRuleType(ValidationRuleTypes.REQUIRED);
        personalNameRule.setRequired(true);
        personalNameRule.setMinLength(2);
        personalNameRule.setMaxLength(50);
        personalNameRule.setErrorMessage("个人姓名必填，长度2-50个字符");
        rules.add(personalNameRule);
        
        // 身份证号
        FieldValidationRule idCardRule = new FieldValidationRule();
        idCardRule.setFieldName("personalIdCard");
        idCardRule.setFieldLabel("身份证号");
        idCardRule.setRuleType(ValidationRuleTypes.FORMAT);
        idCardRule.setRequired(true);
        idCardRule.setPattern(ID_CARD_PATTERN);
        idCardRule.setErrorMessage("身份证号格式不正确");
        rules.add(idCardRule);
        
        // 联系手机号
        FieldValidationRule mobileRule = new FieldValidationRule();
        mobileRule.setFieldName("contactMobile");
        mobileRule.setFieldLabel("联系手机号");
        mobileRule.setRuleType(ValidationRuleTypes.FORMAT);
        mobileRule.setRequired(true);
        mobileRule.setPattern(MOBILE_PATTERN);
        mobileRule.setErrorMessage("联系手机号格式不正确");
        rules.add(mobileRule);
        
        // MCC码（个人商户限制部分MCC）
        FieldValidationRule mccRule = new FieldValidationRule();
        mccRule.setFieldName("mcc");
        mccRule.setFieldLabel("MCC码");
        mccRule.setRuleType(ValidationRuleTypes.ENUM);
        mccRule.setRequired(true);
        mccRule.setAllowedValues(Arrays.asList("5999", "5732", "5734", "5735")); // 限制个人可用的MCC
        mccRule.setErrorMessage("个人商户只能选择指定的MCC码");
        rules.add(mccRule);
        
        // 经营地址相关字段
        addAddressRules(rules, false); // 个人商户地址可选
        
        config.setFieldRules(rules);
        return config;
    }

    /**
     * 添加地址相关校验规则
     */
    private static void addAddressRules(List<FieldValidationRule> rules, boolean required) {
        // 省份
        FieldValidationRule provinceRule = new FieldValidationRule();
        provinceRule.setFieldName("province");
        provinceRule.setFieldLabel("省份");
        provinceRule.setRuleType(ValidationRuleTypes.REQUIRED);
        provinceRule.setRequired(required);
        provinceRule.setMinLength(2);
        provinceRule.setMaxLength(20);
        provinceRule.setErrorMessage("省份" + (required ? "必填" : "选填") + "，长度2-20个字符");
        rules.add(provinceRule);
        
        // 城市
        FieldValidationRule cityRule = new FieldValidationRule();
        cityRule.setFieldName("city");
        cityRule.setFieldLabel("城市");
        cityRule.setRuleType(ValidationRuleTypes.REQUIRED);
        cityRule.setRequired(required);
        cityRule.setMinLength(2);
        cityRule.setMaxLength(20);
        cityRule.setErrorMessage("城市" + (required ? "必填" : "选填") + "，长度2-20个字符");
        rules.add(cityRule);
        
        // 区县
        FieldValidationRule districtRule = new FieldValidationRule();
        districtRule.setFieldName("district");
        districtRule.setFieldLabel("区县");
        districtRule.setRuleType(ValidationRuleTypes.REQUIRED);
        districtRule.setRequired(required);
        districtRule.setMinLength(2);
        districtRule.setMaxLength(20);
        districtRule.setErrorMessage("区县" + (required ? "必填" : "选填") + "，长度2-20个字符");
        rules.add(districtRule);
        
        // 详细地址
        FieldValidationRule addressRule = new FieldValidationRule();
        addressRule.setFieldName("address");
        addressRule.setFieldLabel("详细地址");
        addressRule.setRuleType(ValidationRuleTypes.REQUIRED);
        addressRule.setRequired(required);
        addressRule.setMinLength(5);
        addressRule.setMaxLength(200);
        addressRule.setErrorMessage("详细地址" + (required ? "必填" : "选填") + "，长度5-200个字符");
        rules.add(addressRule);
    }

    /**
     * 转换申请DTO为字段映射
     */
    private Map<String, Object> convertToFieldMap(OnboardApplyDTO dto) {
        Map<String, Object> fieldMap = new HashMap<>();
        
        fieldMap.put("merchantName", dto.getMerchantName());
        fieldMap.put("shortName", dto.getShortName());
        fieldMap.put("merchantType", dto.getMerchantType());
        fieldMap.put("mcc", dto.getMcc());
        fieldMap.put("province", dto.getProvince());
        fieldMap.put("city", dto.getCity());
        fieldMap.put("district", dto.getDistrict());
        fieldMap.put("address", dto.getAddress());
        
        // 从payloadJson中解析其他字段
        if (StringUtils.hasText(dto.getPayloadJson())) {
            try {
                // 这里应该解析JSON，简化处理
                // Map<String, Object> payload = JsonUtils.parseJson(dto.getPayloadJson());
                // fieldMap.putAll(payload);
            } catch (Exception e) {
                log.warn("解析payloadJson失败", e);
            }
        }
        
        return fieldMap;
    }

    /**
     * 检查条件必填字段
     */
    private void checkConditionalRequiredFields(MerchantTypeFieldConfig config, 
                                              Map<String, Object> fieldData, 
                                              List<FieldValidationError> errors) {
        if (config.getConditionalRequiredFields() == null) {
            return;
        }
        
        for (Map.Entry<String, List<String>> entry : config.getConditionalRequiredFields().entrySet()) {
            if (evaluateCondition(entry.getKey(), fieldData)) {
                for (String fieldName : entry.getValue()) {
                    Object fieldValue = fieldData.get(fieldName);
                    if (isEmpty(fieldValue)) {
                        errors.add(new FieldValidationError(fieldName, fieldName, ValidationRuleTypes.CONDITIONAL,
                            "CONDITIONAL_REQUIRED", "根据条件" + entry.getKey() + "，字段" + fieldName + "为必填项", fieldValue));
                    }
                }
            }
        }
    }

    /**
     * 长度校验
     */
    private FieldValidationError validateLength(FieldValidationRule rule, String value) {
        if (rule.getMinLength() != null && value.length() < rule.getMinLength()) {
            return new FieldValidationError(rule.getFieldName(), rule.getFieldLabel(), ValidationRuleTypes.LENGTH,
                "LENGTH_TOO_SHORT", rule.getFieldLabel() + "长度不能少于" + rule.getMinLength() + "个字符", value);
        }
        
        if (rule.getMaxLength() != null && value.length() > rule.getMaxLength()) {
            return new FieldValidationError(rule.getFieldName(), rule.getFieldLabel(), ValidationRuleTypes.LENGTH,
                "LENGTH_TOO_LONG", rule.getFieldLabel() + "长度不能超过" + rule.getMaxLength() + "个字符", value);
        }
        
        return null;
    }

    /**
     * 格式校验
     */
    private FieldValidationError validateFormat(FieldValidationRule rule, String value) {
        if (StringUtils.hasText(rule.getPattern())) {
            if (!Pattern.matches(rule.getPattern(), value)) {
                return new FieldValidationError(rule.getFieldName(), rule.getFieldLabel(), ValidationRuleTypes.FORMAT,
                    "FORMAT_INVALID", rule.getErrorMessage() != null ? rule.getErrorMessage() : 
                    rule.getFieldLabel() + "格式不正确", value);
            }
        }
        
        return null;
    }

    /**
     * 枚举值校验
     */
    private FieldValidationError validateEnum(FieldValidationRule rule, String value) {
        if (rule.getAllowedValues() != null && !rule.getAllowedValues().contains(value)) {
            return new FieldValidationError(rule.getFieldName(), rule.getFieldLabel(), ValidationRuleTypes.ENUM,
                "ENUM_INVALID", rule.getFieldLabel() + "值不在允许范围内，允许值：" + 
                String.join(",", rule.getAllowedValues()), value);
        }
        
        return null;
    }

    /**
     * 自定义校验
     */
    private FieldValidationError validateCustom(FieldValidationRule rule, Object fieldValue, Map<String, Object> allFieldData) {
        // 这里可以实现自定义校验逻辑
        // 例如：统一社会信用代码校验算法、身份证号校验算法等
        return null;
    }

    /**
     * 判断字段是否为空
     */
    private boolean isEmpty(Object value) {
        return value == null || (value instanceof String && !StringUtils.hasText((String) value));
    }
}