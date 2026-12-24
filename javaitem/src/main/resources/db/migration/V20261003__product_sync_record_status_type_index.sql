-- =============================================================
-- product_sync_record 增量口径分组索引（幂等，可重复执行）
-- 适用库：ht_db
--
-- 背景：增量口径二维分组（countSyncRecordsByStatusAndType）在 457 万行上
--   GROUP BY sync_status, sync_type，现有单列索引无法覆盖，冷启动实测 >30s，
--   被语句超时（default-statement-timeout=30）杀掉，导致重算失败循环、
--   首次访问永远加载不出。本索引使该查询走覆盖索引扫描，降至秒级。
--
-- 执行方式：本工程未集成 Flyway，需人工低峰期执行一次：
--   mysql -u<user> -p<pass> ht_db < V20261003__product_sync_record_status_type_index.sql
-- =============================================================

SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_sync_record');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_sync_record'
                      AND INDEX_NAME = 'idx_status_type');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE product_sync_record ADD INDEX idx_status_type (sync_status, sync_type), ALGORITHM=INPLACE, LOCK=NONE',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
