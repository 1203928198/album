package com.example.ht.common;

/**
 * 微信虚拟支付道具ID（mp_product_id）的归一化工具。
 *
 * <p>三张表都有这一列，且语义统一为"留空 = 未绑定"：</p>
 * <ul>
 *   <li>{@code admin_package.mp_product_id} varchar(20) + 唯一索引</li>
 *   <li>{@code storage_package.mp_product_id} varchar(32) + 唯一索引</li>
 *   <li>{@code sync_boost_package.mp_product_id} varchar(128)，无唯一索引</li>
 * </ul>
 *
 * <p>归一化规则：去掉首尾空白；空白/null/空串一律按"未填写"处理，落库为 {@code NULL}。
 * 之所以不能用空串：唯一索引上的空串会互相冲突（MySQL 唯一索引允许多个 NULL，但只允许一个 ''），
 * 甲方把两个套餐的道具ID都清空时就会莫名报"重复"。</p>
 */
public final class MpProductIdSupport {

    private MpProductIdSupport() {
    }

    /**
     * 去掉首尾空白；空白/null/空串返回 {@code null}（= 未绑定 = 落库 NULL）。
     *
     * @param mpProductId 管理端提交的道具ID（可为 null）
     * @return 归一化后的道具ID，或 null
     */
    public static String trimToNull(String mpProductId) {
        if (mpProductId == null) {
            return null;
        }
        String trimmed = mpProductId.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
