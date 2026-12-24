package com.example.ht.textregex;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

/** 文案按钮、OCR结果与转存共用同一份可配置提取策略。 */
@Service
@RequiredArgsConstructor
public class CodeRecognitionService {
    public static final List<String> BARCODE_DEFAULTS = Collections.unmodifiableList(Arrays.asList(
            "(?i)(?:条形码|条码|bar\\s*code|EAN|UPC)[：:＝=\\s]*([0-9]{8,13})(?![0-9])",
            "(?<![0-9])([0-9]{13})(?![0-9])", "(?<![0-9])([0-9]{12})(?![0-9])",
            "(?<![0-9])([0-9]{8})(?![0-9])"));
    public static final List<String> PRODUCT_CODE_DEFAULTS = Collections.unmodifiableList(Arrays.asList(
            "(?i)(?:货号|款号|编号|型号|商品编码|article|item\\s*(?:no|number|code)|sku|style\\s*(?:no|number))[：:＝=\\s]*([A-Za-z0-9_-]{2,30})",
            "(?i)(?:NO)[.:\\s：]*([A-Za-z0-9_-]{2,30})"));
    private final TextRegexConfigService config;

    public String extract(String kind, String text) {
        String group = "barcode".equals(kind) ? "barcodeExtract" : "productCode".equals(kind) ? "productCodeExtract" : null;
        if (group == null) throw new IllegalArgumentException("不支持的识别类型");
        if (text == null || text.trim().isEmpty()) return null;
        if (text.length() > 20000) throw new IllegalArgumentException("识别文案不能超过20000字");
        List<String> defaults = "barcode".equals(kind) ? BARCODE_DEFAULTS : PRODUCT_CODE_DEFAULTS;
        List<Pattern> patterns = config.patterns(group, defaults.stream().map(Pattern::compile).collect(Collectors.toList()));
        for (Pattern pattern : patterns) {
            Matcher match = pattern.matcher(text);
            while (match.find()) {
                if (match.groupCount() < 1 || match.group(1) == null) continue;
                String value = match.group(1).trim();
                if ("barcode".equals(kind) ? value.matches("[0-9]{8,13}") : value.matches("[A-Za-z0-9_.-]{2,64}")) return value;
            }
        }
        return null;
    }
}
