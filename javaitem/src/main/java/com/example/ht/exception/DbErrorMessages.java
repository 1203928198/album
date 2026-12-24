package com.example.ht.exception;

/**
 * 把数据库约束类异常翻译成管理端能看懂的中文提示。
 *
 * <p>背景（管理端"道具ID 自己填写"需求）：微信虚拟支付道具ID 落在三列上——
 * {@code admin_package.mp_product_id}（varchar(20) + 唯一索引）、
 * {@code storage_package.mp_product_id}（varchar(32) + 唯一索引）、
 * {@code sync_boost_package.mp_product_id}（varchar(128)，无唯一索引）。
 * 甲方自己填写时最容易踩两个坑：</p>
 * <ol>
 *   <li>填了已被别的套餐占用的值 → MySQL 1062 {@code Duplicate entry}，
 *       原始异常是一大段 SQL，页面只会看到"服务器错误"，不知道错在哪；</li>
 *   <li>填得比字段上限长 → MySQL 1406 {@code Data too long for column}。</li>
 * </ol>
 *
 * <p>这里统一翻译成可读提示，避免把 SQL 细节抛给前端/甲方。</p>
 */
public final class DbErrorMessages {

    private DbErrorMessages() {
    }

    /** 兜底截断长度：非约束类异常仍回显原始信息，但不回显过长内容 */
    private static final int MAX_LEN = 300;

    /** 道具ID 列名（三张表同名） */
    private static final String COLUMN = "mp_product_id";

    /**
     * 生成可读的失败提示。
     *
     * @param e 原始异常（可为包装异常，会沿 cause 链查找）
     * @return 可直接展示给管理端的中文提示
     */
    public static String describe(Throwable e) {
        if (e == null) {
            return "操作失败";
        }
        String all = collectMessages(e);

        // 唯一索引冲突（MySQL 1062）
        if (all.contains("Duplicate entry") || all.contains("1062")) {
            if (all.contains(COLUMN)) {
                return "该微信道具ID已被其它套餐占用（道具ID不能重复），请核对后换一个";
            }
            return "数据重复：与已有数据冲突（唯一约束），请检查后重试";
        }

        // 字段超长（MySQL 1406 Data too long）
        if (all.contains("Data too long") || all.contains("1406")) {
            if (all.contains(COLUMN)) {
                return "微信道具ID过长，超出该字段允许的最大长度，请缩短后重试";
            }
            return "填写内容过长，超出数据库字段允许的最大长度";
        }

        String msg = e.getMessage();
        if (msg == null || msg.trim().isEmpty()) {
            return "操作失败";
        }
        return msg.length() > MAX_LEN ? msg.substring(0, MAX_LEN) + "..." : msg;
    }

    /** 沿 cause 链拼接所有异常信息，用于判断到底是哪一类约束错误 */
    private static String collectMessages(Throwable e) {
        StringBuilder sb = new StringBuilder();
        Throwable t = e;
        int guard = 0;
        while (t != null && guard++ < 10) {
            String m = t.getMessage();
            if (m != null) {
                sb.append(m).append(" | ");
            }
            Throwable cause = t.getCause();
            t = (cause == t) ? null : cause;
        }
        return sb.toString();
    }
}
