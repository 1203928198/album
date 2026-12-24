package com.example.ht.user.enums;

import java.util.Arrays;

public enum PreviewStyleEnum {
    WATERFALL("waterfall"),
    SHOUJIHAO("shoujihao"),
    MOMENTS("moments"),
    LIST("list"),
    STYLE4("style4"),
    STALL("stall"),
    THREE_GRID_A("three-grid-a"),
    THREE_GRID_B("three-grid-b"),
    TWO_GRID("two-grid"),
    TWO_FOLD("two-fold");

    private final String value;

    PreviewStyleEnum(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static PreviewStyleEnum from(String value) {
        return Arrays.stream(values())
                .filter(e -> e.value.equalsIgnoreCase(value))
                .findFirst()
                .orElse(WATERFALL);
    }
}
