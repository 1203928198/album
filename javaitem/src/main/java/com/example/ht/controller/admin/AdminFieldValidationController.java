package com.example.ht.controller.admin;

import com.example.ht.common.Result;
import com.example.ht.onboard.service.OnboardFieldValidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;

import java.util.List;
import java.util.Map;

/**
 * 字段校验配置管理控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/field-validation")
@RequiredArgsConstructor
@Tag(name = "Field Validation", description = "字段校验配置管理接口")
public class AdminFieldValidationController {

    private final OnboardFieldValidationService fieldValidationService;

    @GetMapping("/merchant-types")
    @Operation(summary = "获取所有商户类型配置")
    public Result<List<OnboardFieldValidationService.MerchantTypeFieldConfig>> getMerchantTypeConfigs() {
        List<OnboardFieldValidationService.MerchantTypeFieldConfig> configs = 
            fieldValidationService.getAllMerchantTypeConfigs();
        return Result.success(200, "获取成功", configs);
    }

    @GetMapping("/merchant-type/{merchantType}")
    @Operation(summary = "获取指定商户类型的字段配置")
    public Result<OnboardFieldValidationService.MerchantTypeFieldConfig> getFieldConfig(
            @PathVariable @Parameter(description = "商户类型") String merchantType) {
        OnboardFieldValidationService.MerchantTypeFieldConfig config = 
            fieldValidationService.getFieldConfig(merchantType);
        
        if (config == null) {
            return Result.error(404, "不支持的商户类型：" + merchantType);
        }
        
        return Result.success(200, "获取成功", config);
    }

    @GetMapping("/merchant-type/{merchantType}/field/{fieldName}/rules")
    @Operation(summary = "获取指定字段的校验规则")
    public Result<List<OnboardFieldValidationService.FieldValidationRule>> getFieldRules(
            @PathVariable @Parameter(description = "商户类型") String merchantType,
            @PathVariable @Parameter(description = "字段名") String fieldName) {
        List<OnboardFieldValidationService.FieldValidationRule> rules = 
            fieldValidationService.getFieldRules(merchantType, fieldName);
        return Result.success(200, "获取成功", rules);
    }

    @PostMapping("/validate")
    @Operation(summary = "测试字段校验")
    public Result<OnboardFieldValidationService.FieldValidationResult> validateFields(
            @RequestParam @Parameter(description = "商户类型") String merchantType,
            @RequestBody @Parameter(description = "字段数据") Map<String, Object> fieldData) {
        OnboardFieldValidationService.FieldValidationResult result = 
            fieldValidationService.validateFields(merchantType, fieldData);
        return Result.success(200, "校验完成", result);
    }

    @GetMapping("/merchant-type/{merchantType}/field/{fieldName}/required")
    @Operation(summary = "检查字段是否为必填项")
    public Result<Boolean> isFieldRequired(
            @PathVariable @Parameter(description = "商户类型") String merchantType,
            @PathVariable @Parameter(description = "字段名") String fieldName,
            @RequestParam(required = false) @Parameter(description = "其他字段数据，用于条件校验") Map<String, Object> fieldData) {
        boolean required = fieldValidationService.isFieldRequired(merchantType, fieldName, fieldData);
        return Result.success(200, "检查完成", required);
    }

    @PostMapping("/evaluate-condition")
    @Operation(summary = "测试条件表达式")
    public Result<Boolean> evaluateCondition(
            @RequestParam @Parameter(description = "条件表达式") String condition,
            @RequestBody @Parameter(description = "字段数据") Map<String, Object> fieldData) {
        boolean result = fieldValidationService.evaluateCondition(condition, fieldData);
        return Result.success(200, "评估完成", result);
    }

    @GetMapping("/validation-rules")
    @Operation(summary = "获取所有校验规则类型")
    public Result<Map<String, String>> getValidationRuleTypes() {
        java.util.Map<String, String> ruleTypes = new java.util.HashMap<>();
        ruleTypes.put(OnboardFieldValidationService.ValidationRuleTypes.REQUIRED, "必填校验");
        ruleTypes.put(OnboardFieldValidationService.ValidationRuleTypes.LENGTH, "长度校验");
        ruleTypes.put(OnboardFieldValidationService.ValidationRuleTypes.FORMAT, "格式校验");
        ruleTypes.put(OnboardFieldValidationService.ValidationRuleTypes.ENUM, "枚举值校验");
        ruleTypes.put(OnboardFieldValidationService.ValidationRuleTypes.CUSTOM, "自定义校验");
        ruleTypes.put(OnboardFieldValidationService.ValidationRuleTypes.CONDITIONAL, "条件校验");
        return Result.success(200, "获取成功", ruleTypes);
    }

    @GetMapping("/field-validation-demo")
    @Operation(summary = "获取字段校验示例")
    public Result<Map<String, Object>> getFieldValidationDemo() {
        java.util.Map<String, Object> demo = new java.util.HashMap<>();
        java.util.Map<String, Object> enterpriseFields = new java.util.HashMap<>();
        enterpriseFields.put("merchantName", "深圳市腾讯计算机系统有限公司");
        enterpriseFields.put("unifiedSocialCreditCode", "91440300708461136T");
        enterpriseFields.put("businessLicenseNumber", "91440300708461136T");
        enterpriseFields.put("legalPersonName", "马化腾");
        enterpriseFields.put("legalPersonIdCard", "440301197109211234");
        enterpriseFields.put("contactMobile", "13800138000");
        enterpriseFields.put("contactEmail", "contact@tencent.com");
        enterpriseFields.put("mcc", "5734");
        enterpriseFields.put("province", "广东省");
        enterpriseFields.put("city", "深圳市");
        enterpriseFields.put("district", "南山区");
        enterpriseFields.put("address", "腾讯大厦");
        demo.put("enterpriseFields", enterpriseFields);

        java.util.Map<String, Object> individualFields = new java.util.HashMap<>();
        individualFields.put("merchantName", "张三小店");
        individualFields.put("businessLicenseNumber", "92440300MA5DXXXXXX");
        individualFields.put("operatorName", "张三");
        individualFields.put("operatorIdCard", "440301198001011234");
        individualFields.put("contactMobile", "13800138001");
        individualFields.put("mcc", "5999");
        individualFields.put("province", "广东省");
        individualFields.put("city", "深圳市");
        individualFields.put("district", "宝安区");
        individualFields.put("address", "某某街道某某号");
        demo.put("individualFields", individualFields);

        java.util.Map<String, Object> personalFields = new java.util.HashMap<>();
        personalFields.put("merchantName", "李四");
        personalFields.put("personalName", "李四");
        personalFields.put("personalIdCard", "440301199001011234");
        personalFields.put("contactMobile", "13800138002");
        personalFields.put("mcc", "5999");
        demo.put("personalFields", personalFields);

        return Result.success(200, "获取成功", demo);
    }
}