package com.example.ht.product.util;

import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.Product;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Map;

/** Request-only options; all persistence uses existing product and schedule fields. */
public final class TransferPostOptions {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
            .withResolverStyle(ResolverStyle.STRICT);
    private TransferPostOptions() { }

    public static LocalDateTime unpublishAt(Map<String, Object> options, LocalDateTime now) {
        Object value = options == null ? null : options.get("unpublishAt");
        if (value == null || value.toString().trim().isEmpty()) return null;
        LocalDateTime target;
        try { target = LocalDateTime.parse(value.toString().trim(), TIME); }
        catch (RuntimeException e) { throw new BusinessException(400, "下架时间格式无效"); }
        if (!target.isAfter(now) || target.isAfter(now.plusYears(2)))
            throw new BusinessException(400, "下架时间必须在未来两年以内");
        return target;
    }

    public static String codeStrategy(Map<String, Object> options) {
        Object value = options == null ? null : options.get("codeStrategy");
        if (value == null) return null;
        String strategy = value.toString();
        if (!"copy".equals(strategy) && !"none".equals(strategy) && !"generate".equals(strategy))
            throw new BusinessException(400, "货号策略无效");
        return strategy;
    }

    public static void applyCode(Product source, Product target, Map<String, Object> options) {
        String strategy = codeStrategy(options);
        if ("copy".equals(strategy)) target.setProductCode(source.getProductCode() == null ? "" : source.getProductCode());
        else if ("none".equals(strategy)) target.setProductCode("");
        else if ("generate".equals(strategy)) target.setProductCode(target.getId() == null ? "" : ProductCodeUtils.generate(target.getId()));
    }
}
