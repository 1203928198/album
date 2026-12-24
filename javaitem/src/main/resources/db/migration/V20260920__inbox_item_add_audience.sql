-- 需求 50.1-4（缺口2）: 用户端公告（信箱 官方公告 item_type=4）按 买家/卖家 分别展示
--
-- 背景：管理端公告维护的是 admin_article（V20260905 已加 audience），而小程序「官方公告」页
--       读取的是 inbox_item(item_type=4)，两者是互相独立的两套表；本迁移给用户端这套补上同样的
--       audience 语义。inbox_item(audience): 1=买家公告 2=卖家公告（历史数据默认按买家公告处理）。
--
-- 幂等：MySQL 8.0/8.4 **不支持** `ADD COLUMN IF NOT EXISTS`，直接写 ALTER 重跑会
--       ERROR 1060 Duplicate column name。故按本目录其它脚本的写法，用 information_schema
--       判断 + PREPARE/EXECUTE，已存在则跳过（打印 skip 提示），可安全重复执行。
-- 只增不删、不改既有列。
-- ⚠️ 必须带库名执行（DATABASE() 不能为 NULL）：`mysql -D ht_db < 本文件`，否则守卫判断会失真。

-- 1) 加列：audience
SET @db := DATABASE();
SET @has_col := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inbox_item' AND COLUMN_NAME = 'audience'
);
SET @ddl := IF(@has_col = 0,
    'ALTER TABLE `inbox_item` ADD COLUMN `audience` tinyint(1) NOT NULL DEFAULT 1 COMMENT ''公告对象：1=买家公告，2=卖家公告（仅 item_type=4 官方公告使用）'' AFTER `item_type`',
    'SELECT ''skip: inbox_item.audience 已存在'' AS note');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2) 加索引：官方公告按 (user_id, item_type, audience) 过滤；普通消息 audience 恒为 1，不影响既有查询
SET @has_idx := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'inbox_item' AND INDEX_NAME = 'idx_inbox_user_type_audience'
);
SET @ddl2 := IF(@has_idx = 0,
    'ALTER TABLE `inbox_item` ADD INDEX `idx_inbox_user_type_audience` (`user_id`, `item_type`, `audience`)',
    'SELECT ''skip: idx_inbox_user_type_audience 已存在'' AS note');
PREPARE stmt2 FROM @ddl2;
EXECUTE stmt2;
DEALLOCATE PREPARE stmt2;

-- 校验（可选）：
--   SELECT COLUMN_NAME, COLUMN_TYPE, COLUMN_DEFAULT FROM information_schema.COLUMNS
--    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME='inbox_item' AND COLUMN_NAME='audience';
