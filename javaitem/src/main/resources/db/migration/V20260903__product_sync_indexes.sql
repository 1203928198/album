-- =============================================================
-- 产品同步(wor 同步)统计查询索引（低峰执行，可重复执行安全）
-- 适用表：product_sync_record / product_sync_batch
-- 背景：同步记录表已增长到百万级，管理端同步统计/列表按
--       sync_status/sync_type + service_id + sync_time 范围实时聚合，
--       原单列索引无法支撑，需组合索引（ORDER BY sync_time 走索引避免 filesort）。
-- =============================================================

-- product_sync_record：按状态+服务+时间 统计/列表
DROP INDEX IF EXISTS idx_sync_status_service_time ON product_sync_record;
ALTER TABLE product_sync_record
    ADD INDEX idx_sync_status_service_time (sync_status, service_id, sync_time);

-- product_sync_record：按类型+服务+时间 统计/列表
DROP INDEX IF EXISTS idx_sync_type_service_time ON product_sync_record;
ALTER TABLE product_sync_record
    ADD INDEX idx_sync_type_service_time (sync_type, service_id, sync_time);

-- product_sync_record：同步状态+同步时间（列表按 sync_time DESC 免 filesort；兼容 service_id=0 全局统计）
DROP INDEX IF EXISTS idx_sync_status_time ON product_sync_record;
ALTER TABLE product_sync_record
    ADD INDEX idx_sync_status_time (sync_status, sync_time);

-- product_sync_batch：按任务状态+开始时间 查询批次列表
DROP INDEX IF EXISTS idx_batch_status_start ON product_sync_batch;
ALTER TABLE product_sync_batch
    ADD INDEX idx_batch_status_start (batch_status, start_time);

-- 执行后可验证：
--   EXPLAIN SELECT COUNT(*) FROM product_sync_record WHERE sync_status='success' AND service_id=0 AND sync_time >= '2026-08-01 00:00:00' AND sync_time <= '2026-09-01 00:00:00';
--   EXPLAIN SELECT * FROM product_sync_record WHERE sync_status='failed' ORDER BY sync_time DESC LIMIT 20;
