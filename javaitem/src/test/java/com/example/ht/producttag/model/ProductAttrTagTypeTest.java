package com.example.ht.producttag.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ProductAttrTagTypeTest {

    @Test
    void fromStringShouldParseSpecAndColor() {
        assertEquals(ProductAttrTagType.SPEC, ProductAttrTagType.fromString("spec"));
        assertEquals(ProductAttrTagType.COLOR, ProductAttrTagType.fromString(" COLOR "));
    }

    @Test
    void fromStringShouldRejectNullOrUnknown() {
        assertThrows(IllegalArgumentException.class, () -> ProductAttrTagType.fromString(null));
        assertThrows(IllegalArgumentException.class, () -> ProductAttrTagType.fromString("unknown"));
    }
}
