package com.example.ht.imagesearch.support;

import org.springframework.util.StringUtils;

/**
 * 「商品名口径」单一来源（single source of truth）。
 *
 * <p><b>为什么必须有一个统一入口：</b>本库 {@code sys_product.name} 基本是空的
 * ——实测 756,123 行里只有 24 行 {@code name} 非空（0.003%），而真实商品标题被导入链路
 * 写进了 {@code sys_product.description}（搬家导入时显式把 {@code name} 置空，
 * 见 {@code MoveService}；自动同步 / 一键转发创建的商品同样为空）。
 * {@code title} 列实测 100% 为空，{@code product_code}/{@code barcode} 是货号不是标题。
 * 所以「商品昵称/商品名」的唯一可信来源是 {@code description} 的**首行**。</p>
 *
 * <p><b>甲方口径（需求第 10 条）</b>：「商品详情：商品昵称应使用商品描述接口」——
 * 即商品名/昵称取商品描述（{@code description}），而不是那个常为空的口径。
 * 因此本类的解析顺序是 <b>description 优先、name 兜底</b>。</p>
 *
 * <p><b>调用点（改动后）</b></p>
 * <ul>
 *   <li>{@code AdminImageSearchSyncProductServiceImpl.ProductRow} —— 搜图同步统计的
 *       商品列表与单商品明细（同一处解析，两处返回天然一致）；</li>
 *   <li>{@code ImageSearchSyncStatsServiceImpl#enrichProductNames} —— 搜图服务 →
 *       同步状态 → 商品图片明细（ES 只给 productId，用 MySQL 按当前页补齐商品名）。</li>
 * </ul>
 *
 * <p><b>只影响展示</b>：不改库、不改 {@code sys_product.name}、不影响搜索与向量链路。</p>
 */
public final class ProductDisplayNameSupport {

    /** 展示用商品名的最大字符数，超出截断加省略号（前端列宽有限）。 */
    public static final int MAX_LENGTH = 60;

    /** 商品名取自商品描述（{@code sys_product.description}）首行。 */
    public static final String SOURCE_DESCRIPTION = "description";

    /** 商品名回退到 {@code sys_product.name}（仅在 description 为空时）。 */
    public static final String SOURCE_NAME = "name";

    private ProductDisplayNameSupport() {
    }

    /**
     * 按「商品名口径」解析展示用商品名。
     *
     * @param description {@code sys_product.description}（可为 null）
     * @param name        {@code sys_product.name}（可为 null）
     * @return 展示用商品名；两者都空时返回 {@code null}（调用方自行决定展示 "-"）
     */
    public static String displayName(String description, String name) {
        return resolve(description, name).getName();
    }

    /**
     * 解析展示用商品名及其来源，供接口附带 {@code productNameSource} 便于排查。
     */
    public static Resolved resolve(String description, String name) {
        String fromDescription = firstLine(description);
        if (fromDescription != null) {
            return new Resolved(truncate(fromDescription), SOURCE_DESCRIPTION);
        }
        String trimmedName = trimToNull(name);
        if (trimmedName != null) {
            return new Resolved(truncate(trimmedName), SOURCE_NAME);
        }
        return new Resolved(null, null);
    }

    /**
     * 取文本首行并做展示归一化：统一换行符、去掉行首尾空白。
     * 空白/无内容时返回 {@code null}。
     */
    public static String firstLine(String text) {
        if (text == null) {
            return null;
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        int newline = normalized.indexOf('\n');
        String first = newline < 0 ? normalized : normalized.substring(0, newline);
        return trimToNull(first);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String truncate(String value) {
        if (value.length() <= MAX_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_LENGTH) + "…";
    }

    /** 解析结果：展示用商品名 + 它的来源（{@code description} / {@code name} / null）。 */
    public static final class Resolved {

        private final String name;
        private final String source;

        Resolved(String name, String source) {
            this.name = name;
            this.source = source;
        }

        public String getName() {
            return name;
        }

        public String getSource() {
            return source;
        }

        public boolean isEmpty() {
            return !StringUtils.hasText(name);
        }
    }
}
