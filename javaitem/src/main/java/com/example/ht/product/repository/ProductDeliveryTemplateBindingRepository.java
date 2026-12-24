package com.example.ht.product.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 商品与运费模板的稀疏绑定存储。
 *
 * <p>不再为了一个可选字段在数 GB 的 sys_product 上做在线重建和大索引。
 * 对已经存在旧字段的环境，保留只读回退，避免升级后丢失历史绑定。</p>
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ProductDeliveryTemplateBindingRepository {

    private static final String TABLE = "sys_product_delivery_template_binding";

    private final JdbcTemplate jdbcTemplate;
    private volatile Boolean legacyColumnAvailable;

    public Long findTemplateId(Long productId) {
        if (productId == null) {
            return null;
        }
        try {
            List<Long> values = jdbcTemplate.query(
                    "SELECT delivery_template_id FROM " + TABLE + " WHERE product_id = ? LIMIT 1",
                    (rs, rowNum) -> rs.getLong(1),
                    productId
            );
            if (!values.isEmpty()) {
                return values.get(0);
            }
        } catch (DataAccessException e) {
            // 部署短时间内迁移可能尚未执行；读取仍可回退到旧字段或店铺默认模板。
            log.warn("读取商品运费模板绑定失败，尝试兼容回退: productId={}", productId, e);
        }
        return readLegacyTemplateId(productId);
    }

    public void save(Long productId, Long templateId) {
        if (productId == null) {
            return;
        }
        if (templateId == null) {
            deleteByProductId(productId);
            return;
        }
        jdbcTemplate.update(
                "INSERT INTO " + TABLE + "(product_id, delivery_template_id, create_time, update_time) "
                        + "VALUES (?, ?, NOW(), NOW()) "
                        + "ON DUPLICATE KEY UPDATE delivery_template_id=VALUES(delivery_template_id), update_time=NOW()",
                productId,
                templateId
        );
    }

    public void deleteByProductId(Long productId) {
        if (productId == null) {
            return;
        }
        try {
            jdbcTemplate.update("DELETE FROM " + TABLE + " WHERE product_id = ?", productId);
        } catch (DataAccessException e) {
            // 未选择单商品模板时，绑定表暂不存在不应阻断原有商品业务。
            log.warn("删除商品运费模板绑定失败: productId={}", productId, e);
        }
    }

    public void clearByTemplateId(Long templateId) {
        if (templateId == null) {
            return;
        }
        jdbcTemplate.update("DELETE FROM " + TABLE + " WHERE delivery_template_id = ?", templateId);
        if (hasLegacyColumn()) {
            jdbcTemplate.update(
                    "UPDATE sys_product SET delivery_template_id = NULL WHERE delivery_template_id = ?",
                    templateId
            );
        }
    }

    private Long readLegacyTemplateId(Long productId) {
        if (!hasLegacyColumn()) {
            return null;
        }
        List<Long> values = jdbcTemplate.query(
                "SELECT delivery_template_id FROM sys_product WHERE id = ? LIMIT 1",
                (rs, rowNum) -> {
                    long value = rs.getLong(1);
                    return rs.wasNull() ? null : value;
                },
                productId
        );
        return values.isEmpty() ? null : values.get(0);
    }

    private boolean hasLegacyColumn() {
        Boolean cached = legacyColumnAvailable;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (legacyColumnAvailable != null) {
                return legacyColumnAvailable;
            }
            try {
                Integer count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.COLUMNS "
                                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_product' "
                                + "AND COLUMN_NAME = 'delivery_template_id'",
                        Integer.class
                );
                legacyColumnAvailable = count != null && count > 0;
            } catch (DataAccessException e) {
                log.warn("检测 sys_product 旧运费模板字段失败，按不存在处理", e);
                legacyColumnAvailable = false;
            }
            return legacyColumnAvailable;
        }
    }
}
