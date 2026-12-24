package com.example.ht.producttag.model;

import java.util.Locale;

public enum ProductAttrTagType {
    SPEC(1),
    COLOR(2);

    private final int code;

    ProductAttrTagType(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static ProductAttrTagType fromString(String value) {
        if (value == null) {
            throw new IllegalArgumentException("type 不能为空");
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        for (ProductAttrTagType t : values()) {
            if (t.name().equals(normalized)) {
                return t;
            }
        }
        throw new IllegalArgumentException("不支持的 type: " + value);
    }
}
