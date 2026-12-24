
SET @db := COALESCE(DATABASE(), 'ht_db');

-- 1) is_recalled
SET @has_col_recalled := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'chat_message' AND COLUMN_NAME = 'is_recalled'
);
SET @ddl_recalled := IF(@has_col_recalled = 0,
    'ALTER TABLE `chat_message` ADD COLUMN `is_recalled` tinyint(1) NOT NULL DEFAULT 0 COMMENT ''是否已撤回：0-正常，1-已撤回''',
    'SELECT ''skip: chat_message.is_recalled 已存在'' AS note');
PREPARE stmt_recalled FROM @ddl_recalled;
EXECUTE stmt_recalled;
DEALLOCATE PREPARE stmt_recalled;

-- 2) recall_time
SET @has_col_recall_time := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'chat_message' AND COLUMN_NAME = 'recall_time'
);
SET @ddl_recall_time := IF(@has_col_recall_time = 0,
    'ALTER TABLE `chat_message` ADD COLUMN `recall_time` datetime DEFAULT NULL COMMENT ''撤回时间，NULL 表示未撤回''',
    'SELECT ''skip: chat_message.recall_time 已存在'' AS note');
PREPARE stmt_recall_time FROM @ddl_recall_time;
EXECUTE stmt_recall_time;
DEALLOCATE PREPARE stmt_recall_time;

-- 说明：撤回是「按消息主键 UPDATE」，走 PRIMARY KEY，无需新增索引。
--       （会话历史查询仍按 session_id / create_time 走既有索引，本迁移不改变任何查询计划。）
--       历史数据 is_recalled 默认 0（全部正常），因此对既有消息的展示行为零影响。

-- 校验（可选）：
--   SHOW CREATE TABLE chat_message\G
--   SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT FROM information_schema.COLUMNS
--    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'chat_message'
--      AND COLUMN_NAME IN ('is_recalled','recall_time');
