package com.example.ht.chat.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 启动时幂等补齐消息撤回所需字段。
 * 重复部署、多次重启都只会执行一次，不会报 1060 Duplicate column。
 * 只增列、不删列、不改既有列、不动任何数据。
 * TODO 启动时默认执行,如果没有再看这个脚本 {@code db/migration/V20261022__chat_message_add_recall.sql} 补执行
 *
 * @see com.example.ht.chat.entity.ChatMessage
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class ChatMessageRecallSchemaInitializer implements ApplicationRunner {

    private static final String TABLE_NAME = "chat_message";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (!tableExists()) {
                // 全新库/表还没建：交给初始化脚本，跳过（不让启动失败）
                log.warn("[消息撤回] {} 表不存在，跳过加列（请先执行建表脚本）", TABLE_NAME);
                return;
            }

            boolean added = false;
            // ALGORITHM=INSTANT 完成加列（秒级、不重建表、不锁表）。
            added |= addColumnIfMissing(
                    "is_recalled",
                    "tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否已撤回：0-正常，1-已撤回'");
            added |= addColumnIfMissing(
                    "recall_time",
                    "datetime DEFAULT NULL COMMENT '撤回时间，NULL 表示未撤回'");

            if (added) {
                log.info("[消息撤回] chat_message 撤回字段补全完成");
            }
        } catch (Exception e) {
            // 不抛异常：宁可聊天功能报错，也不要整个服务起不来
            log.error("[消息撤回] chat_message 撤回字段自动补全失败，请手动执行 "
                    + "db/migration/V20261022__chat_message_add_recall.sql", e);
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
     * 列不存在才添加。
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
        log.info("[消息撤回] 已创建字段 {}.{}", TABLE_NAME, column);
        return true;
    }
}
