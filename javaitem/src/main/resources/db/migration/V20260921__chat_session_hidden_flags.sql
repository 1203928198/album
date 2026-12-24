-- P0-CHAT「清空会话」真正生效：按用户隐藏会话（session-level soft delete，仅对操作方生效）
--
-- 背景：小程序 my-shop/subpages/mailbox/chatList.vue 的「清空会话」调用
--       POST /chat/session/delete（body: {"sessionId":"S{小ID}_{大ID}"}），
--       而旧版本后端没有该路由 → 请求返回 404。
--       （更正：并非"界面骗用户"。my-shop/utils/http.js 对非 200 会 throw，
--        chatList.vue 的 catch 会弹「请求资源不存在」，本地列表只在成功后清空，
--        所以旧行为是"点了报错、什么也没删"，功能完全不可用。）
--
-- 语义（对齐微信）：我删掉这个会话，只让我自己看不到（历史消息仍全部保留，不做物理删除）；
--       对方不受影响；对方再发来新消息时，接收方那一侧的 hidden 会被复位为 0，会话重新出现。
--
-- 字段：
--   hidden_a TINYINT(1) NOT NULL DEFAULT 0  用户A（user_a，较小的用户ID）那侧是否已隐藏：0=显示 1=已隐藏
--   hidden_b TINYINT(1) NOT NULL DEFAULT 0  用户B（user_b，较大的用户ID）那侧是否已隐藏
--   历史数据默认 0（全部可见），因此本迁移对既有会话的展示行为零影响。
--
-- 幂等：MySQL 8.0/8.4 不支持 `ADD COLUMN IF NOT EXISTS`，直接 ALTER 重跑会报
--       1060 Duplicate column name；故沿用本目录 V20260920__inbox_item_add_audience.sql 的写法，
--       用 information_schema 判断 + PREPARE/EXECUTE，已存在则打印 skip 提示，可安全重复执行。
--       只增列/增索引，不删列、不改既有列、不动任何数据。
-- ⚠️ 必须带库名执行（如 `mysql -u... -p... ht_db < 本文件`）；脚本已用 COALESCE(DATABASE(),'ht_db') 兜底。
-- 前置：chat_session 表必须已存在（已线上核对：存在，10 列，PK + uk_session_id + uk_pair）。

SET @db := COALESCE(DATABASE(), 'ht_db');

-- 1) hidden_a
SET @has_col_a := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'chat_session' AND COLUMN_NAME = 'hidden_a'
);
SET @ddl_a := IF(@has_col_a = 0,
    'ALTER TABLE `chat_session` ADD COLUMN `hidden_a` tinyint(1) NOT NULL DEFAULT 0 COMMENT ''用户A侧是否已删除(隐藏)会话：0=显示，1=已隐藏（仅对A生效）''  AFTER `unread_b`',
    'SELECT ''skip: chat_session.hidden_a 已存在'' AS note');
PREPARE stmt_a FROM @ddl_a;
EXECUTE stmt_a;
DEALLOCATE PREPARE stmt_a;

-- 2) hidden_b
SET @has_col_b := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'chat_session' AND COLUMN_NAME = 'hidden_b'
);
SET @ddl_b := IF(@has_col_b = 0,
    'ALTER TABLE `chat_session` ADD COLUMN `hidden_b` tinyint(1) NOT NULL DEFAULT 0 COMMENT ''用户B侧是否已删除(隐藏)会话：0=显示，1=已隐藏（仅对B生效）''  AFTER `hidden_a`',
    'SELECT ''skip: chat_session.hidden_b 已存在'' AS note');
PREPARE stmt_b FROM @ddl_b;
EXECUTE stmt_b;
DEALLOCATE PREPARE stmt_b;

-- 3) 索引（可选但有益）：会话列表/未读聚合的谓词为
--    (user_a = ? AND hidden_a = 0) OR (user_b = ? AND hidden_b = 0)
--    线上 chat_session 目前只有 PRIMARY / uk_session_id / uk_pair(user_a,user_b)，
--    补两个复合索引让两侧分支都能走索引。chat_session 体量很小，加索引代价极低。
SET @has_idx_a := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'chat_session' AND INDEX_NAME = 'idx_user_a_hidden_a'
);
SET @ddl_idx_a := IF(@has_idx_a = 0,
    'ALTER TABLE `chat_session` ADD INDEX `idx_user_a_hidden_a` (`user_a`, `hidden_a`)',
    'SELECT ''skip: idx_user_a_hidden_a 已存在'' AS note');
PREPARE stmt_idx_a FROM @ddl_idx_a;
EXECUTE stmt_idx_a;
DEALLOCATE PREPARE stmt_idx_a;

SET @has_idx_b := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'chat_session' AND INDEX_NAME = 'idx_user_b_hidden_b'
);
SET @ddl_idx_b := IF(@has_idx_b = 0,
    'ALTER TABLE `chat_session` ADD INDEX `idx_user_b_hidden_b` (`user_b`, `hidden_b`)',
    'SELECT ''skip: idx_user_b_hidden_b 已存在'' AS note');
PREPARE stmt_idx_b FROM @ddl_idx_b;
EXECUTE stmt_idx_b;
DEALLOCATE PREPARE stmt_idx_b;

-- 校验（可选）：
--   SHOW CREATE TABLE chat_session\G
--   SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT FROM information_schema.COLUMNS
--    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME='chat_session' AND COLUMN_NAME IN ('hidden_a','hidden_b');
--   SELECT INDEX_NAME, COLUMN_NAME FROM information_schema.STATISTICS
--    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME='chat_session' ORDER BY INDEX_NAME, SEQ_IN_INDEX;
