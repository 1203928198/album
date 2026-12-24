package com.example.ht.storage.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 启动时幂等补齐自动清理「按类别清理」所需字段（对应
 * {@code db/migration/V20261023__storage_auto_cleanup_categories.sql}）。
 * 模式同 {@link com.example.ht.chat.config.ChatMessageRecallSchemaInitializer}。
 *
 * @see com.example.ht.storage.task.AutoCleanupTask
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class StorageAutoCleanupSchemaInitializer implements ApplicationRunner {

    private static final String TABLE_NAME = "storage_auto_cleanup_config";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (!tableExists()) {
                // 全新库/表还没建：交给初始化脚本，跳过（不让启动失败）
                log.warn("[自动清理] {} 表不存在，跳过加列（请先执行建表脚本）", TABLE_NAME);
                return;
            }

            boolean added = false;
            added |= addColumnIfMissing(
                    "cleanup_categories",
                    "varchar(64) NOT NULL DEFAULT '' COMMENT '定时清理类别JSON数组: orphan/duplicate/has_video/upstream_delisted/no_view，空=旧逻辑'");
            added |= addColumnIfMissing(
                    "no_view_months",
                    "int NOT NULL DEFAULT 6 COMMENT '近N个月无浏览类别阈值'");

            if (added) {
                log.info("[自动清理] {} 按类别清理字段补全完成", TABLE_NAME);
            }
        } catch (Exception e) {
            // 不抛异常：宁可自动清理功能报错，也不要整个服务起不来
            log.error("[自动清理] {} 按类别清理字段自动补全失败，请手动执行 "
                    + "db/migration/V20261023__storage_auto_cleanup_categories.sql", TABLE_NAME, e);
        }
    }

    /** 表是否存在（表不存在时不要 ALTER，否则报 1146） */
    private boolean tableExists() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.TABLES "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?",
                Integer.class, TABLE_NAME);
        return count != null && count > 0;
    }

    /**
     * 列不存在才添加（ALGORITHM=INSTANT 秒级加列，不重建表）。
     *
     * @return true 表示本次真的执行了 ALTER
     */
    private boolean addColumnIfMissing(String column, String definition) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                Integer.class, TABLE_NAME, column);
        if (count != null && count > 0) {
            return false;
        }
        jdbcTemplate.execute("ALTER TABLE `" + TABLE_NAME + "` ADD COLUMN `" + column + "` " + definition);
        log.info("[自动清理] 已创建字段 {}.{}", TABLE_NAME, column);
        return true;
    }
}
