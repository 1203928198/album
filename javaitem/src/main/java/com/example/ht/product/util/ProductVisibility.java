package com.example.ht.product.util;

import com.example.ht.exception.BusinessException;
import java.util.Locale;

public final class ProductVisibility {
    private ProductVisibility() { }
    public static boolean canRead(String value, Long ownerId, Long userId) {
        if (ownerId != null && ownerId.equals(userId)) return true;
        try { return "0".equals(normalize(value)); }
        catch (BusinessException e) { return false; }
    }
    public static String normalize(String value) {
        if (value == null || value.trim().isEmpty()) return "0";
        String text = value.trim().toLowerCase(Locale.ROOT);
        if ("0".equals(text) || "public".equals(text) || "公开".equals(text) || "所有人可见".equals(text)) return "0";
        if ("1".equals(text) || "private".equals(text) || "私密".equals(text) || "仅自己可见".equals(text)) return "1";
        if ("2".equals(text) || "selected".equals(text) || "指定用户".equals(text) || "指定用户可见".equals(text)) return "2";
        throw new BusinessException(400, "商品可见性无效");
    }
}
