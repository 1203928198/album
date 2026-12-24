package com.example.ht.ocrstats;

import java.util.*;

/** One bound predicate shared by product rows and historical/today counts. */
public final class ProductSearchFilter {
    private final String sql;
    private final List<Object> parameters;
    private final boolean emptySearch;
    private final String userId, productType, ocrType;
    private final String productId, productName, description;

    public ProductSearchFilter(String productId, String productName, String description,
                               String userId, String productType, String ocrType) {
        productId = OcrStatsReadService.normalizeFilter(productId);
        productName = OcrStatsReadService.normalizeFilter(productName);
        description = OcrStatsReadService.normalizeFilter(description);
        this.productId = productId; this.productName = productName; this.description = description;
        this.userId = OcrStatsReadService.normalizeUserId(userId);
        this.productType = OcrStatsReadService.normalizeFilter(productType);
        this.ocrType = OcrStatsReadService.normalizeFilter(ocrType);
        emptySearch = productId == null && productName == null && description == null;
        StringBuilder clause = new StringBuilder();
        List<Object> args = new ArrayList<>();
        if (productId != null) {
            try {
                if (!productId.matches("[0-9]+")) throw new NumberFormatException();
                long id = Long.parseLong(productId);
                if (id <= 0) throw new NumberFormatException();
                clause.append(" AND product_id = ?"); args.add(id);
            } catch (NumberFormatException invalid) {
                throw new IllegalArgumentException("商品ID须为有效的正整数");
            }
        }
        addText(clause, args, "product_name", productName);
        addText(clause, args, "product_description", description);
        addExact(clause, args, "user_id", this.userId);
        addExact(clause, args, "product_type", this.productType);
        addExact(clause, args, "ocr_type", this.ocrType);
        sql = clause.toString();
        parameters = Collections.unmodifiableList(args);
    }

    private static void addExact(StringBuilder sql, List<Object> args, String column, String value) {
        if (value != null) { sql.append(" AND ").append(column).append(" = ?"); args.add(value); }
    }

    private static void addText(StringBuilder sql, List<Object> args, String column, String value) {
        if (value == null) return;
        // ngram size is 2. Short tokens and punctuation need literal substring matching.
        if (value.matches("[\\p{L}\\p{N}]{2,}")) {
            sql.append(" AND MATCH(").append(column).append(") AGAINST (? IN BOOLEAN MODE)");
            args.add("\"" + value + "\"");
        }
        // Recheck literal text: ngram phrases can also match separated token sequences.
        sql.append(" AND ").append(column).append(" LIKE ? ESCAPE '!'");
        args.add("%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%");
    }

    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public String getDescription() { return description; }
    public String getSql() { return sql; }
    public List<Object> getParameters() { return parameters; }
    public boolean isEmptySearch() { return emptySearch; }
    public String getUserId() { return userId; }
    public String getProductType() { return productType; }
    public String getOcrType() { return ocrType; }
    /** Only constant SQL is expanded; all user values stay MyBatis bound parameters. */
    public String getMapperSql() {
        String result = sql;
        for (int i = 0; i < parameters.size(); i++)
            result = result.replaceFirst("\\?", "#{search.parameters[" + i + "]}");
        return result;
    }
}
