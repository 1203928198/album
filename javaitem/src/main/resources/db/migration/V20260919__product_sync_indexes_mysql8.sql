-- =============================================================
-- 产品同步(wor 同步)统计查询索引 —— MySQL 8.x 安全修正版（只增不删，可重复执行安全）
-- 适用库：ht_db
-- 对应原脚本：V20260903__product_sync_indexes.sql
--
-- 【为什么需要本文件】
--   原脚本 V20260903__product_sync_indexes.sql 使用了 MariaDB 专有语法：
--       DROP INDEX IF EXISTS <索引名> ON <表名>;
--   线上数据库实测为 MySQL 8.4.10。MySQL 既不支持 CREATE INDEX IF NOT EXISTS，
--   也不支持 DROP INDEX IF EXISTS（后者为 MariaDB 语法），直接执行报：
--       ERROR 1064 (42000): You have an error in your SQL syntax ... near 'IF EXISTS ...'
--   由于该 DROP 是原脚本的**首条语句**，而 mysql 客户端在批处理模式下遇错即中止，
--   结果是整个脚本在第 1 条语句处中断，**4 个索引一个都建不成**。
--   因此新增本修正版：索引名与列定义**逐字沿用原脚本**，仅替换幂等写法。
--
-- 【幂等写法】information_schema 判断 + PREPARE/EXECUTE
--     · 表不存在   → 跳过该条（不报错，也不中断后续语句）
--     · 索引已存在 → 跳过（重复执行安全）
--     · 索引不存在 → 执行 ALTER TABLE ... ADD INDEX
--   （与本目录 V20260903__p0_1_statistics_indexes.sql、
--     V20260903__vector_sync_status_query_indexes.sql、V20260912__statistics_metrics_indexes.sql 一致）
--
-- 【只增不删】
--   本脚本不含任何 DROP 语句。若线上已存在同名索引但列构成与预期不同，
--   本脚本会因其「已存在」而跳过，**不会自动 DROP 重建**；
--   若确需调整定义，请人工核对后单独处理（先 DROP 再 ADD），不要依赖本脚本。
--
-- 【执行方式】本工程未集成 Flyway 自动执行，需人工在低峰期执行一次：
--   mysql -u<user> -p<pass> ht_db < V20260919__product_sync_indexes_mysql8.sql
--   注意：product_sync_record 为大表（线上约 401 万行），执行耗时可能达数分钟到十几分钟，
--         建议后台执行并观察 information_schema.PROCESSLIST 是否出现
--         Waiting for table metadata lock。
--
-- 【索引清单（与原脚本完全一致）】
--   1) product_sync_record.idx_sync_status_service_time (sync_status, service_id, sync_time)
--      —— 按状态+服务+时间 统计/列表
--   2) product_sync_record.idx_sync_type_service_time   (sync_type,   service_id, sync_time)
--      —— 按类型+服务+时间 统计/列表
--   3) product_sync_record.idx_sync_status_time         (sync_status, sync_time)
--      —— 状态+同步时间（列表按 sync_time DESC 免 filesort；兼容 service_id=0 全局统计）
--   4) product_sync_batch.idx_batch_status_start        (batch_status, start_time)
--      —— 按任务状态+开始时间 查询批次列表
-- =============================================================

-- 1) product_sync_record：按状态+服务+时间 统计/列表
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_sync_record');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_sync_record'
                      AND INDEX_NAME = 'idx_sync_status_service_time');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE product_sync_record ADD INDEX idx_sync_status_service_time (sync_status, service_id, sync_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) product_sync_record：按类型+服务+时间 统计/列表
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_sync_record'
                      AND INDEX_NAME = 'idx_sync_type_service_time');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE product_sync_record ADD INDEX idx_sync_type_service_time (sync_type, service_id, sync_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3) product_sync_record：同步状态+同步时间（列表按 sync_time DESC 免 filesort；兼容 service_id=0 全局统计）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_sync_record'
                      AND INDEX_NAME = 'idx_sync_status_time');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE product_sync_record ADD INDEX idx_sync_status_time (sync_status, sync_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4) product_sync_batch：按任务状态+开始时间 查询批次列表
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_sync_batch');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_sync_batch'
                      AND INDEX_NAME = 'idx_batch_status_start');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE product_sync_batch ADD INDEX idx_batch_status_start (batch_status, start_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 执行后可验证（应返回 4 行）：
--   SELECT TABLE_NAME, INDEX_NAME, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX)
--     FROM information_schema.STATISTICS
--    WHERE TABLE_SCHEMA = DATABASE()
--      AND INDEX_NAME IN ('idx_sync_status_service_time','idx_sync_type_service_time',
--                         'idx_sync_status_time','idx_batch_status_start')
--    GROUP BY TABLE_NAME, INDEX_NAME;
-- 执行后可用 EXPLAIN 验证（示例）：
--   EXPLAIN SELECT COUNT(*) FROM product_sync_record WHERE sync_status='success' AND service_id=0 AND sync_time >= '2026-08-01 00:00:00' AND sync_time <= '2026-09-01 00:00:00';
--   EXPLAIN SELECT * FROM product_sync_record WHERE sync_status='failed' ORDER BY sync_time DESC LIMIT 20;
