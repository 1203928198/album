-- =============================================================
-- 小程序端「搜图 wor 向量同步状态」查询补索引（需求 10.1 后端部分）
-- 适用表：vector_sync_failed_item（DDL 见 doc/sql/ht_db.sql，本仓库侧维护）
--
-- 幂等写法（与 V20260911__create_daily_statement.sql 一致）：
--   本工程运行在 MySQL 8.0，而 MySQL 既不支持 CREATE INDEX IF NOT EXISTS，
--   也不支持 DROP INDEX IF EXISTS（后者为 MariaDB 语法，直接执行会中断脚本），
--   因此统一用 information_schema 判断 + PREPARE 动态执行：
--     · 表不存在   → 跳过该条（不报错，也不中断后续语句）
--     · 索引已存在 → 跳过（重复执行安全）
--     · 索引不存在 → 执行 ALTER TABLE ... ADD INDEX
--   可安全重复执行；建议低峰窗口执行。
-- =============================================================

-- vector_sync_failed_item：按商品维度取最新失败记录（列表页失败原因 / 明细页失败列表），
--   现有单列 idx_owner(owner_user_id) 无法覆盖「按 product_id 查最近失败」路径。
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'vector_sync_failed_item');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'vector_sync_failed_item'
                      AND INDEX_NAME = 'idx_vsfi_product_time');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE vector_sync_failed_item ADD INDEX idx_vsfi_product_time (product_id, last_fail_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- vector_sync_failed_item：按「本人(owner)+商品」维度（失败列表同时带 owner_user_id 过滤时使用）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'vector_sync_failed_item'
                      AND INDEX_NAME = 'idx_vsfi_owner_product_time');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE vector_sync_failed_item ADD INDEX idx_vsfi_owner_product_time (owner_user_id, product_id, last_fail_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 执行后可核对（表存在时应返回 2 行）：
-- SELECT INDEX_NAME FROM information_schema.STATISTICS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'vector_sync_failed_item'
--    AND INDEX_NAME IN ('idx_vsfi_product_time','idx_vsfi_owner_product_time')
--  GROUP BY INDEX_NAME;

-- ---------------------------------------------------------------------
-- 以下两条为 Python 侧建表（本仓库无 DDL），索引是否添加由 DBA 按线上真实
-- 列名/存量索引确认后再放开；未验证前不要直接执行（同样需先判断表与索引是否存在）：
--
-- image_search_image_fact（配置项 image-search.association-table，默认同名列）：
--   ALTER TABLE image_search_image_fact
--       ADD INDEX idx_isif_product_sync (product_id, sync_status);
--   -- 若按本人查询走 owner_user_id，再加：
--   ALTER TABLE image_search_image_fact
--       ADD INDEX idx_isif_owner_product (owner_user_id, product_id);
--
-- image_search_sync_task（Java 出站任务表，Python 消费）：
--   ALTER TABLE image_search_sync_task
--       ADD INDEX idx_isst_index_type (index_id, task_type, status);
--   ALTER TABLE image_search_sync_task
--       ADD INDEX idx_isst_product_type (product_id, task_type, status);
-- ---------------------------------------------------------------------
