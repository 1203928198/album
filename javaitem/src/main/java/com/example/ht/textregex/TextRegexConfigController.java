package com.example.ht.textregex;

import com.example.ht.common.Result;
import com.example.ht.ocr.service.ImageContactRules;
import com.example.ht.product.strategy.impl.BaseTransferStrategy;
import com.example.ht.util.AdminPermissionUtil;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.regex.Pattern;

@Slf4j
@RestController
@RequestMapping("/admin/text-regex-config")
@RequiredArgsConstructor
public class TextRegexConfigController {
    private final TextRegexConfigService service;
    private final JdbcTemplate db;
    private final AdminPermissionUtil permission;

    @Data public static class Request { private Map<String,List<String>> rules; }

    @Data @lombok.AllArgsConstructor public static class SettingsResponse {
        @com.fasterxml.jackson.annotation.JsonInclude(value=com.fasterxml.jackson.annotation.JsonInclude.Include.ALWAYS, content=com.fasterxml.jackson.annotation.JsonInclude.Include.ALWAYS)
        private final Map<String,List<String>> rules;
        private final Map<String,List<String>> defaults;
    }

    @GetMapping public Result<SettingsResponse> read() {
        permission.checkAdminPermission("查看正则匹配设置","system:settings");
        try { return Result.success(response()); }
        catch (RuntimeException e) {
            log.error("读取正则匹配设置失败",e);
            return Result.error(500,"读取正则匹配设置失败");
        }
    }
    @PutMapping public Result<SettingsResponse> save(@RequestBody Request request) {
        permission.checkAdminPermission("修改正则匹配设置","system:settings");
        final String raw;
        try { raw=TextRegexConfigService.encode(request==null?null:request.getRules()); }
        catch (IllegalArgumentException e) { return Result.error(400,e.getMessage()); }
        try {
            // 所有分组原子保存，避免规则只更新一半。
            db.update("INSERT INTO system_config (group_data,name,config_key,config_value,config_desc,create_time,update_time) VALUES (18,?,?,?, ?,NOW(),NOW()) ON DUPLICATE KEY UPDATE config_value=VALUES(config_value),update_time=NOW()",
                    "正则匹配设置",TextRegexConfigService.CONFIG_KEY,raw,"文案联系方式、价格、图片联系方式、条形码及货号识别规则");
            service.invalidate();
            return Result.success(response());
        } catch (RuntimeException e) {
            log.error("保存正则匹配设置失败",e);
            return Result.error(500,"保存正则匹配设置失败");
        }
    }
    private SettingsResponse response() {
        return new SettingsResponse(service.readRules(),referenceDefaults());
    }
    /** Reference rules for editing; default mode retains each caller's code rules. */
    private Map<String,List<String>> referenceDefaults() {
        Map<String,List<String>> defaults=new LinkedHashMap<>();
        defaults.put("barcodeExtract", CodeRecognitionService.BARCODE_DEFAULTS);
        defaults.put("productCodeExtract", CodeRecognitionService.PRODUCT_CODE_DEFAULTS);
        defaults.put("imageContact",ImageContactRules.DEFAULT_RULES);
        defaults.put("contactMask",Arrays.asList(
                "(?i)(?:微\\s*信\\s*号?|w\\s*x|v\\s*x|weixin|wechat)\\s*[:：=\\-—_\\s]*[a-z][a-z0-9_-]{5,19}",
                "(?i)(?:电\\s*话|手\\s*机\\s*号?|联\\s*系\\s*电\\s*话|phone|tel|whatsapp)\\s*[:：=\\-—_\\s]*(?:\\+?86[-\\s]?)?1[3-9]\\d{9}",
                "(?i)(?:Q\\s*Q\\s*号?|Q\\s*Q|企鹅)\\s*[:：=\\-—_\\s]*[1-9]\\d{4,11}","(?<!\\d)1[3-9]\\d{9}(?!\\d)"));
        List<String> mask=new ArrayList<>();
        for (Pattern pattern:BaseTransferStrategy.removeOfficialPricePatterns) mask.add("(?U)"+pattern.pattern());
        defaults.put("priceMask",mask);
        defaults.put("priceExtract",Arrays.asList("[¥￥]\\s*(\\d+\\.?\\d{0,2})","(?:售价|零售价|标价|定价|现价|特价|促销价)[：:＝=\\s]*[¥￥]?\\s*(\\d+\\.?\\d{0,2})","(\\d+\\.?\\d{0,2})\\s*[元块]","(?i)RMB\\s*(\\d+\\.?\\d{0,2})"));
        return defaults;
    }
}
