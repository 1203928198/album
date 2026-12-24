-- =============================================================
-- P0-1 慢查询优化：管理端/商家端统计相关索引（低峰执行，可重复执行安全）
-- 适用库：ht_db（线上 175.178.72.129 / 生产服务器本地库）
--
-- 幂等写法（与 V20260903__vector_sync_status_query_indexes.sql、
-- V20260911__create_daily_statement.sql 一致）：
--   本工程运行在 MySQL 8.0，而 MySQL 既不支持 CREATE INDEX IF NOT EXISTS，
--   也不支持 DROP INDEX IF EXISTS（后者为 MariaDB 语法，直接执行会中断脚本），
--   因此统一用 information_schema 判断 + PREPARE 动态执行：
--     · 表不存在   → 跳过该条（不报错，也不中断后续语句）
--     · 索引已存在 → 跳过（重复执行安全）
--     · 索引不存在 → 执行 ALTER TABLE ... ADD INDEX
--   可安全重复执行；建议低峰窗口执行。
--
-- 注：本脚本由「原 DROP INDEX IF EXISTS + ADD INDEX」改为上述幂等写法
--     （原写法为 MariaDB 语法，MySQL 8.0 执行会中断）；语义由「先删后建」
--     调整为「缺则创建」，不会重建线上已有同名索引。
--
-- 涉及接口：
--   管理端 /admin/dashboard/statistics（order_info 全时段/今日聚合、user_visit_log 计数）
--   商家端 /dashboard/* 与 /user/seller/statistics（seller_id + create_time 区间聚合）
--   财务指标 /admin/dashboard/statistics（transaction_record 按账户类型/业务类型聚合）
-- =============================================================

-- 1) order_info：管理端“总销售额/今日销售额/客单价/订单数”按 (deleted, order_status, pay_time) 过滤
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_info');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_info'
                      AND INDEX_NAME = 'idx_order_del_status_paytime');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE order_info ADD INDEX idx_order_del_status_paytime (deleted, order_status, pay_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) order_info：商家端销售/趋势按 (seller_id, deleted, order_status, create_time) 过滤与分组
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_info'
                      AND INDEX_NAME = 'idx_order_seller_del_status_ctime');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE order_info ADD INDEX idx_order_seller_del_status_ctime (seller_id, deleted, order_status, create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3) user_visit_log：按类型+日期统计（管理端访问量图表），避免全表 COUNT
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_visit_log');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_visit_log'
                      AND INDEX_NAME = 'idx_visit_type_date');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE user_visit_log ADD INDEX idx_visit_type_date (visit_type, visit_date)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4) transaction_record：自营/佣金已结算金额按 (account_type, status, business_type) 过滤
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'transaction_record');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'transaction_record'
                      AND INDEX_NAME = 'idx_tr_acct_status_biz');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE transaction_record ADD INDEX idx_tr_acct_status_biz (account_type, status, business_type)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 5) wallet_account：自营/佣金提现金额按 account_type 聚合（表通常很小，仅在需要时启用）
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wallet_account');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wallet_account'
                      AND INDEX_NAME = 'idx_wa_acct_total_withdraw');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE wallet_account ADD INDEX idx_wa_acct_total_withdraw (account_type, total_withdraw_cent)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 执行后可验证：
--   EXPLAIN SELECT COALESCE(SUM(total_amount),0) FROM order_info WHERE deleted=0 AND order_status>=1 AND pay_time IS NOT NULL AND pay_time >= '2026-09-03 00:00:00' AND pay_time < '2026-09-04 00:00:00';
--   EXPLAIN SELECT COALESCE(SUM(total_amount),0) FROM order_info WHERE deleted=0 AND seller_id=1 AND order_status IN (1,2,3) AND create_time >= '2026-08-01 00:00:00' AND create_time < '2026-09-01 00:00:00';
-- 索引存在性核对：
--   SELECT INDEX_NAME FROM information_schema.STATISTICS
--    WHERE TABLE_SCHEMA = DATABASE()
--      AND INDEX_NAME IN ('idx_order_del_status_paytime','idx_order_seller_del_status_ctime',
--                         'idx_visit_type_date','idx_tr_acct_status_biz','idx_wa_acct_total_withdraw')
--    GROUP BY INDEX_NAME;
