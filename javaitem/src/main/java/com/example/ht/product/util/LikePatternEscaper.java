package com.example.ht.product.util;

import org.springframework.util.StringUtils;

/**
 * 商品列表「品牌」筛选（需求11.1-28）的 LIKE 通配符转义工具。
 *
 * <p>品牌名来自管理端配置（后期由甲方往配置里加），会被拼进
 * {@code AND p.name LIKE CONCAT('%', #{brand}, '%')} 的 {@code #{} 占位符}。
 * 虽然 {@code #{}} 是预编译参数、不存在 SQL 注入，但 {@code %}、{@code _} 是 LIKE 的
 * 通配符：品牌名里一旦出现（例如「A_B」「100%」），会把"名字包含该品牌"变成
 * "名字能匹配该模式"，从而多匹配出无关商品。因此这里按 MySQL 默认转义字符
 * {@code \} 把 {@code \}、{@code %}、{@code _} 三个字符各自加一个反斜杠前缀。</p>
 *
 * <p>本类只做转义，不做 trim 以外的任何规范化；空白（含全角空格）一律视为"没有品牌筛选"，
 * 返回 null 让 Mapper 的 {@code <if test="brand != null and brand != ''">} 整体跳过，
 * 从而保证"不传 brand 时 SQL 与老版本完全一致"。</p>
 */
public final class LikePatternEscaper {

    private LikePatternEscaper() {
    }

    /**
     * 转义 LIKE 模式里的特殊字符：{@code \} → {@code \\}、{@code %} → {@code \%}、{@code _} → {@code \_}。
     *
     * @param raw 原始字符串，可为 null
     * @return 转义后的字符串（null 进 null 出，其余字符原样保留）
     */
    public static String escape(String raw) {
        if (raw == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(raw.length() + 8);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\\' || c == '%' || c == '_') {
                sb.append('\\');
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /**
     * 先判空再转义：null / 空串 / 纯空白（含全角空格）返回 null，非空则去除首尾空白后转义。
     *
     * @param raw 原始品牌名（可来自请求参数或配置）
     * @return 可直接作为 {@code #{brand}} 传入 Mapper 的值；无品牌筛选时为 null
     */
    public static String escapeOrNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = StringUtils.trimWhitespace(raw);
        if (trimmed == null || trimmed.isEmpty()) {
            return null;
        }
        return escape(trimmed);
    }
}
