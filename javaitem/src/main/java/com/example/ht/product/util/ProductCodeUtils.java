package com.example.ht.product.util;

import java.util.Locale;

/** A stable code derived from the existing, globally unique product primary key. */
public final class ProductCodeUtils {
    private ProductCodeUtils() { }

    public static String generate(Long productId) {
        if (productId == null || productId <= 0) throw new IllegalArgumentException("商品ID无效");
        return "SP" + Long.toString(productId, 36).toUpperCase(Locale.ROOT);
    }
}
