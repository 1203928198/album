package com.example.ht.product.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 需求11.1-28：品牌筛选的 LIKE 通配符转义。
 *
 * <p>品牌名会被拼进 {@code name LIKE CONCAT('%', #{brand}, '%')}；{@code %}、{@code _}、{@code \}
 * 必须转义，否则「A_B」「100%」这类品牌名会从"包含"退化成"模式匹配"，捞出无关商品。</p>
 */
class LikePatternEscaperTest {

    @Test
    void escape_百分号与下划线与反斜杠_全部加反斜杠前缀() {
        assertEquals("\\%", LikePatternEscaper.escape("%"));
        assertEquals("\\_", LikePatternEscaper.escape("_"));
        assertEquals("\\\\", LikePatternEscaper.escape("\\"));
    }

    @Test
    void escape_品牌名里的通配符_已转义() {
        assertEquals("A\\_B", LikePatternEscaper.escape("A_B"));
        assertEquals("100\\%", LikePatternEscaper.escape("100%"));
        assertEquals("a\\%b\\_c\\\\d", LikePatternEscaper.escape("a%b_c\\d"));
    }

    @Test
    void escape_普通品牌名_原样返回() {
        assertEquals("PUMA/彪马", LikePatternEscaper.escape("PUMA/彪马"));
        assertEquals("Mizuno/美津浓", LikePatternEscaper.escape("Mizuno/美津浓"));
        assertEquals("39-48带半码", LikePatternEscaper.escape("39-48带半码"));
        // 斜杠不是 LIKE 通配符，不转义
        assertEquals("A/B", LikePatternEscaper.escape("A/B"));
    }

    @Test
    void escape_null进null出() {
        assertNull(LikePatternEscaper.escape(null));
    }

    @Test
    void escapeOrNull_空白一律返回null_让SQL分支整体跳过() {
        assertNull(LikePatternEscaper.escapeOrNull(null));
        assertNull(LikePatternEscaper.escapeOrNull(""));
        assertNull(LikePatternEscaper.escapeOrNull("   "));
        // 全角空格 U+3000 同样视为空
        assertNull(LikePatternEscaper.escapeOrNull("\u3000\u3000"));
    }

    @Test
    void escapeOrNull_去掉首尾空白后转义() {
        assertEquals("PUMA/彪马", LikePatternEscaper.escapeOrNull("  PUMA/彪马  "));
        assertEquals("A\\_B", LikePatternEscaper.escapeOrNull(" A_B "));
    }
}
